package tn.kine.facturation.service;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.service.AuditService;
import tn.kine.cabinet.service.CabinetInfo;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.cabinet.service.ParametresCabinet;
import tn.kine.commun.erreur.Contraintes;
import tn.kine.commun.erreur.Exceptions.Conflit;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.montant.Millimes;
import tn.kine.commun.numerotation.FormatNumeroDocument;
import tn.kine.commun.numerotation.Numerotation;
import tn.kine.commun.numerotation.PorteeNumerotation;
import tn.kine.commun.numerotation.TypeNumero;
import tn.kine.commun.securite.UtilisateurCourant;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.facturation.domain.Encaissement;
import tn.kine.facturation.domain.EncaissementRepository;
import tn.kine.facturation.domain.Facture;
import tn.kine.facturation.domain.FactureRepository;
import tn.kine.facturation.domain.MotifAvoir;
import tn.kine.facturation.domain.StatutEncaissement;
import tn.kine.facturation.domain.StatutFacture;
import tn.kine.facturation.domain.TypeFacture;
import tn.kine.facturation.service.CalculFacture.Ventilation;
import tn.kine.facturation.service.VuesFacturation.FactureVue;
import tn.kine.facturation.service.VuesFacturation.ResultatEmission;
import tn.kine.patient.service.PatientResume;
import tn.kine.patient.service.PatientResumeLecture;
import tn.kine.rendezvous.service.RendezVousLecture;
import tn.kine.rendezvous.service.RendezVousLecture.SeancePourEncaissement;

/**
 * Facture d'une séance hors CNAM et avoir (S6a T3, ADR-028). Toute écriture ET toute lecture sont auditées dans la même transaction (échec fermé).
 * Aucun nom de client, identification de l'émetteur ni montant dans les logs ni dans l'audit.
 *
 * <p>ORDRE DES VERROUX (plan 3.7) : l'encaissement {@code FOR UPDATE} avec incrément de version (verrou ET détection de double soumission), PUIS le
 * compteur de numérotation (le DERNIER verrou). La facture active est relue AVANT d'allouer : une redemande ne consomme aucun numéro. Le numéro est alloué
 * dans la MÊME transaction que l'INSERT de la facture : un échec ultérieur annule l'incrément, le numéro est réutilisé, jamais de trou (ADR-016).
 * Mode essai : tant que le cabinet n'a pas de validation du comptable, la suite est {@code FACTURE_ESSAI} et le document est marqué {@code essai} ; la suite
 * {@code FACTURE} n'est jamais touchée.
 */
@Service
public class FactureService {

    private final FactureRepository factures;
    private final EncaissementRepository encaissements;
    private final RendezVousLecture seances;
    private final PatientResumeLecture patients;
    private final CabinetService cabinets;
    private final Numerotation numerotation;
    private final AuditService audit;
    private final Clock clock;
    private final TransactionTemplate transaction;

    public FactureService(FactureRepository factures, EncaissementRepository encaissements, RendezVousLecture seances, PatientResumeLecture patients,
                          CabinetService cabinets, Numerotation numerotation, AuditService audit, Clock clock, TransactionTemplate transaction) {
        this.factures = factures;
        this.encaissements = encaissements;
        this.seances = seances;
        this.patients = patients;
        this.cabinets = cabinets;
        this.numerotation = numerotation;
        this.audit = audit;
        this.clock = clock;
        this.transaction = transaction;
    }

    private static UtilisateurCourant acteur() {
        return TenantContext.utilisateurCourant().orElseThrow(() -> new IllegalStateException("cas d'usage facture sans utilisateur authentifié"));
    }

    /**
     * Émet la facture de la séance, ou renvoie celle qui existe déjà (idempotent, aucun numéro consommé).
     *
     * @throws RessourceIntrouvable 404 : encaissement absent du cabinet, ou patient indisponible
     * @throws Conflit              409 DOCUMENT_NON_FACTURABLE (document REÇU : patient avec PEC) ; 409 ENCAISSEMENT_ABANDONNE
     */
    public ResultatEmission emettre(UUID encaissementId) {
        try {
            return transaction.execute(s -> {
                Encaissement e = encaissements.findByIdForUpdate(encaissementId, TenantContext.courant()).orElseThrow(RessourceIntrouvable::new);
                return emettreSousVerrou(e);
            });
        } catch (DataIntegrityViolationException e) {
            if (!Contraintes.violeUnicite(e, Contraintes.FACTURE_ACTIVE)) throw e;
            // course sur l'unicité de la facture active (impossible sous le verrou de l'encaissement, filet) : la gagnante est relue
            return transaction.execute(s -> {
                Encaissement enc = encaissements.findByIdForUpdate(encaissementId, TenantContext.courant()).orElseThrow(RessourceIntrouvable::new);
                return emettreSousVerrou(enc);
            });
        }
    }

    /**
     * Cœur de l'émission, sous le verrou DÉJÀ pris de l'encaissement (ordre global : l'appelant est soit {@link #emettre}, soit le paiement qui amène le solde
     * à 0). Exige une transaction ouverte.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public ResultatEmission emettreSousVerrou(Encaissement e) {
        UUID cabinetId = TenantContext.courant();
        Optional<Facture> active = factures.findActive(e.getId(), cabinetId);
        if (active.isPresent()) {
            FactureVue vue = vue(active.get());
            audit.enregistrer(AuditAction.READ_FACTURE, TypeRessource.FACTURE, vue.id(), vue.patientId(), Map.of());
            return new ResultatEmission(vue, false);
        }
        if (e.getStatut() != StatutEncaissement.OUVERTE) throw new Conflit("ENCAISSEMENT_ABANDONNE");
        if (PolitiqueDocumentPatient.typeDocument(e.getPecId(), e.isHorsAccord()) != TypeDocument.FACTURE || e.getResteAChargeMillimes() <= 0) {
            throw new Conflit("DOCUMENT_NON_FACTURABLE");
        }
        ParametresCabinet parametres = cabinets.parametres(cabinetId);
        CabinetInfo cabinet = cabinets.trouver(cabinetId).orElseThrow(RessourceIntrouvable::new);
        ZoneId fuseau = ZoneId.of(parametres.fuseau());
        Instant maintenant = clock.instant();
        SeancePourEncaissement seance = seances.pourEncaissement(e.getRendezVousId()).orElseThrow(RessourceIntrouvable::new);
        PatientResume patient = patients.resumes(List.of(e.getPatientId())).get(e.getPatientId());
        if (patient == null) throw new RessourceIntrouvable(); // fiche archivée ou indisponible : pas de facture sans nom de client

        Ventilation v = CalculFacture.depuisTtc(Millimes.de(e.getResteAChargeMillimes()), parametres.tauxTvaBp());
        boolean essai = !parametres.facturationReelle();
        TypeNumero suite = essai ? TypeNumero.FACTURE_ESSAI : TypeNumero.FACTURE;
        e.toucher(maintenant); // incrémente la version de la créance (double soumission d'une version périmée)
        int numero = numerotation.allouer(cabinetId, suite, PorteeNumerotation.cle(maintenant, fuseau)); // le DERNIER verrou
        Facture f = factures.saveAndFlush(Facture.emettre(UUID.randomUUID(), e.getId(), e.getPatientId(), essai, PorteeNumerotation.annee(maintenant, fuseau),
                numero, maintenant.atZone(fuseau).toLocalDate(), seance.debut().atZone(fuseau).toLocalDate(), parametres.tauxTvaBp(), v.ttc().valeur(),
                v.ht().valeur(), v.tva().valeur(), nomClient(patient), cabinet.nom(), parametres.identifiantFiscal(), parametres.adresse(),
                acteur().utilisateurId(), maintenant));
        FactureVue vue = vue(f);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("numeroAffiche", vue.numeroAffiche());
        details.put("essai", essai);
        details.put("encaissementId", e.getId().toString());
        details.put("totalTtcMillimes", vue.totalTtcMillimes());
        details.put("tauxTvaBp", vue.tauxTvaBp());
        audit.enregistrer(AuditAction.CREATE_FACTURE, TypeRessource.FACTURE, f.getId(), f.getPatientId(), details);
        return new ResultatEmission(vue, true);
    }

    private static String nomClient(PatientResume p) {
        return (p.prenom() + " " + p.nom()).strip();
    }

    /** Données d'une facture ou d'un avoir à imprimer, auditées (READ_FACTURE) dans la transaction : échec d'audit = échec de la lecture. */
    @Transactional
    public FactureVue lire(UUID id) {
        Facture f = factures.findByIdAndCabinetId(id, TenantContext.courant()).orElseThrow(RessourceIntrouvable::new);
        FactureVue vue = vue(f);
        audit.enregistrer(AuditAction.READ_FACTURE, TypeRessource.FACTURE, f.getId(), f.getPatientId(), Map.of());
        return vue;
    }

    /**
     * Annule une facture par un AVOIR : montants opposés (reprise sans recalcul), SON PROPRE numéro dans la suite de la facture d'origine (essai ou réelle),
     * origine passée à ANNULEE (son numéro reste utilisé), même transaction. L'avoir n'annule PAS les paiements.
     *
     * @throws RessourceIntrouvable 404 : facture absente du cabinet
     * @throws Conflit              409 FACTURE_DEJA_ANNULEE : facture déjà annulée, ou la ligne visée est un avoir
     */
    public FactureVue avoir(UUID factureId, MotifAvoir motif) {
        try {
            return transaction.execute(s -> avoirDansTransaction(factureId, motif));
        } catch (DataIntegrityViolationException e) {
            if (Contraintes.violeUnicite(e, Contraintes.AVOIR_ORIGINE)) throw new Conflit("FACTURE_DEJA_ANNULEE"); // filet : un seul avoir par facture
            throw e;
        }
    }

    private FactureVue avoirDansTransaction(UUID factureId, MotifAvoir motif) {
        UUID cabinetId = TenantContext.courant();
        UUID encaissementId = factures.findEncaissementId(factureId, cabinetId).orElseThrow(RessourceIntrouvable::new);
        Encaissement enc = encaissements.findByIdForUpdate(encaissementId, cabinetId).orElseThrow(RessourceIntrouvable::new); // (4) puis (5) le compteur
        Facture origine = factures.findByIdAndCabinetId(factureId, cabinetId).orElseThrow(RessourceIntrouvable::new); // relue APRÈS le verrou
        if (origine.getType() == TypeFacture.AVOIR || origine.getStatut() == StatutFacture.ANNULEE) throw new Conflit("FACTURE_DEJA_ANNULEE");

        ZoneId fuseau = cabinets.fuseau(cabinetId);
        Instant maintenant = clock.instant();
        enc.toucher(maintenant);
        TypeNumero suite = PorteeNumerotation.suiteAvoir(origine.isEssai() ? TypeNumero.FACTURE_ESSAI : TypeNumero.FACTURE);
        int numero = numerotation.allouer(cabinetId, suite, PorteeNumerotation.cle(maintenant, fuseau));
        Ventilation avoir = CalculFacture.avoirDe(new Ventilation(Millimes.de(origine.getTotalTtcMillimes()), Millimes.de(origine.getTotalHtMillimes()),
                Millimes.de(origine.getTotalTvaMillimes())));
        Facture f = Facture.avoirDe(UUID.randomUUID(), origine, PorteeNumerotation.annee(maintenant, fuseau), numero, maintenant.atZone(fuseau).toLocalDate(),
                motif, avoir.ttc().valeur(), avoir.ht().valeur(), avoir.tva().valeur(), acteur().utilisateurId(), maintenant);
        origine.annuler();
        f = factures.saveAndFlush(f);
        FactureVue vue = vue(f);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("factureOrigineId", origine.getId().toString());
        details.put("motif", motif.name());
        details.put("numeroAffiche", vue.numeroAffiche());
        details.put("essai", f.isEssai());
        details.put("totalTtcMillimes", vue.totalTtcMillimes());
        audit.enregistrer(AuditAction.CREATE_AVOIR, TypeRessource.FACTURE, f.getId(), f.getPatientId(), details);
        return vue;
    }

    static FactureVue vue(Facture f) {
        return new FactureVue(f.getId(), f.getType(), f.isEssai(), f.getAnnee(), f.getNumero(), FormatNumeroDocument.facture(f.getAnnee(), f.getNumero(), f.isEssai()),
                f.getStatut(), f.getDateEmission(), f.getDatePrestation(), f.getEncaissementId(), f.getPatientId(), f.getFactureOrigineId(), f.getMotifAvoir(),
                f.getTauxTvaBp(), f.getTotalTtcMillimes(), f.getTotalHtMillimes(), f.getTotalTvaMillimes(), f.getClientNom(), f.getEmetteurNom(),
                f.getEmetteurIdentifiantFiscal(), f.getEmetteurAdresse());
    }

}
