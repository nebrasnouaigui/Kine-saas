package tn.kine.facturation.service;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.service.AuditService;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.commun.erreur.Contraintes;
import tn.kine.commun.erreur.Exceptions.Conflit;
import tn.kine.commun.erreur.Exceptions.ConflitAvecDetails;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;
import tn.kine.commun.montant.Millimes;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.facturation.domain.Encaissement;
import tn.kine.facturation.domain.EncaissementRepository;
import tn.kine.facturation.domain.FactureRepository;
import tn.kine.facturation.domain.PaiementPatientRepository;
import tn.kine.facturation.domain.StatutEncaissement;
import tn.kine.facturation.domain.TotalPaiement;
import tn.kine.facturation.domain.TypePaiement;
import tn.kine.facturation.service.VuesFacturation.EncaissementVue;
import tn.kine.facturation.service.VuesFacturation.PageEncaissementsVue;
import tn.kine.facturation.service.VuesFacturation.PatientNomVue;
import tn.kine.facturation.service.VuesFacturation.ResultatOuverture;
import tn.kine.patient.service.PatientResumeLecture;
import tn.kine.priseencharge.service.PecLecture;
import tn.kine.rendezvous.service.RendezVousLecture;
import tn.kine.rendezvous.service.RendezVousLecture.SeancePourEncaissement;

/**
 * Cas d'usage de la créance d'une séance (S6a T2). Tout est filtré par cabinet (ADR-002) ; l'ouverture ET la lecture sont auditées dans la même
 * transaction (échec fermé, ADR-006), donc AUCUN cas d'usage n'est {@code readOnly}. Aucun nom de patient ni montant nominatif dans les logs ni dans
 * l'audit ({@code details} : identifiants et montants en millimes seulement).
 *
 * <p>ORDRE DES VERROUX (plan 3.7), global et sans exception : (1) praticien (jamais pris ici), (2) PEC, (3) ligne rendez-vous, (4) ligne encaissement,
 * (5) compteur. Ouvrir : PEC {@code FOR UPDATE} (via {@link PecLecture}) PUIS rendez-vous {@code FOR SHARE}, PUIS l'insertion ; l'unicité
 * {@code ux_encaissement_rdv} arbitre l'ouverture concurrente (la perdante est rejouée une fois et reçoit la créance du gagnant, 200).
 */
@Service
public class EncaissementService {

    private final EncaissementRepository encaissements;
    private final VueurEncaissement vueur;
    private final PatientResumeLecture patients;
    private final FactureRepository factures;
    private final PaiementPatientRepository paiements;
    private final RendezVousLecture seances;
    private final PecLecture pecs;
    private final CabinetService cabinets;
    private final AuditService audit;
    private final Clock clock;
    private final TransactionTemplate transaction;

    public EncaissementService(EncaissementRepository encaissements, VueurEncaissement vueur, RendezVousLecture seances, PecLecture pecs,
                               PatientResumeLecture patients, FactureRepository factures,
                               PaiementPatientRepository paiements, CabinetService cabinets, AuditService audit, Clock clock, TransactionTemplate transaction) {
        this.encaissements = encaissements;
        this.vueur = vueur;
        this.patients = patients;
        this.factures = factures;
        this.paiements = paiements;
        this.seances = seances;
        this.pecs = pecs;
        this.cabinets = cabinets;
        this.audit = audit;
        this.clock = clock;
        this.transaction = transaction;
    }

    /**
     * Ouvre l'encaissement d'une séance EFFECTUE : fige le tarif total, la part CNAM et le reste à charge. Idempotent : une créance déjà OUVERTE est
     * renvoyée telle quelle (le tarif demandé est ignoré). Cette méthode ouvre elle-même ses transactions (une seconde tentative est possible).
     *
     * @param tarifDemande tarif total demandé, ou {@code null} pour le tarif par défaut du cabinet
     * @throws RessourceIntrouvable 404 : séance absente du cabinet, ou patient archivé (fiche indisponible)
     * @throws Conflit              409 SEANCE_NON_EFFECTUEE ; 409 VERSION_CONFLICT (la PEC de la séance a changé pendant l'ouverture)
     * @throws ValidationMetier     400 tarifTotalMillimes REQUIRED (ni tarif ni défaut) ou OUT_OF_RANGE (tarif hors de 1 à {@link Millimes#MAX_TARIF})
     */
    public ResultatOuverture ouvrir(UUID rendezVousId, Long tarifDemande) {
        if (tarifDemande != null && (tarifDemande <= 0 || tarifDemande > Millimes.MAX_TARIF)) throw new ValidationMetier("tarifTotalMillimes", "OUT_OF_RANGE");
        try {
            return transaction.execute(s -> ouvrirDansTransaction(rendezVousId, tarifDemande));
        } catch (DataIntegrityViolationException e) {
            if (!Contraintes.violeUnicite(e, Contraintes.ENCAISSEMENT_RDV)) throw e;
            // course perdue : le gagnant a validé entre-temps, sa créance est visible dans une transaction neuve
            return transaction.execute(s -> ouvrirDansTransaction(rendezVousId, tarifDemande));
        }
    }

    private ResultatOuverture ouvrirDansTransaction(UUID rendezVousId, Long tarifDemande) {
        UUID cabinetId = TenantContext.courant();
        SeancePourEncaissement lue = seances.pourEncaissement(rendezVousId).orElseThrow(RessourceIntrouvable::new);
        PatientNomVue patient = patient(lue.patientId()); // 404 AVANT toute écriture si la fiche est archivée ou indisponible
        // (2) la PEC d'abord, (3) puis le rendez-vous en verrou partagé : la séance relue sous verrou fait foi
        Optional<Millimes> tarifPec = lue.pecId() == null ? Optional.empty() : pecs.verrouillerEtLireTarif(lue.pecId());
        SeancePourEncaissement seance = seances.pourEncaissementVerrouPartage(rendezVousId).orElseThrow(RessourceIntrouvable::new);
        if (!Objects.equals(seance.pecId(), lue.pecId())) throw new Conflit("VERSION_CONFLICT"); // rattachée ou détachée entre les deux lectures

        Optional<Encaissement> existante = encaissements.findByRendezVousIdAndCabinetId(rendezVousId, cabinetId);
        if (existante.isPresent() && existante.get().getStatut() == StatutEncaissement.OUVERTE) {
            EncaissementVue vue = vue(existante.get(), seance, patient);
            audit.enregistrer(AuditAction.READ_ENCAISSEMENT, TypeRessource.ENCAISSEMENT, vue.id(), vue.patient().id(), Map.of());
            return new ResultatOuverture(vue, false);
        }
        if (!seance.effectue()) throw new Conflit("SEANCE_NON_EFFECTUEE");

        Millimes total = tarifTotal(tarifDemande, cabinetId);
        Millimes part = seance.pecId() != null && !seance.horsAccord() ? tarifPec.orElse(Millimes.ZERO) : Millimes.ZERO;
        Millimes reste = ResteAChargeCalcul.reste(total, part);

        Encaissement e;
        boolean reouverture = existante.isPresent();
        if (reouverture) {
            // (4) l'encaissement, verrouillé avec incrément de version, APRÈS la PEC et le rendez-vous
            e = encaissements.findByIdForUpdate(existante.get().getId(), cabinetId).orElseThrow(RessourceIntrouvable::new);
            if (e.getStatut() == StatutEncaissement.OUVERTE) return new ResultatOuverture(vue(e, seance, patient), false); // rouverte par une requête concurrente
            e.rouvrir(seance.pecId(), seance.horsAccord(), total.valeur(), part.valeur(), reste.valeur(), clock.instant());
            e = encaissements.saveAndFlush(e);
        } else {
            e = encaissements.saveAndFlush(Encaissement.ouvrir(UUID.randomUUID(), rendezVousId, seance.patientId(), seance.pecId(), seance.horsAccord(),
                    total.valeur(), part.valeur(), reste.valeur(), clock.instant()));
        }
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("rendezVousId", rendezVousId.toString());
        details.put("tarifTotalMillimes", total.valeur());
        details.put("partCnamMillimes", part.valeur());
        details.put("resteAChargeMillimes", reste.valeur());
        details.put("typeDocument", PolitiqueDocumentPatient.typeDocument(e.getPecId(), e.isHorsAccord()).name());
        details.put("avecPec", e.getPecId() != null);
        details.put("reouverture", reouverture);
        audit.enregistrer(AuditAction.CREATE_ENCAISSEMENT, TypeRessource.ENCAISSEMENT, e.getId(), e.getPatientId(), details);
        return new ResultatOuverture(vue(e, seance, patient), true);
    }

    private Millimes tarifTotal(Long demande, UUID cabinetId) {
        if (demande != null) return Millimes.de(demande);
        Long defaut = cabinets.parametres(cabinetId).tarifSeanceDefautMillimes();
        if (defaut == null) throw new ValidationMetier("tarifTotalMillimes", "REQUIRED");
        return Millimes.de(defaut);
    }

    /** Détail d'une créance, audité (READ_ENCAISSEMENT) dans la transaction : échec d'audit = échec de la lecture. */
    @Transactional
    public EncaissementVue lire(UUID id) {
        Encaissement e = encaissements.findByIdAndCabinetId(id, TenantContext.courant()).orElseThrow(RessourceIntrouvable::new);
        SeancePourEncaissement courante = seances.pourEncaissement(e.getRendezVousId()).orElse(null);
        EncaissementVue vue = vue(e, courante, patient(e.getPatientId())); // 404 (rien d'audité) si la fiche du patient est archivée
        audit.enregistrer(AuditAction.READ_ENCAISSEMENT, TypeRessource.ENCAISSEMENT, e.getId(), e.getPatientId(), Map.of());
        return vue;
    }

    /**
     * Impayés du cabinet : UNE page de créances, la plus récente d'abord ; {@code soldeRestant} vrai ne garde que les créances OUVERTES dont le solde est supérieur
     * à 0 ; {@code patientId} restreint à un patient (un identifiant inconnu ou d'un autre cabinet donne une page vide, sans distinction). Lectures groupées (aucune
     * requête par ligne). Audité (LIST_IMPAYES) dans la transaction : non {@code readOnly} (ADR-006).
     *
     * @throws ValidationMetier 400 {@code page} ou {@code size} hors bornes (page de 0, taille de 1 à 100)
     */
    @Transactional
    public PageEncaissementsVue impayes(boolean soldeRestant, UUID patientId, int page, int size) {
        if (page < 0) throw new ValidationMetier("page", "OUT_OF_RANGE");
        if (size < 1 || size > 100) throw new ValidationMetier("size", "OUT_OF_RANGE");
        UUID cabinetId = TenantContext.courant();
        Pageable pageable = PageRequest.of(page, size);
        Page<Encaissement> resultat = patientId == null ? encaissements.pageDuCabinet(cabinetId, soldeRestant, pageable)
                : encaissements.pageDuPatient(cabinetId, patientId, soldeRestant, pageable);
        List<EncaissementVue> vues = vueur.vues(resultat.getContent());
        boolean patientDuCabinet = patientId != null && patients.resume(patientId).isPresent(); // jamais l'identifiant d'un autre cabinet dans le journal
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("soldeRestant", soldeRestant);
        details.put("page", page);
        details.put("size", size);
        details.put("nombre", vues.size());
        audit.enregistrer(AuditAction.LIST_IMPAYES, TypeRessource.ENCAISSEMENT, null, patientDuCabinet ? patientId : null, details);
        return new PageEncaissementsVue(vues, page, size, resultat.getTotalElements());
    }

    /**
     * Re-fige l'instantané d'une créance d'après l'état COURANT de la séance (PEC, hors accord) et, si fourni, un nouveau tarif total : sert à régulariser la part
     * CNAM après un rattachement tardif (H24) et à corriger une faute de frappe. Refusé tant qu'un paiement non annulé ou une facture active existe : parcours
     * annuler le paiement, émettre l'avoir, corriger, ré-encaisser. ORDRE DES VERROUX : PEC, rendez-vous (partagé), PUIS la créance.
     *
     * @throws Conflit 409 ENCAISSEMENT_NON_CORRIGEABLE (extension {@code raison} : PAIEMENT_ACTIF, FACTURE_ACTIVE, ENCAISSEMENT_ABANDONNE) ; 409 VERSION_CONFLICT ;
     *                 409 SEANCE_NON_EFFECTUEE
     */
    public EncaissementVue corriger(UUID id, Long tarifDemande, long version) {
        if (tarifDemande != null && (tarifDemande <= 0 || tarifDemande > Millimes.MAX_TARIF)) throw new ValidationMetier("tarifTotalMillimes", "OUT_OF_RANGE");
        return transaction.execute(s -> corrigerDansTransaction(id, tarifDemande, version));
    }

    private EncaissementVue corrigerDansTransaction(UUID id, Long tarifDemande, long version) {
        UUID cabinetId = TenantContext.courant();
        UUID rendezVousId = encaissements.findRendezVousId(id, cabinetId).orElseThrow(RessourceIntrouvable::new);
        SeancePourEncaissement lue = seances.pourEncaissement(rendezVousId).orElseThrow(RessourceIntrouvable::new);
        Optional<Millimes> tarifPec = lue.pecId() == null ? Optional.empty() : pecs.verrouillerEtLireTarif(lue.pecId()); // (2)
        SeancePourEncaissement seance = seances.pourEncaissementVerrouPartage(rendezVousId).orElseThrow(RessourceIntrouvable::new); // (3)
        if (!Objects.equals(seance.pecId(), lue.pecId())) throw new Conflit("VERSION_CONFLICT");
        Encaissement e = encaissements.findByIdForUpdate(id, cabinetId).orElseThrow(RessourceIntrouvable::new); // (4) premier accès à la créance
        PatientNomVue patient = patient(e.getPatientId());
        if (e.getVersion() == null || e.getVersion() != version) throw new Conflit("VERSION_CONFLICT");
        if (e.getStatut() != StatutEncaissement.OUVERTE) throw nonCorrigeable("ENCAISSEMENT_ABANDONNE");
        if (!seance.effectue()) throw new Conflit("SEANCE_NON_EFFECTUEE");
        long paye = 0;
        for (TotalPaiement t : paiements.totaux(List.of(e.getId()), cabinetId)) {
            paye += t.type() == TypePaiement.PAIEMENT ? t.total() : -t.total();
        }
        if (paye > 0) throw nonCorrigeable("PAIEMENT_ACTIF");
        if (factures.findActive(e.getId(), cabinetId).isPresent()) throw nonCorrigeable("FACTURE_ACTIVE");

        long ancienTotal = e.getTarifTotalMillimes();
        long anciennePart = e.getPartCnamMillimes();
        long ancienReste = e.getResteAChargeMillimes();
        boolean ancienneAvecPec = e.getPecId() != null && !e.isHorsAccord();
        Millimes total = Millimes.de(tarifDemande != null ? tarifDemande : ancienTotal);
        Millimes part = seance.pecId() != null && !seance.horsAccord() ? tarifPec.orElse(Millimes.ZERO) : Millimes.ZERO;
        Millimes reste = ResteAChargeCalcul.reste(total, part);
        e.corriger(seance.pecId(), seance.horsAccord(), total.valeur(), part.valeur(), reste.valeur(), clock.instant());
        e = encaissements.saveAndFlush(e);

        Map<String, Object> ancien = new LinkedHashMap<>();
        ancien.put("tarifTotalMillimes", ancienTotal);
        ancien.put("partCnamMillimes", anciennePart);
        ancien.put("resteAChargeMillimes", ancienReste);
        ancien.put("avecPec", ancienneAvecPec);
        Map<String, Object> nouveau = new LinkedHashMap<>();
        nouveau.put("tarifTotalMillimes", total.valeur());
        nouveau.put("partCnamMillimes", part.valeur());
        nouveau.put("resteAChargeMillimes", reste.valeur());
        nouveau.put("avecPec", seance.pecId() != null && !seance.horsAccord());
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("operation", "CORRECTION");
        details.put("ancien", ancien);
        details.put("nouveau", nouveau);
        audit.enregistrer(AuditAction.UPDATE_ENCAISSEMENT, TypeRessource.ENCAISSEMENT, e.getId(), e.getPatientId(), details);
        return vue(e, seance, patient);
    }

    private static Conflit nonCorrigeable(String raison) {
        return new ConflitAvecDetails("ENCAISSEMENT_NON_CORRIGEABLE", Map.of("raison", raison));
    }

    private EncaissementVue vue(Encaissement e, SeancePourEncaissement courante, PatientNomVue patient) {
        return vueur.vue(e, courante, patient);
    }

    private PatientNomVue patient(UUID patientId) {
        return vueur.patientOu404(patientId);
    }
}
