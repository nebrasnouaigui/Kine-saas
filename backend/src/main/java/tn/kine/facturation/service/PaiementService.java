package tn.kine.facturation.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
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
import tn.kine.commun.numerotation.Numerotation;
import tn.kine.commun.numerotation.PorteeNumerotation;
import tn.kine.commun.numerotation.TypeNumero;
import tn.kine.commun.securite.UtilisateurCourant;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.facturation.domain.Encaissement;
import tn.kine.facturation.domain.EncaissementRepository;
import tn.kine.facturation.domain.ModePaiement;
import tn.kine.facturation.domain.PaiementPatient;
import tn.kine.facturation.domain.PaiementPatientRepository;
import tn.kine.facturation.domain.Recu;
import tn.kine.facturation.domain.RecuRepository;
import tn.kine.facturation.domain.StatutEncaissement;
import tn.kine.facturation.domain.TotalPaiement;
import tn.kine.facturation.domain.TypePaiement;
import tn.kine.facturation.service.VuesFacturation.EncaissementVue;
import tn.kine.facturation.service.VuesFacturation.FactureVue;
import tn.kine.facturation.service.VuesFacturation.PaiementEmisVue;
import tn.kine.facturation.service.VuesFacturation.PatientNomVue;
import tn.kine.facturation.service.VuesFacturation.RecuVue;
import tn.kine.facturation.service.VuesFacturation.ResultatEmission;
import tn.kine.rendezvous.service.RendezVousLecture;
import tn.kine.rendezvous.service.RendezVousLecture.SeancePourEncaissement;

/**
 * Paiements d'une créance et annulation (S6a T4 et T5, ADR-025). Tout est filtré par cabinet (ADR-002) ; chaque écriture est auditée dans la même
 * transaction (échec fermé, ADR-006). Aucun nom de patient ni montant nominatif dans les logs ; l'audit ne porte que des identifiants, des montants en
 * millimes, le mode et le numéro.
 *
 * <p>ORDRE DES VERROUX (plan 3.7) : la ligne {@code encaissement} {@code FOR UPDATE} EST LE PREMIER accès à la créance (jamais de lecture simple avant : elle
 * resterait périmée après l'attente du verrou), PUIS le compteur de numérotation (le dernier verrou). Le numéro du reçu est alloué dans la MÊME transaction
 * que le paiement : tout échec ultérieur (audit compris) annule l'incrément, donc aucun trou (ADR-016). Contrôles dans l'ordre : créance OUVERTE, séance
 * relue EFFECTUE, montant dans 1..solde (400 OUT_OF_RANGE), version (409 VERSION_CONFLICT : double soumission). Le montant est donc contrôlé avant la version :
 * deux paiements simultanés qui épuiseraient le solde donnent un succès et un 400, jamais un surpaiement.
 */
@Service
public class PaiementService {

    private static final String MENTION_RECU = "recu.mention";

    private final EncaissementRepository encaissements;
    private final PaiementPatientRepository paiements;
    private final RecuRepository recus;
    private final RendezVousLecture seances;
    private final VueurEncaissement vueur;
    private final FactureService factures;
    private final Numerotation numerotation;
    private final CabinetService cabinets;
    private final AuditService audit;
    private final Clock clock;
    private final TransactionTemplate transaction;

    public PaiementService(EncaissementRepository encaissements, PaiementPatientRepository paiements, RecuRepository recus, RendezVousLecture seances,
                           VueurEncaissement vueur, FactureService factures, Numerotation numerotation, CabinetService cabinets, AuditService audit, Clock clock,
                           TransactionTemplate transaction) {
        this.encaissements = encaissements;
        this.paiements = paiements;
        this.recus = recus;
        this.seances = seances;
        this.vueur = vueur;
        this.factures = factures;
        this.numerotation = numerotation;
        this.cabinets = cabinets;
        this.audit = audit;
        this.clock = clock;
        this.transaction = transaction;
    }

    private static UtilisateurCourant acteur() {
        return TenantContext.utilisateurCourant().orElseThrow(() -> new IllegalStateException("cas d'usage paiement sans utilisateur authentifié"));
    }

    /**
     * Enregistre un paiement. Reçu numéroté pour un document RECU (patient avec PEC) ; facture émise dans la MÊME transaction quand le solde devient nul pour
     * un document FACTURE (patient hors CNAM) ; rien pour un paiement partiel hors CNAM.
     *
     * @throws RessourceIntrouvable 404 : créance absente du cabinet, ou patient archivé
     * @throws Conflit              409 ENCAISSEMENT_ABANDONNE, SEANCE_NON_EFFECTUEE, VERSION_CONFLICT
     * @throws ValidationMetier     400 montantMillimes OUT_OF_RANGE (de 1 au solde)
     */
    public PaiementEmisVue payer(UUID encaissementId, long montantMillimes, ModePaiement mode, long version) {
        return transaction.execute(s -> payerDansTransaction(encaissementId, montantMillimes, mode, version));
    }

    private PaiementEmisVue payerDansTransaction(UUID encaissementId, long montantMillimes, ModePaiement mode, long version) {
        UUID cabinetId = TenantContext.courant();
        Encaissement e = encaissements.findByIdForUpdate(encaissementId, cabinetId).orElseThrow(RessourceIntrouvable::new); // (4) premier accès à la créance
        PatientNomVue patient = vueur.patientOu404(e.getPatientId()); // 404 avant toute écriture
        if (e.getStatut() != StatutEncaissement.OUVERTE) throw new Conflit("ENCAISSEMENT_ABANDONNE");
        SeancePourEncaissement seance = seances.pourEncaissement(e.getRendezVousId()).orElseThrow(RessourceIntrouvable::new);
        if (!seance.effectue()) throw new Conflit("SEANCE_NON_EFFECTUEE");

        Millimes solde = solde(e);
        if (montantMillimes < 1 || montantMillimes > solde.valeur()) throw new ValidationMetier("montantMillimes", "OUT_OF_RANGE");
        if (e.getVersion() == null || e.getVersion() != version) throw new Conflit("VERSION_CONFLICT");

        ZoneId fuseau = cabinets.fuseau(cabinetId);
        Instant maintenant = clock.instant();
        PaiementPatient p = paiements.saveAndFlush(PaiementPatient.payer(UUID.randomUUID(), e.getId(), montantMillimes, mode, maintenant.atZone(fuseau).toLocalDate(),
                acteur().utilisateurId(), maintenant));
        e.toucher(maintenant);
        encaissements.saveAndFlush(e); // verrou ET incrément de version (la double soumission d'une version périmée échoue)

        Millimes nouveauSolde = solde.moins(Millimes.de(montantMillimes));
        TypeDocument document = PolitiqueDocumentPatient.typeDocument(e.getPecId(), e.isHorsAccord());
        Recu recu = null;
        FactureVue facture = null;
        if (document == TypeDocument.RECU) {
            int numero = numerotation.allouer(cabinetId, TypeNumero.RECU, PorteeNumerotation.cle(maintenant, fuseau)); // (5) le DERNIER verrou
            recu = recus.saveAndFlush(Recu.emettre(UUID.randomUUID(), p.getId(), PorteeNumerotation.annee(maintenant, fuseau), numero, maintenant));
        } else if (nouveauSolde.valeur() == 0) {
            ResultatEmission emission = factures.emettreSousVerrou(e); // même transaction, même verrou de créance
            facture = emission.facture();
        }

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("encaissementId", e.getId().toString());
        details.put("mode", mode.name());
        details.put("montantMillimes", montantMillimes);
        details.put("typeDocument", document.name());
        if (recu != null) details.put("numeroAffiche", FormatNumeroDocument.recu(recu.getAnnee(), recu.getNumero()));
        if (facture != null) details.put("factureNumeroAffiche", facture.numeroAffiche());
        audit.enregistrer(AuditAction.CREATE_PAIEMENT, TypeRessource.PAIEMENT, p.getId(), e.getPatientId(), details);

        EncaissementVue vue = vueur.vue(e, seance, patient);
        return new PaiementEmisVue(VueurEncaissement.vuePaiement(p, recu == null ? null : recu.getId()), recu == null ? null : vueRecu(recu, p, patient, seance), facture, vue);
    }

    /**
     * Annule un paiement par une ÉCRITURE INVERSE (même montant et même mode, date = jour de la saisie) : rien n'est supprimé ni modifié sauf le statut du
     * reçu (ANNULE, numéro conservé). Une facture n'est pas touchée (elle documente la vente, pas le règlement).
     *
     * @throws RessourceIntrouvable 404 : paiement absent du cabinet, ou patient archivé
     * @throws Conflit              409 PAIEMENT_DEJA_ANNULE : paiement déjà annulé, ou la ligne visée est elle-même une annulation
     */
    public PaiementEmisVue annuler(UUID paiementId) {
        try {
            return transaction.execute(s -> annulerDansTransaction(paiementId));
        } catch (DataIntegrityViolationException e) {
            if (Contraintes.violeUnicite(e, Contraintes.PAIEMENT_ANNULATION)) throw new Conflit("PAIEMENT_DEJA_ANNULE"); // filet : une seule annulation par paiement
            throw e;
        }
    }

    private PaiementEmisVue annulerDansTransaction(UUID paiementId) {
        UUID cabinetId = TenantContext.courant();
        PaiementPatient cible = paiements.findByIdAndCabinetId(paiementId, cabinetId).orElseThrow(RessourceIntrouvable::new); // ligne immuable : lecture simple sûre
        Encaissement e = encaissements.findByIdForUpdate(cible.getEncaissementId(), cabinetId).orElseThrow(RessourceIntrouvable::new); // (4) puis rien d'autre
        PatientNomVue patient = vueur.patientOu404(e.getPatientId());
        if (cible.getType() == TypePaiement.ANNULATION || paiements.existsByAnnulePaiementIdAndCabinetId(paiementId, cabinetId)) {
            throw new Conflit("PAIEMENT_DEJA_ANNULE");
        }
        ZoneId fuseau = cabinets.fuseau(cabinetId);
        Instant maintenant = clock.instant();
        PaiementPatient annulation = paiements.saveAndFlush(PaiementPatient.annulationDe(UUID.randomUUID(), cible, maintenant.atZone(fuseau).toLocalDate(),
                acteur().utilisateurId(), maintenant));
        Recu recu = recus.findByPaiementIdAndCabinetId(paiementId, cabinetId).orElse(null);
        if (recu != null) {
            recu.annuler();
            recu = recus.saveAndFlush(recu);
        }
        e.toucher(maintenant);
        encaissements.saveAndFlush(e);

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("encaissementId", e.getId().toString());
        details.put("paiementAnnuleId", paiementId.toString());
        details.put("mode", cible.getMode().name());
        details.put("montantMillimes", cible.getMontantMillimes());
        if (recu != null) details.put("numeroAffiche", FormatNumeroDocument.recu(recu.getAnnee(), recu.getNumero()));
        audit.enregistrer(AuditAction.CANCEL_PAIEMENT, TypeRessource.PAIEMENT, annulation.getId(), e.getPatientId(), details);

        SeancePourEncaissement seance = seances.pourEncaissement(e.getRendezVousId()).orElse(null);
        EncaissementVue vue = vueur.vue(e, seance, patient);
        return new PaiementEmisVue(VueurEncaissement.vuePaiement(annulation, null), recu == null ? null : vueRecu(recu, cible, patient, seance), null, vue);
    }

    /** Solde courant d'une créance, calculé depuis les lignes (jamais stocké). */
    private Millimes solde(Encaissement e) {
        Millimes paye = Millimes.ZERO;
        Millimes annule = Millimes.ZERO;
        for (TotalPaiement t : paiements.totaux(List.of(e.getId()), TenantContext.courant())) {
            if (t.type() == TypePaiement.PAIEMENT) paye = paye.plus(Millimes.de(t.total())); else annule = annule.plus(Millimes.de(t.total()));
        }
        return SoldeCalcul.solde(Millimes.de(e.getResteAChargeMillimes()), paye, annule);
    }

    /** Vue d'un reçu : les données de PAIEMENT et du patient sont celles du paiement reçu (le reçu d'une annulation reste celui du paiement annulé). */
    static RecuVue vueRecu(Recu r, PaiementPatient paiement, PatientNomVue patient, SeancePourEncaissement seance) {
        LocalDate datePaiement = paiement.getDatePaiement();
        return new RecuVue(r.getId(), paiement.getEncaissementId(), paiement.getId(), r.getAnnee(), r.getNumero(), FormatNumeroDocument.recu(r.getAnnee(), r.getNumero()), r.getStatut(), patient,
                seance == null ? null : seance.debut(), paiement.getMontantMillimes(), paiement.getMode(), datePaiement, MENTION_RECU);
    }
}
