package tn.kine.rendezvous.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.service.AuditService;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.cabinet.service.JoursFeriesService;
import tn.kine.cabinet.service.ParametresCabinet;
import tn.kine.commun.duree.ReglesDuree;
import tn.kine.commun.erreur.Contraintes;
import tn.kine.commun.erreur.Exceptions.ConflitAvecDetails;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.securite.UtilisateurCourant;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.patient.service.PatientResumeLecture;
import tn.kine.rendezvous.SurConflit;
import tn.kine.rendezvous.domain.RendezVous;
import tn.kine.rendezvous.domain.RendezVousRepository;
import tn.kine.rendezvous.domain.SerieSeances;
import tn.kine.rendezvous.domain.SerieSeancesRepository;
import tn.kine.rendezvous.service.DetecteurConflits.RdvExistant;
import tn.kine.utilisateur.service.PraticienResolver;
import tn.kine.utilisateur.service.PraticienResume;
import tn.kine.utilisateur.service.Praticiens;

/**
 * Séries de séances (S3). Création en UNE transaction (tout ou rien) ; la vérification des conflits en Java a la même sémantique que
 * la contrainte {@code ex_rendez_vous_creneau} (ADR-022), qui reste l'arbitre en cas de course : une violation (23P01), un deadlock (40P01) ou un échec de sérialisation (40001) annule toute la
 * série, puis les conflits sont relus dans une NOUVELLE transaction (celle qui a échoué est inutilisable) pour répondre 409.
 * Le praticien est verrouillé (Praticiens#verrouiller) avant la lecture des conflits : les créations concurrentes
 * se sérialisent, le deadlock n'arrive plus ; la traduction 40P01/40001 en 409 reste un filet. Jamais de nom de patient dans l'audit ni dans les logs.
 */
@Service
public class SerieService {

    private final RendezVousRepository rendezVous;
    private final SerieSeancesRepository series;
    private final PatientResumeLecture patients;
    private final Praticiens praticiens;
    private final PraticienResolver resolver;
    private final CabinetService cabinets;
    private final JoursFeriesService joursFeries;
    private final AuditService audit;
    private final VuesRendezVous vues;
    private final ControleAccord controleAccord;
    private final PlatformTransactionManager transactions;
    private final Clock clock;

    public SerieService(RendezVousRepository rendezVous, SerieSeancesRepository series, PatientResumeLecture patients, Praticiens praticiens,
                        PraticienResolver resolver, CabinetService cabinets, JoursFeriesService joursFeries, AuditService audit, VuesRendezVous vues,
                        ControleAccord controleAccord, PlatformTransactionManager transactions, Clock clock) {
        this.controleAccord = controleAccord;
        this.rendezVous = rendezVous;
        this.series = series;
        this.patients = patients;
        this.praticiens = praticiens;
        this.resolver = resolver;
        this.cabinets = cabinets;
        this.joursFeries = joursFeries;
        this.audit = audit;
        this.vues = vues;
        this.transactions = transactions;
        this.clock = clock;
    }

    /** Résultat de la préparation : tout ce qu'il faut pour simuler ou écrire. */
    private record Plan(UUID praticienId, int dureeMinutes, List<Occurrence> occurrences, List<JourFerieSaute> joursFeriesSautes) {}

    private static UtilisateurCourant acteur() {
        return TenantContext.utilisateurCourant().orElseThrow(() -> new IllegalStateException("cas d'usage agenda sans utilisateur authentifié"));
    }

    // ---- simulation ----

    /** Ne lit que : rien n'est écrit, pas d'audit. */
    @Transactional(readOnly = true)
    public SimulationVue simuler(DemandeSerie demande) {
        UtilisateurCourant u = acteur();
        Plan plan = preparer(u.cabinetId(), u.utilisateurId(), demande, false);
        PraticienResume praticien = praticiens.resumes(u.cabinetId(), List.of(plan.praticienId())).get(plan.praticienId());
        return new SimulationVue(praticien, plan.dureeMinutes(), plan.occurrences(), DetecteurConflits.compter(plan.occurrences()),
                plan.joursFeriesSautes());
    }

    // ---- création ----

    public SerieCreeeVue creer(DemandeSerie demande, SurConflit surConflit) {
        UtilisateurCourant u = acteur();
        return creerEnTransaction(u.cabinetId(), u.utilisateurId(), demande, surConflit, true);
    }

    /**
     * Création sans audit, hors requête (chargeur de démonstration : le journal de démo reste maîtrisé par AuditAmorcageDemo, ADR-013).
     * Réservé au paquet : le tenant est fixé explicitement AVANT l'ouverture de la transaction.
     */
    SerieCreeeVue creerPourDemo(UUID cabinetId, UUID acteurId, DemandeSerie demande) {
        return TenantContext.executerPour(cabinetId, () -> creerEnTransaction(cabinetId, acteurId, demande, SurConflit.REFUSER, false));
    }

    private SerieCreeeVue creerEnTransaction(UUID cabinetId, UUID acteurId, DemandeSerie demande, SurConflit surConflit, boolean auditer) {
        try {
            return new TransactionTemplate(transactions).execute(statut -> ecrire(cabinetId, acteurId, demande, surConflit, auditer));
        } catch (RuntimeException e) {
            if (!Contraintes.perdantDeCourseSurCreneau(e)) throw e; // les autres erreurs (dont les 409 de pré-vérification) suivent leur chemin
            // course : un rendez-vous concurrent a été validé entre la vérification et l'écriture ; tout est annulé, on relit les conflits
            List<Occurrence> conflits = relireConflits(cabinetId, acteurId, demande);
            throw conflit(conflits);
        }
    }

    private SerieCreeeVue ecrire(UUID cabinetId, UUID acteurId, DemandeSerie demande, SurConflit surConflit, boolean auditer) {
        Plan plan = preparer(cabinetId, acteurId, demande, true);
        List<Occurrence> enConflit = plan.occurrences().stream().filter(Occurrence::conflit).toList();
        List<Occurrence> acreer = plan.occurrences().stream().filter(o -> !o.conflit()).toList();
        if (!enConflit.isEmpty() && (surConflit != SurConflit.SAUTER || acreer.isEmpty())) {
            throw conflit(enConflit); // l'exception annule la transaction : rien n'est créé
        }
        // PEC : verrou APRÈS le verrou praticien pris par preparer (ordre global : praticien, PEC, rendez-vous) ; les rendez-vous créés sont PLANIFIE
        if (demande.pecId() != null) controleAccord.verrouillerEtLire(demande.pecId(), demande.patientId());
        Instant maintenant = clock.instant();
        SerieSeances serie = series.saveAndFlush(new SerieSeances(demande.patientId(), plan.praticienId(), demande.nombre(),
                java.util.EnumSet.copyOf(demande.jours()), demande.heureDebut(), plan.dureeMinutes(), demande.dateDebut(), acteurId, maintenant,
                demande.pecId()));
        List<RendezVous> crees = new ArrayList<>();
        for (Occurrence o : acreer) {
            crees.add(rendezVous.saveAndFlush(RendezVous.planifierAvecPec(demande.patientId(), plan.praticienId(), serie.getId(), demande.pecId(), o.debut(),
                    o.fin(), maintenant)));
        }
        if (auditer) {
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("nombre", crees.size());
            details.put("serieId", serie.getId().toString());
            details.put("praticienId", plan.praticienId().toString());
            details.put("dureeMinutes", plan.dureeMinutes());
            if (!enConflit.isEmpty()) details.put("datesSautees", enConflit.size());
            if (!plan.joursFeriesSautes().isEmpty()) details.put("joursFeriesSautes", plan.joursFeriesSautes().size()); // un entier : ni date ni libellé
            audit.enregistrer(AuditAction.CREATE_SERIE, TypeRessource.SERIE, serie.getId(), demande.patientId(), details);
        }
        return new SerieCreeeVue(serie.getId(), plan.dureeMinutes(), vues.de(cabinetId, crees), enConflit, plan.joursFeriesSautes());
    }

    private List<Occurrence> relireConflits(UUID cabinetId, UUID acteurId, DemandeSerie demande) {
        return TenantContext.executerPour(cabinetId, () -> {
            TransactionTemplate lecture = new TransactionTemplate(transactions);
            lecture.setReadOnly(true);
            List<Occurrence> conflits = lecture.execute(statut -> preparer(cabinetId, acteurId, demande, false).occurrences().stream().filter(Occurrence::conflit).toList());
            return conflits == null ? List.<Occurrence>of() : conflits;
        });
    }

    // ---- séries d'un patient (S4-19) ----

    /**
     * Séries du patient avec leurs comptes (une requête groupée). Patient inconnu, archivé ou d'un autre cabinet : liste VIDE. Audit LIST_RDV
     * avec {@code details.serie = true} et {@code patient_id}.
     */
    @Transactional
    public List<SerieResumeVue> lister(UUID patientId) {
        UtilisateurCourant u = acteur();
        List<SerieResumeVue> resultat = List.of();
        boolean patientDuCabinet = patients.resume(patientId).isPresent();
        if (patientDuCabinet) {
            List<SerieSeances> trouvees = series.findByCabinetIdAndPatientIdOrderByDateDebutDescCreatedAtDescIdAsc(u.cabinetId(), patientId);
            if (!trouvees.isEmpty()) {
                List<UUID> ids = trouvees.stream().map(SerieSeances::getId).toList();
                Map<UUID, int[]> comptes = new HashMap<>();
                for (Object[] l : rendezVous.compterParSerie(u.cabinetId(), ids)) {
                    comptes.put((UUID) l[0], new int[] {((Number) l[1]).intValue(), ((Number) l[2]).intValue(), ((Number) l[3]).intValue()});
                }
                Map<UUID, PraticienResume> praticiensParId = praticiens.resumes(u.cabinetId(), trouvees.stream().map(SerieSeances::getPraticienId).toList());
                resultat = trouvees.stream().map(s -> {
                    int[] c = comptes.getOrDefault(s.getId(), new int[3]);
                    return new SerieResumeVue(s.getId(), praticiensParId.getOrDefault(s.getPraticienId(), new PraticienResume(s.getPraticienId(), "", null)),
                            s.getNombre(), s.getDureeMinutes(), s.getDateDebut(), s.getPecId(), c[0], c[1], c[2]);
                }).toList();
            }
        }
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("serie", true);
        audit.enregistrer(AuditAction.LIST_RDV, TypeRessource.RENDEZ_VOUS, null, patientDuCabinet ? patientId : null, details);
        return resultat;
    }

    // ---- préparation commune (simulation et création) ----

    private Plan preparer(UUID cabinetId, UUID acteurId, DemandeSerie demande, boolean pourEcriture) {
        ParametresCabinet parametres = cabinets.parametres(cabinetId);
        int duree = ReglesDuree.resoudre(demande.dureeMinutes(), parametres.dureeSeanceDefautMinutes());
        // S3b : UNE lecture bornée des jours fériés du cabinet (sans verrou) ; un férié n'est ni une occurrence ni un conflit (ADR-027)
        Map<LocalDate, String> feries = demande.sauterJoursFeries()
                ? joursFeries.libellesParJour(cabinetId, demande.dateDebut(), demande.dateDebut().plusDays(GenerateurSerie.HORIZON_JOURS)) : Map.of();
        GenerateurSerie.Generation generation = GenerateurSerie.genererAvecFeries(demande.dateDebut(), demande.jours(), demande.heureDebut(), duree,
                demande.nombre(), ZoneId.of(parametres.fuseau()), feries, demande.sauterJoursFeries());
        List<Occurrence> occurrences = generation.occurrences();
        patients.resume(demande.patientId()).orElseThrow(RessourceIntrouvable::new); // inconnu, archivé ou d'un autre cabinet : 404
        UUID praticienId = resolver.resoudre(cabinetId, demande.praticienId(), acteurId);
        // écriture : verrou du praticien AVANT de lire les conflits (les créations concurrentes se suivent au lieu de se bloquer
        // mutuellement sur la contrainte d'exclusion : deadlock 40P01) ; la simulation ne verrouille rien
        if (pourEcriture) praticiens.verrouiller(cabinetId, praticienId);
        Instant debut = occurrences.get(0).debut();
        Instant fin = occurrences.get(occurrences.size() - 1).fin();
        List<RdvExistant> existants = rendezVous.findOverlapping(cabinetId, praticienId, debut, fin).stream()
                .map(r -> new RdvExistant(r.getPraticienId(), r.getDebut(), r.getFin(), r.getStatut())).toList();
        return new Plan(praticienId, duree, DetecteurConflits.marquer(praticienId, occurrences, existants), generation.joursFeriesSautes());
    }

    private static ConflitAvecDetails conflit(List<Occurrence> conflits) {
        return new ConflitAvecDetails("CRENEAU_OCCUPE", Map.of("conflits", List.copyOf(conflits)));
    }
}
