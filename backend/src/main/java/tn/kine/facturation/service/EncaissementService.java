package tn.kine.facturation.service;

import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.service.AuditService;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.commun.erreur.Contraintes;
import tn.kine.commun.erreur.Exceptions.Conflit;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;
import tn.kine.commun.montant.Millimes;
import tn.kine.commun.numerotation.FormatNumeroDocument;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.facturation.domain.Encaissement;
import tn.kine.facturation.domain.EncaissementRepository;
import tn.kine.facturation.domain.Facture;
import tn.kine.facturation.domain.FactureRepository;
import tn.kine.facturation.domain.StatutEncaissement;
import tn.kine.facturation.service.VuesFacturation.EncaissementVue;
import tn.kine.facturation.service.VuesFacturation.FactureRefVue;
import tn.kine.facturation.service.VuesFacturation.PatientNomVue;
import tn.kine.facturation.service.VuesFacturation.ResultatOuverture;
import tn.kine.patient.service.PatientResume;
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
    private final FactureRepository factures;
    private final RendezVousLecture seances;
    private final PecLecture pecs;
    private final PatientResumeLecture patients;
    private final CabinetService cabinets;
    private final AuditService audit;
    private final Clock clock;
    private final TransactionTemplate transaction;

    public EncaissementService(EncaissementRepository encaissements, FactureRepository factures, RendezVousLecture seances, PecLecture pecs,
                               PatientResumeLecture patients, CabinetService cabinets, AuditService audit, Clock clock, TransactionTemplate transaction) {
        this.encaissements = encaissements;
        this.factures = factures;
        this.seances = seances;
        this.pecs = pecs;
        this.patients = patients;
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
     * Assemble la vue : solde, document, avertissements et signal de régularisation sont CALCULÉS (jamais stockés). {@code courante} est l'état actuel de
     * la séance ({@code null} si elle a disparu : aucun signal).
     */
    private EncaissementVue vue(Encaissement e, SeancePourEncaissement courante, PatientNomVue patient) {
        Regularisation regularisation = courante == null ? Regularisation.AUCUNE
                : RegularisationCalcul.evaluer(e.getPecId(), e.isHorsAccord(), courante.pecId(), courante.horsAccord());
        List<AvertissementEncaissement> avertissements = new ArrayList<>();
        if (e.getPecId() != null && !e.isHorsAccord() && e.getPartCnamMillimes() == 0) avertissements.add(AvertissementEncaissement.TARIF_PEC_MANQUANT);
        if (regularisation.requise()) avertissements.add(AvertissementEncaissement.PART_CNAM_A_REGULARISER);
        long totalPaye = 0; // les paiements arrivent avec la tranche T4
        return new EncaissementVue(e.getId(), e.getVersion() == null ? 0 : e.getVersion(), e.getRendezVousId(), patient, e.getPecId(),
                e.isHorsAccord(), courante == null ? null : courante.debut(), e.getTarifTotalMillimes(), e.getPartCnamMillimes(), e.getResteAChargeMillimes(),
                totalPaye, e.getResteAChargeMillimes() - totalPaye, e.getStatut(), PolitiqueDocumentPatient.typeDocument(e.getPecId(), e.isHorsAccord()),
                List.of(), factureRef(e.getId()), regularisation, avertissements);
    }

    /** Dernière FACTURE de la créance (annulée ou non) : l'écran montre une facture annulée et propose d'en émettre une autre. */
    private FactureRefVue factureRef(UUID encaissementId) {
        Optional<Facture> f = factures.findFirstByEncaissementIdAndCabinetIdAndTypeOrderByCreatedAtDescIdDesc(encaissementId, TenantContext.courant(),
                tn.kine.facturation.domain.TypeFacture.FACTURE);
        return f.map(x -> new FactureRefVue(x.getId(), FormatNumeroDocument.facture(x.getAnnee(), x.getNumero(), x.isEssai()), x.getStatut().name(),
                x.getType().name(), x.isEssai())).orElse(null);
    }

    private PatientNomVue patient(UUID patientId) {
        PatientResume r = patients.resumes(List.of(patientId)).get(patientId);
        if (r == null) throw new RessourceIntrouvable(); // patient archivé ou indisponible : jamais 200 avec un nom vide (minimisation)
        return new PatientNomVue(patientId, r.nom(), r.prenom());
    }
}
