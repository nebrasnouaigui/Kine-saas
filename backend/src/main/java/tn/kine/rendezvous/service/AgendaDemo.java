package tn.kine.rendezvous.service;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.patient.service.PatientDemo;
import tn.kine.rendezvous.domain.RendezVous;
import tn.kine.rendezvous.domain.RendezVousRepository;
import tn.kine.rendezvous.domain.StatutRendezVous;

/**
 * Jeu de démonstration FICTIF de l'agenda (profil demo, ADR-013, plan S3 section 4). Réservé au chargeur de démo ({@code tn.kine.demo},
 * règle ArchUnit R7) ; n'existe pas hors du profil demo. Réutilise les patients de {@link PatientDemo} (P01 à P20, B01) : aucune donnée
 * réelle, aucun nom nouveau.
 *
 * <p>Les séries sont générées par {@link SerieService} (mêmes règles que l'API, sans ligne d'audit : le journal de démo reste maîtrisé par
 * AuditAmorcageDemo) ; les statuts sont posés par accès direct. DATES RELATIVES à l'horloge ({@link DemoCalendrier}) : pour chaque série,
 * EXACTEMENT k séances sont passées (EFFECTUE), les autres à venir (PLANIFIE), quel que soit le jour du lancement. Idempotent (rien n'est
 * écrit si le cabinet a déjà des rendez-vous). Le tenant est fixé explicitement par {@link TenantContext#executerPour} AVANT l'ouverture de
 * toute transaction (la session Hibernate le résout à l'ouverture).
 */
@Service
@Profile("demo")
public class AgendaDemo {

    private static final Set<DayOfWeek> LUN_MER_VEN = Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY);
    private static final Set<DayOfWeek> MAR_JEU = Set.of(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY);

    /** @param duree nulle : durée par défaut du cabinet ; @param rangParticulier rang (0 à n-1) d'une séance à durée particulière, ou -1 */
    private record SerieDemo(String code, String patient, Set<DayOfWeek> jours, LocalTime heure, Integer duree, int nombre, int passees,
                             int rangParticulier, int dureeParticuliere) {
        SerieDemo(String code, String patient, Set<DayOfWeek> jours, LocalTime heure, Integer duree, int nombre, int passees) {
            this(code, patient, jours, heure, duree, nombre, passees, -1, 0);
        }
    }

    /** Rendez-vous isolé : à midi (créneau libre de toute série), décalé de {@code jours} jours par rapport à aujourd'hui. */
    private record IsoleDemo(String patient, StatutRendezVous statut, int jours) {}

    /** Cabinet A (un seul KINE, durée par défaut 30 min) : le tableau du plan S3 section 4 fait foi. */
    private static final List<SerieDemo> CABINET_A = List.of(
            new SerieDemo("SA1", "P01", LUN_MER_VEN, LocalTime.of(9, 0), null, 7, 3),      // cas S4 « 3 faites, 4 planifiées »
            new SerieDemo("SA2", "P04", MAR_JEU, LocalTime.of(10, 0), 45, 10, 8),          // durée de série différente
            new SerieDemo("SA3", "P05", MAR_JEU, LocalTime.of(8, 0), 20, 8, 7),            // durée courte
            new SerieDemo("SA4", "P08", LUN_MER_VEN, LocalTime.of(11, 0), 30, 10, 4),      // série de 10 SANS PEC (S3-15)
            new SerieDemo("SA5", "P06", Set.of(DayOfWeek.WEDNESDAY), LocalTime.of(15, 0), 45, 6, 2),
            new SerieDemo("SA6", "P07", Set.of(DayOfWeek.MONDAY), LocalTime.of(14, 0), 60, 6, 2, 3, 90), // séance n°4 portée à 90 min (S3-13)
            new SerieDemo("SA7", "P09", Set.of(DayOfWeek.FRIDAY), LocalTime.of(14, 0), 60, 4, 2),
            new SerieDemo("SA8", "P18", Set.of(DayOfWeek.MONDAY, DayOfWeek.THURSDAY), LocalTime.of(16, 0), 30, 6, 3),
            new SerieDemo("SA9", "P17", Set.of(DayOfWeek.TUESDAY), LocalTime.of(17, 0), 30, 3, 1));

    private static final List<IsoleDemo> ISOLES_A = List.of(
            new IsoleDemo("P15", StatutRendezVous.ABSENT, -3),
            new IsoleDemo("P16", StatutRendezVous.ANNULE, 2),   // créneau libre, reprenable
            new IsoleDemo("P20", StatutRendezVous.PLANIFIE, 4));

    /** Cabinet B : mêmes créneaux que SA1 (aucun conflit entre cabinets). */
    private static final List<SerieDemo> CABINET_B = List.of(
            new SerieDemo("SB1", "B01", Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), LocalTime.of(9, 0), 30, 5, 2));

    private static final Duration DUREE_ISOLE = Duration.ofMinutes(30);

    private final SerieService series;
    private final RendezVousRepository rendezVous;
    private final CabinetService cabinets;
    private final PlatformTransactionManager transactions;
    private final Clock clock;

    public AgendaDemo(SerieService series, RendezVousRepository rendezVous, CabinetService cabinets, PlatformTransactionManager transactions, Clock clock) {
        this.series = series;
        this.rendezVous = rendezVous;
        this.cabinets = cabinets;
        this.transactions = transactions;
        this.clock = clock;
    }

    /**
     * Charge l'agenda du cabinet A puis du cabinet B. À appeler HORS de toute transaction ouverte, APRÈS {@link PatientDemo#charger}.
     *
     * @param kineA identifiant du KINE du cabinet A ; @param kineB celui du cabinet B
     */
    public void charger(UUID cabinetA, UUID kineA, UUID cabinetB, UUID kineB) {
        chargerCabinet(cabinetA, kineA, CABINET_A, ISOLES_A);
        chargerCabinet(cabinetB, kineB, CABINET_B, List.of());
    }

    private void chargerCabinet(UUID cabinetId, UUID praticienId, List<SerieDemo> definitions, List<IsoleDemo> isoles) {
        TenantContext.executerPour(cabinetId, () -> {
            if (Boolean.TRUE.equals(new TransactionTemplate(transactions).execute(statut -> rendezVous.existsByCabinetId(cabinetId)))) {
                return null; // idempotent : l'agenda de démonstration est déjà là
            }
            Instant maintenant = clock.instant();
            ZoneId fuseau = ZoneId.of(cabinets.parametres(cabinetId).fuseau());
            for (SerieDemo d : definitions) {
                LocalDate debut = DemoCalendrier.dateDebut(maintenant, fuseau, d.jours(), d.heure(), d.passees());
                SerieCreeeVue creee = series.creerPourDemo(cabinetId, praticienId, new DemandeSerie(PatientDemo.idDe(d.patient()), praticienId,
                        d.nombre(), List.copyOf(d.jours()), d.heure(), d.duree(), debut));
                poserStatuts(cabinetId, creee, d, maintenant);
            }
            poserIsoles(cabinetId, praticienId, isoles, maintenant, fuseau);
            return null;
        });
    }

    /** Les {@code passees} premières séances sont EFFECTUE ; la séance de rang particulier garde sa durée propre (durée par séance). */
    private void poserStatuts(UUID cabinetId, SerieCreeeVue creee, SerieDemo d, Instant maintenant) {
        new TransactionTemplate(transactions).executeWithoutResult(statut -> {
            List<RendezVousVue> vues = creee.rendezVous();
            for (int i = 0; i < vues.size(); i++) {
                boolean passee = i < d.passees();
                boolean particulier = i == d.rangParticulier();
                if (!passee && !particulier) continue;
                RendezVous r = rendezVous.findByIdAndCabinetId(vues.get(i).id(), cabinetId).orElseThrow();
                if (particulier) r.replanifier(r.getDebut(), r.getDebut().plus(Duration.ofMinutes(d.dureeParticuliere())), r.getPraticienId(), maintenant);
                if (passee) r.changerStatut(StatutRendezVous.EFFECTUE, maintenant);
                rendezVous.saveAndFlush(r);
            }
        });
    }

    private void poserIsoles(UUID cabinetId, UUID praticienId, List<IsoleDemo> isoles, Instant maintenant, ZoneId fuseau) {
        if (isoles.isEmpty()) return;
        LocalDate aujourdhui = maintenant.atZone(fuseau).toLocalDate();
        new TransactionTemplate(transactions).executeWithoutResult(statut -> {
            for (IsoleDemo i : isoles) {
                Instant debut = aujourdhui.plusDays(i.jours()).atTime(12, 0).atZone(fuseau).toInstant();
                RendezVous r = RendezVous.planifier(PatientDemo.idDe(i.patient()), praticienId, null, debut, debut.plus(DUREE_ISOLE), maintenant);
                if (i.statut() != StatutRendezVous.PLANIFIE) r.changerStatut(i.statut(), maintenant);
                rendezVous.saveAndFlush(r);
            }
        });
    }
}
