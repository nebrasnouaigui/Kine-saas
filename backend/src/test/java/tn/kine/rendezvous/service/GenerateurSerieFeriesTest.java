package tn.kine.rendezvous.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;
import tn.kine.rendezvous.service.GenerateurSerie.Generation;

/** S3b : la génération saute les jours fériés du cabinet ET conserve le nombre de séances (ADR-027). Dates et libellés fictifs. */
class GenerateurSerieFeriesTest {

    private static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");
    private static final Set<DayOfWeek> LUN_MER_VEN = Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY);
    private static final TimeZone FUSEAU_JVM = TimeZone.getDefault();

    @AfterEach
    void restaurerFuseauJvm() {
        TimeZone.setDefault(FUSEAU_JVM);
    }

    private static Map<LocalDate, String> feries(String... jours) {
        Map<LocalDate, String> m = new HashMap<>();
        for (String j : jours) m.put(LocalDate.parse(j), "Férié fictif " + j);
        return m;
    }

    private static Generation generer(String debut, Set<DayOfWeek> jours, int heure, int minute, int nombre, Map<LocalDate, String> feries, boolean sauter) {
        return GenerateurSerie.genererAvecFeries(LocalDate.parse(debut), jours, LocalTime.of(heure, minute), 30, nombre, TUNIS, feries, sauter);
    }

    private static List<String> jours(Generation g) {
        return g.occurrences().stream().map(o -> o.debut().atZone(TUNIS).toLocalDate().toString()).toList();
    }

    private static List<String> sautes(Generation g) {
        return g.joursFeriesSautes().stream().map(s -> s.jour().toString()).toList();
    }

    @Test
    void exemple_de_reference_dix_seances_un_mercredi_ferie_la_serie_garde_dix_seances_et_finit_plus_tard() {
        Generation g = generer("2026-12-07", LUN_MER_VEN, 9, 0, 10, feries("2026-12-09"), true);
        assertThat(jours(g)).containsExactly("2026-12-07", "2026-12-11", "2026-12-14", "2026-12-16", "2026-12-18", "2026-12-21", "2026-12-23",
                "2026-12-25", "2026-12-28", "2026-12-30");
        assertThat(sautes(g)).containsExactly("2026-12-09");
        assertThat(g.joursFeriesSautes().get(0).libelle()).isEqualTo("Férié fictif 2026-12-09");
        assertThat(g.occurrences()).allSatisfy(o -> assertThat(o.conflit()).isFalse());
    }

    @Test
    void deux_feries_consecutifs_dans_la_serie() {
        Generation g = generer("2026-12-07", LUN_MER_VEN, 9, 0, 5, feries("2026-12-09", "2026-12-11"), true);
        assertThat(jours(g)).containsExactly("2026-12-07", "2026-12-14", "2026-12-16", "2026-12-18", "2026-12-21");
        assertThat(sautes(g)).containsExactly("2026-12-09", "2026-12-11");
    }

    @Test
    void ferie_le_jour_de_la_date_de_debut() {
        Generation g = generer("2026-12-07", LUN_MER_VEN, 9, 0, 2, feries("2026-12-07"), true);
        assertThat(jours(g)).containsExactly("2026-12-09", "2026-12-11");
        assertThat(sautes(g)).containsExactly("2026-12-07");
    }

    @Test
    void un_ferie_non_demande_avant_le_debut_ou_apres_la_derniere_occurrence_n_est_pas_liste() {
        // mardi 8 (jour non demandé), dimanche 6 (avant le début), lundi 14 (après la 3e occurrence), samedi 2027-01-02 (non demandé)
        Generation g = generer("2026-12-07", LUN_MER_VEN, 9, 0, 3, feries("2026-12-08", "2026-12-06", "2026-12-14", "2027-01-02"), true);
        assertThat(jours(g)).containsExactly("2026-12-07", "2026-12-09", "2026-12-11");
        assertThat(sautes(g)).isEmpty();
    }

    @Test
    void une_seule_seance_sur_un_ferie_est_decalee_a_la_prochaine_date_demandee() {
        Generation g = generer("2026-12-09", LUN_MER_VEN, 9, 0, 1, feries("2026-12-09"), true);
        assertThat(jours(g)).containsExactly("2026-12-11");
        assertThat(sautes(g)).containsExactly("2026-12-09");
    }

    @Test
    void sauter_faux_les_feries_sont_ignores_et_la_seance_est_posee_le_jour_ferie() {
        Generation g = generer("2026-12-09", LUN_MER_VEN, 9, 0, 1, feries("2026-12-09"), false);
        assertThat(jours(g)).containsExactly("2026-12-09");
        assertThat(g.joursFeriesSautes()).isEmpty();
        Generation serie = generer("2026-12-07", LUN_MER_VEN, 9, 0, 10, feries("2026-12-09"), false);
        assertThat(jours(serie)).contains("2026-12-09").hasSize(10);
        assertThat(serie.joursFeriesSautes()).isEmpty();
    }

    @Test
    void trente_seances_un_jour_par_semaine_avec_trois_feries_trente_occurrences_trois_sautes() {
        Generation g = generer("2026-12-07", Set.of(DayOfWeek.MONDAY), 9, 0, 30, feries("2026-12-14", "2027-01-18", "2027-03-01"), true);
        assertThat(g.occurrences()).hasSize(30);
        assertThat(sautes(g)).containsExactly("2026-12-14", "2027-01-18", "2027-03-01");
        assertThat(jours(g)).doesNotContain("2026-12-14", "2027-01-18", "2027-03-01").doesNotHaveDuplicates();
    }

    @Test
    void fuseau_Africa_Tunis_le_ferie_est_une_date_locale() {
        // 00:30 locale le mercredi 9 = 23:30Z le mardi 8 : sautée ; 23:30 locale le mardi 8 (= 22:30Z) : conservée
        for (String fuseauJvm : List.of("UTC", "Pacific/Auckland", "America/Los_Angeles")) {
            TimeZone.setDefault(TimeZone.getTimeZone(fuseauJvm));
            Generation tot = generer("2026-12-09", Set.of(DayOfWeek.WEDNESDAY), 0, 30, 1, feries("2026-12-09"), true);
            assertThat(tot.occurrences().get(0).debut()).as(fuseauJvm).isEqualTo(Instant.parse("2026-12-15T23:30:00Z"));
            assertThat(sautes(tot)).as(fuseauJvm).containsExactly("2026-12-09");
            Generation tard = generer("2026-12-08", Set.of(DayOfWeek.TUESDAY), 23, 30, 1, feries("2026-12-09"), true);
            assertThat(tard.occurrences().get(0).debut()).as(fuseauJvm).isEqualTo(Instant.parse("2026-12-08T22:30:00Z"));
            assertThat(tard.joursFeriesSautes()).as(fuseauJvm).isEmpty();
        }
    }

    @Test
    void horizon_tous_les_mercredis_feries_pendant_400_jours_donnent_TROP_DE_JOURS_FERIES_sans_boucle_infinie() {
        LocalDate debut = LocalDate.parse("2026-12-09");
        Map<LocalDate, String> tous = new HashMap<>();
        for (LocalDate j = debut; !j.isAfter(debut.plusDays(2000)); j = j.plusDays(7)) tous.put(j, "Férié fictif");
        long t0 = System.nanoTime();
        assertThatThrownBy(() -> GenerateurSerie.genererAvecFeries(debut, Set.of(DayOfWeek.WEDNESDAY), LocalTime.of(9, 0), 30, 3, TUNIS, tous, true))
                .isInstanceOfSatisfying(ValidationMetier.class, e -> {
                    assertThat(e.erreurs().get(0).field()).isEqualTo("joursSemaine");
                    assertThat(e.erreurs().get(0).code()).isEqualTo("TROP_DE_JOURS_FERIES");
                });
        assertThat((System.nanoTime() - t0) / 1_000_000).isLessThan(1000);
    }

    @Test
    void horizon_les_400_jours_sont_comptes_depuis_la_date_de_debut_incluse() {
        // un mercredi par semaine, 30 séances ; 28 fériés consécutifs au début : le 58e mercredi est à 57 semaines = 399 jours : accepté
        LocalDate debut = LocalDate.parse("2026-12-09");
        Map<LocalDate, String> feries = new HashMap<>();
        for (int i = 0; i < 28; i++) feries.put(debut.plusWeeks(i), "Férié fictif");
        Generation ok = GenerateurSerie.genererAvecFeries(debut, Set.of(DayOfWeek.WEDNESDAY), LocalTime.of(9, 0), 30, 30, TUNIS, feries, true);
        assertThat(ok.occurrences()).hasSize(30);
        feries.put(debut.plusWeeks(28), "Férié fictif"); // 29 fériés : le 59e mercredi est à 406 jours : refusé
        assertThatThrownBy(() -> GenerateurSerie.genererAvecFeries(debut, Set.of(DayOfWeek.WEDNESDAY), LocalTime.of(9, 0), 30, 30, TUNIS, feries, true))
                .isInstanceOf(ValidationMetier.class);
    }

    @Test
    void les_validations_de_generer_restent_les_memes() {
        assertThatThrownBy(() -> generer("2026-12-07", LUN_MER_VEN, 9, 0, 31, Map.of(), true)).isInstanceOf(ValidationMetier.class);
        assertThatThrownBy(() -> generer("2026-12-07", Set.of(), 9, 0, 3, Map.of(), true)).isInstanceOf(ValidationMetier.class);
    }

    @Test
    void generer_a_six_parametres_delegue_sans_ferie() {
        assertThat(GenerateurSerie.generer(LocalDate.parse("2026-12-07"), LUN_MER_VEN, LocalTime.of(9, 0), 30, 3, TUNIS))
                .isEqualTo(generer("2026-12-07", LUN_MER_VEN, 9, 0, 3, Map.of(), true).occurrences());
    }
}
