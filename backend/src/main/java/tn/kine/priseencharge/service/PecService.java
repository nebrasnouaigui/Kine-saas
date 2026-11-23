package tn.kine.priseencharge.service;

import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.service.AuditService;
import tn.kine.commun.crypto.DomaineIndex;
import tn.kine.commun.crypto.Hmac;
import tn.kine.commun.erreur.Exceptions.Conflit;
import tn.kine.commun.erreur.Exceptions.ConflitAvecDetails;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;
import tn.kine.commun.securite.UtilisateurCourant;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.patient.service.PatientPourPec;
import tn.kine.patient.service.PatientResumeLecture;
import tn.kine.priseencharge.domain.DecisionAccord;
import tn.kine.priseencharge.domain.PriseEnCharge;
import tn.kine.priseencharge.domain.PriseEnChargeRepository;
import tn.kine.priseencharge.domain.StatutCycle;
import tn.kine.priseencharge.service.VuesPec.PagePec;
import tn.kine.priseencharge.service.VuesPec.PatientRefVue;
import tn.kine.priseencharge.service.VuesPec.PecResumeVue;
import tn.kine.priseencharge.service.VuesPec.PecVue;
import tn.kine.priseencharge.service.VuesPec.PreSaisieVue;
import tn.kine.referentiel.service.CentreCnamService;
import tn.kine.rendezvous.service.RattachementSerie;
import tn.kine.utilisateur.service.PraticienResolver;
import tn.kine.utilisateur.service.PraticienResume;
import tn.kine.utilisateur.service.Praticiens;

/**
 * Cas d'usage de la PEC (S4). Tout est filtré par cabinet (ADR-002) ; chaque écriture ET chaque lecture sont auditées dans la même transaction
 * (échec fermé, ADR-006), donc AUCUN cas d'usage n'est {@code readOnly}. Le n° d'assuré, la racine, la clé, le nom de l'assuré et la qualité
 * ne vont JAMAIS dans l'audit ni dans les logs. Verrou de la PEC ({@code findByIdForUpdate}) pour tout ce qui peut changer les compteurs ou
 * le cycle (ordre global : praticien, PEC, rendez-vous ; ce service ne prend JAMAIS le verrou praticien). Aucune méthode ne pose DEPOSEE ni
 * REMBOURSEE (S4-17).
 */
@Service
public class PecService {

    private final PriseEnChargeRepository pecs;
    private final PatientResumeLecture patients;
    private final PraticienResolver resolver;
    private final Praticiens praticiens;
    private final CentreCnamService centres;
    private final CompteursPecService compteurs;
    private final VerrouEtPlacesPec verrou;
    private final RattachementSerie rattachement;
    private final AuditService audit;
    private final Hmac hmac;
    private final Clock clock;
    private final GardePecFacturee gardeFacturee;

    public PecService(PriseEnChargeRepository pecs, PatientResumeLecture patients, PraticienResolver resolver, Praticiens praticiens,
                      CentreCnamService centres, CompteursPecService compteurs, VerrouEtPlacesPec verrou, RattachementSerie rattachement,
                      GardePecFacturee gardeFacturee, AuditService audit, Hmac hmac, Clock clock) {
        this.gardeFacturee = gardeFacturee;
        this.pecs = pecs;
        this.patients = patients;
        this.resolver = resolver;
        this.praticiens = praticiens;
        this.centres = centres;
        this.compteurs = compteurs;
        this.verrou = verrou;
        this.rattachement = rattachement;
        this.audit = audit;
        this.hmac = hmac;
        this.clock = clock;
    }

    private static UtilisateurCourant acteur() {
        return TenantContext.utilisateurCourant().orElseThrow(() -> new IllegalStateException("cas d'usage PEC sans utilisateur authentifié"));
    }

    // ---- création ----

    @Transactional
    public PecVue creer(DonneesPec d) {
        UtilisateurCourant u = acteur();
        PatientPourPec patient = patients.pourPec(d.patientId()).orElseThrow(RessourceIntrouvable::new); // inconnu, archivé ou autre cabinet : 404
        UUID responsable = resolver.resoudre(u.cabinetId(), d.responsableId(), u.utilisateurId(), "responsableId");
        PriseEnCharge.Valeurs v = valeurs(u.cabinetId(), d.bureauCnam(), d.annee(), d.numeroOrdre(), d.qualite(), vide(d.affiliationRacine()),
                vide(d.affiliationCle()), vide(d.nomAssure()), d.nbPrescrites(), d.tarifCnamMillimes(), d.frequenceParSemaine(), vide(d.referenceOrdonnance()));
        verifierCodeLibre(u.cabinetId(), v, null);
        PriseEnCharge p = PriseEnCharge.creer(UUID.randomUUID(), patient.id(), responsable, v, clock.instant());
        pecs.saveAndFlush(p); // la contrainte ux_pec_code arbitre les courses (409 CODE_PEC_DEJA_UTILISE par le handler)
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("responsableId", responsable.toString());
        details.put("nbPrescrites", p.getNbPrescrites());
        audit.enregistrer(AuditAction.CREATE_PEC, TypeRessource.PEC, p.getId(), p.getPatientId(), details);
        return vue(u.cabinetId(), p, new PatientRefVue(patient.id(), patient.nom(), patient.prenom(), patient.consentementRecueilli()));
    }

    // ---- lecture ----

    @Transactional
    public PecVue lire(UUID id) {
        UtilisateurCourant u = acteur();
        PriseEnCharge p = pecs.findByIdAndCabinetId(id, u.cabinetId()).orElseThrow(RessourceIntrouvable::new);
        audit.enregistrer(AuditAction.READ_PEC, TypeRessource.PEC, p.getId(), p.getPatientId(), Map.of());
        return vue(u.cabinetId(), p, null);
    }

    @Transactional
    public PagePec lister(UUID patientId, StatutCycle cycle, int page, int size) {
        UtilisateurCourant u = acteur();
        Page<PriseEnCharge> resultat = pecs.rechercher(u.cabinetId(), patientId, cycle, page, size);
        Map<String, String> noms = centres.nomsParCodes(resultat.stream().map(PriseEnCharge::getBureauCnam).toList());
        Map<UUID, CompteursPecService.Detail> details = compteurs.de(u.cabinetId(), resultat.getContent());
        List<PecResumeVue> contenu = resultat.stream().map(p -> new PecResumeVue(p.getId(), p.getPatientId(),
                CodePec.formater(p.getBureauCnam(), p.getAnnee(), p.getNumeroOrdre()), p.getBureauCnam(), noms.get(p.getBureauCnam().trim()),
                p.getStatutAccord(), p.getStatutCycle(), details.get(p.getId()).compteurs())).toList();
        Map<String, Object> audite = new LinkedHashMap<>();
        audite.put("page", page);
        audite.put("size", size);
        if (cycle != null) audite.put("statutCycle", cycle.name());
        // l'identifiant d'un patient absent du cabinet (autre cabinet, inconnu) n'est pas écrit dans le journal de ce cabinet
        UUID patientAudite = patientId != null && patients.resume(patientId).isPresent() ? patientId : null;
        audit.enregistrer(AuditAction.LIST_PEC, TypeRessource.PEC, null, patientAudite, audite);
        return new PagePec(contenu, page, size, resultat.getTotalElements());
    }

    @Transactional
    public PreSaisieVue preSaisie(UUID patientId) {
        UtilisateurCourant u = acteur();
        PatientPourPec patient = patients.pourPec(patientId).orElseThrow(RessourceIntrouvable::new);
        PrefillAffiliation.Affiliation a = PrefillAffiliation.decouper(patient.affiliationParDefaut());
        PraticienResume responsable = null;
        try {
            UUID id = resolver.resoudre(u.cabinetId(), null, u.utilisateurId(), "responsableId");
            responsable = praticiens.resumes(u.cabinetId(), List.of(id)).get(id);
        } catch (ValidationMetier e) {
            // aucun responsable par défaut : le formulaire demande de choisir
        }
        audit.enregistrer(AuditAction.READ_PEC, TypeRessource.PEC, null, patient.id(), Map.of("operation", "PRE_SAISIE"));
        return new PreSaisieVue(new PatientRefVue(patient.id(), patient.nom(), patient.prenom(), patient.consentementRecueilli()), patient.typeAssure(),
                SuggestionQualite.suggerer(patient.typeAssure()).orElse(null), a.racine(), a.cle(), responsable);
    }

    // ---- modification des champs ----

    @Transactional
    public PecVue modifier(UUID id, DonneesPec d, long version) {
        UtilisateurCourant u = acteur();
        PriseEnCharge p = verrouiller(u.cabinetId(), id, version);
        if (p.getStatutCycle().verrouille()) throw new Conflit("PEC_VERROUILLEE");
        UUID responsable = d.responsableId() == null ? null : resolver.resoudre(u.cabinetId(), d.responsableId(), u.utilisateurId(), "responsableId");
        // remplacement complet (M-2) : chaque valeur du corps est la nouvelle valeur ; null efface un champ facultatif
        PriseEnCharge.Valeurs v = valeurs(u.cabinetId(), d.bureauCnam(), d.annee(), d.numeroOrdre(), d.qualite(), vide(d.affiliationRacine()),
                vide(d.affiliationCle()), vide(d.nomAssure()), d.nbPrescrites(), d.tarifCnamMillimes(), d.frequenceParSemaine(), vide(d.referenceOrdonnance()));
        List<String> champs = p.champsModifies(v, responsable);
        if (champs.isEmpty()) return vue(u.cabinetId(), p, null); // rien n'a changé : ni écriture, ni audit
        List<String> refuses = ReglesPec.champsRefuses(p.getStatutCycle(), champs);
        if (!refuses.isEmpty()) throw new ConflitAvecDetails("PEC_FIGEE", Map.of("champsManquants", refuses));
        if (champs.contains("bureauCnam") || champs.contains("annee") || champs.contains("numeroOrdre")) verifierCodeLibre(u.cabinetId(), v, p.getId());
        p.appliquer(v, responsable, clock.instant());
        pecs.saveAndFlush(p);
        audit.enregistrer(AuditAction.UPDATE_PEC, TypeRessource.PEC, p.getId(), p.getPatientId(), Map.of("operation", "CHAMPS", "champs", champs));
        return vue(u.cabinetId(), p, null);
    }

    // ---- accord ----

    @Transactional
    public PecVue enregistrerAccord(UUID id, DecisionAccord decision, Integer nbAutorisees, long version) {
        UtilisateurCourant u = acteur();
        if (decision == DecisionAccord.ACCORDEE && nbAutorisees == null) throw new ValidationMetier("nbAutorisees", "REQUIRED");
        PriseEnCharge p = verrouiller(u.cabinetId(), id, version);
        if (!ReglesPec.accordEnregistrable(p.getStatutCycle())) throw new Conflit("PEC_VERROUILLEE");
        var ancienStatut = p.getStatutAccord();
        int ancienNb = p.getNbAutorisees();
        ReglesPec.AccordCalcule a = ReglesPec.calculerAccord(decision, nbAutorisees, p.getNbPrescrites());
        p.enregistrerAccord(a.statut(), a.nbAutorisees(), clock.instant()); // JAMAIS de recalcul des séances déjà rattachées (ADR-024)
        pecs.saveAndFlush(p);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("operation", "ACCORD");
        details.put("statutAccord", Map.of("ancien", ancienStatut.name(), "nouveau", a.statut().name()));
        details.put("nbAutorisees", Map.of("ancien", ancienNb, "nouveau", a.nbAutorisees()));
        audit.enregistrer(AuditAction.UPDATE_PEC, TypeRessource.PEC, p.getId(), p.getPatientId(), details);
        return vue(u.cabinetId(), p, null);
    }

    // ---- confirmation et réouverture ----

    @Transactional
    public PecVue confirmer(UUID id, long version) {
        UtilisateurCourant u = acteur();
        PriseEnCharge p = verrouiller(u.cabinetId(), id, version);
        if (p.getStatutCycle().verrouille()) throw new Conflit("PEC_VERROUILLEE");
        var refus = ReglesPec.refusConfirmation(p.getStatutCycle(), p.getStatutAccord());
        if (refus.isPresent()) throw new Conflit(refus.get());
        List<String> manquants = champsManquants(p);
        if (!manquants.isEmpty()) throw new ConflitAvecDetails("PEC_INCOMPLETE", Map.of("champsManquants", manquants));
        var ancien = p.getStatutCycle();
        p.confirmer(u.utilisateurId(), clock.instant()); // le statut d'accord ne change pas
        pecs.saveAndFlush(p);
        audit.enregistrer(AuditAction.UPDATE_PEC, TypeRessource.PEC, p.getId(), p.getPatientId(), Map.of("operation", "CONFIRMATION",
                "statutCycle", Map.of("ancien", ancien.name(), "nouveau", p.getStatutCycle().name())));
        return vue(u.cabinetId(), p, null);
    }

    @Transactional
    public PecVue rouvrir(UUID id, long version) {
        UtilisateurCourant u = acteur();
        PriseEnCharge p = verrouiller(u.cabinetId(), id, version);
        if (p.getStatutCycle().verrouille()) throw new Conflit("PEC_VERROUILLEE");
        if (!ReglesPec.reouverturePossible(p.getStatutCycle())) throw new Conflit("TRANSITION_INTERDITE");
        gardeFacturee.verifierReouverture(p.getId()); // 409 PEC_FACTUREE : annuler la facture CNAM par un avoir d'abord (S6b)
        var ancien = p.getStatutCycle();
        p.rouvrir(clock.instant());
        pecs.saveAndFlush(p);
        audit.enregistrer(AuditAction.UPDATE_PEC, TypeRessource.PEC, p.getId(), p.getPatientId(), Map.of("operation", "REOUVERTURE",
                "statutCycle", Map.of("ancien", ancien.name(), "nouveau", p.getStatutCycle().name())));
        return vue(u.cabinetId(), p, null);
    }

    // ---- rattachement d'une série (S4-19) ----

    @Transactional
    public PecVue rattacherSerie(UUID id, UUID serieId, boolean confirmerHorsAccord) {
        UtilisateurCourant u = acteur();
        VerrouEtPlacesPec.Verrouillee v = verrou.verrouillerEtLire(id, null); // verrou PEC puis places, jamais de verrou praticien
        PriseEnCharge p = v.pec();
        RattachementSerie.Resultat r = rattachement.rattacher(serieId, id, p.getPatientId(), v.places(), confirmerHorsAccord);
        if (r.nbRattaches() == 0) return vue(u.cabinetId(), p, null); // rien n'a été écrit : pas de ligne d'audit à vide
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("operation", "RATTACHEMENT");
        details.put("serieId", serieId.toString());
        details.put("nbRattaches", r.nbRattaches());
        details.put("nbHorsAccord", r.nbHorsAccord());
        details.put("rendezVousIds", r.rendezVousIds().stream().map(UUID::toString).toList());
        audit.enregistrer(AuditAction.UPDATE_PEC, TypeRessource.PEC, p.getId(), p.getPatientId(), details);
        return vue(u.cabinetId(), p, null);
    }

    // ---- communs ----

    private PriseEnCharge verrouiller(UUID cabinetId, UUID id, long version) {
        PriseEnCharge p = pecs.findByIdForUpdate(id, cabinetId).orElseThrow(RessourceIntrouvable::new);
        if (p.getVersion() == null || p.getVersion() != version) throw new Conflit("VERSION_CONFLICT");
        return p;
    }

    private static List<String> champsManquants(PriseEnCharge p) {
        return ReglesPec.champsManquantsPourConfirmer(p.getAffiliationRacine(), p.getAffiliationCle(), p.getNbPrescrites(), p.getTarifCnamMillimes());
    }

    private void verifierCodeLibre(UUID cabinetId, PriseEnCharge.Valeurs v, UUID exclu) {
        pecs.findByCabinetIdAndBureauCnamAndAnneeAndNumeroOrdre(cabinetId, v.bureauCnam(), (short) v.annee(), v.numeroOrdre())
                .filter(autre -> !autre.getId().equals(exclu)).ifPresent(autre -> {
                    throw new Conflit("CODE_PEC_DEJA_UTILISE");
                });
    }

    private PriseEnCharge.Valeurs valeurs(UUID cabinetId, String bureau, Integer annee, Integer numero, tn.kine.priseencharge.domain.QualitePec qualite,
                                          String racine, String cle, String nomAssure, Integer prescrites, Long tarif, Integer frequence, String reference) {
        String bidx = racine != null && cle != null ? hmac.indexAveugle(cabinetId, DomaineIndex.AFFILIATION, racine + cle) : null;
        return new PriseEnCharge.Valeurs(bureau == null ? null : bureau.trim(), annee, numero, qualite, racine, cle, bidx, nomAssure, prescrites, tarif,
                frequence == null ? null : frequence.shortValue(), reference);
    }

    private static String vide(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    /** Vue complète ; {@code patientConnu} évite de relire le patient quand l'appelant l'a déjà. */
    private PecVue vue(UUID cabinetId, PriseEnCharge p, PatientRefVue patientConnu) {
        PatientRefVue patient = patientConnu != null ? patientConnu : patients.resume(p.getPatientId())
                .map(r -> new PatientRefVue(r.id(), r.nom(), r.prenom(), r.consentementRecueilli()))
                .orElse(new PatientRefVue(p.getPatientId(), "", "", false));
        PraticienResume responsable = praticiens.resumes(cabinetId, List.of(p.getResponsableId())).getOrDefault(p.getResponsableId(),
                new PraticienResume(p.getResponsableId(), "", null));
        Map<String, String> noms = centres.nomsParCodes(List.of(p.getBureauCnam()));
        CompteursPecService.Detail detail = compteurs.de(cabinetId, List.of(p)).get(p.getId());
        List<String> manquants = p.getStatutCycle().verrouille() ? new ArrayList<>() : champsManquants(p);
        return new PecVue(p.getId(), p.getVersion() == null ? 0 : p.getVersion(), patient, responsable, p.getBureauCnam(), noms.get(p.getBureauCnam().trim()),
                p.getAnnee(), p.getNumeroOrdre(), CodePec.formater(p.getBureauCnam(), p.getAnnee(), p.getNumeroOrdre()), p.getQualite(),
                p.getAffiliationRacine(), p.getAffiliationCle(), p.getNomAssure(), p.getNbPrescrites(), p.getNbAutorisees(), p.getStatutAccord(),
                p.getStatutCycle(), p.getTarifCnamMillimes(), p.getFrequenceParSemaine(), p.getReferenceOrdonnance(), detail.compteurs(), detail.premiere(),
                detail.derniere(), manquants, AvertissementsPec.pour(p.getBureauCnam(), noms), p.getCreatedAt());
    }
}
