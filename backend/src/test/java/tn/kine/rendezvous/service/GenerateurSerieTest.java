package tn.kine.rendezvous.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Set;
import java.util.TimeZone;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;

class GenerateurSerieTest {

    private static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");
    private static final Set<DayOfWeek> LUN_MER_VEN = Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY);
    private static final TimeZone FUSEAU_JVM = TimeZone.getDefault();

    @AfterEach
    void restaurerFuseauJvm() {
        TimeZone.setDefault(FUSEAU_JVM);
    }

    private static List<Occurrence> generer(LocalDate debut, Set<DayOfWeek> jours, int heure, int duree, int nombre) {
        return GenerateurSerie.generer(debut, jours, LocalTime.of(heure, 0), duree, nombre, TUNIS);
    }

    private static List<String> jours(List<Occurrence> occurrences) {
        return occurrences.stream().map(o -> o.debut().atZone(TUNIS).toLocalDate().toString()).toList();
    }

    @Test
    void S3_1_dix_seances_lundi_mercredi_vendredi_a_09h_de_30_minutes() {
        List<Occurrence> r = generer(LocalDate.of(2026, 12, 7), LUN_MER_VEN, 9, 30, 10);
        assertThat(jours(r)).containsExactly("2026-12-07", "2026-12-09", "2026-12-11", "2026-12-14", "2026-12-16", "2026-12-18",
                "2026-12-21", "2026-12-23", "2026-12-25", "2026-12-28");
        r.forEach(o -> {
            assertThat(o.fin()).isEqualTo(o.debut().plus(Duration.ofMinutes(30)));
            assertThat(o.conflit()).isFalse();
        });
    }

    @Test
    void la_fin_suit_la_duree_de_la_serie() {
        List<Occurrence> r = generer(LocalDate.of(2026, 12, 7), LUN_MER_VEN, 9, 45, 10);
        r.forEach(o -> assertThat(Duration.between(o.debut(), o.fin())).isEqualTo(Duration.ofMinutes(45)));
    }

    @Test
    void debut_un_mardi_premiere_occurrence_le_mercredi() {
        List<Occurrence> r = generer(LocalDate.of(2026, 12, 8), LUN_MER_VEN, 9, 30, 3);
        assertThat(jours(r)).containsExactly("2026-12-09", "2026-12-11", "2026-12-14");
    }

    @Test
    void la_date_de_debut_est_incluse_quand_elle_tombe_un_jour_demande() {
        assertThat(jours(generer(LocalDate.of(2026, 12, 9), Set.of(DayOfWeek.WEDNESDAY), 9, 30, 2))).containsExactly("2026-12-09", "2026-12-16");
    }

    @Test
    void un_seul_jour_par_semaine() {
        assertThat(jours(generer(LocalDate.of(2026, 12, 7), Set.of(DayOfWeek.MONDAY), 9, 30, 3)))
                .containsExactly("2026-12-07", "2026-12-14", "2026-12-21");
    }

    @Test
    void une_seule_seance() {
        assertThat(generer(LocalDate.of(2026, 12, 7), LUN_MER_VEN, 9, 30, 1)).hasSize(1);
    }

    @Test
    void trente_acceptees_trente_et_un_rejete_zero_rejete() {
        assertThat(generer(LocalDate.of(2026, 12, 7), LUN_MER_VEN, 9, 30, 30)).hasSize(30);
        assertThatThrownBy(() -> generer(LocalDate.of(2026, 12, 7), LUN_MER_VEN, 9, 30, 31))
                .isInstanceOfSatisfying(ValidationMetier.class, e -> {
                    assertThat(e.erreurs().get(0).field()).isEqualTo("nombre");
                    assertThat(e.erreurs().get(0).code()).isEqualTo("OUT_OF_RANGE");
                });
        assertThatThrownBy(() -> generer(LocalDate.of(2026, 12, 7), LUN_MER_VEN, 9, 30, 0)).isInstanceOf(ValidationMetier.class);
    }

    @Test
    void aucun_jour_rejete() {
        assertThatThrownBy(() -> generer(LocalDate.of(2026, 12, 7), Set.of(), 9, 30, 3))
                .isInstanceOfSatisfying(ValidationMetier.class, e -> assertThat(e.erreurs().get(0).field()).isEqualTo("joursSemaine"));
    }

    @Test
    void jours_dupliques_dedoublonnes() {
        List<Occurrence> r = GenerateurSerie.generer(LocalDate.of(2026, 12, 7),
                List.of(DayOfWeek.MONDAY, DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), LocalTime.of(9, 0), 30, 4, TUNIS);
        assertThat(jours(r)).containsExactly("2026-12-07", "2026-12-09", "2026-12-14", "2026-12-16");
    }

    @Test
    void duree_de_480_minutes_acceptee() {
        List<Occurrence> r = generer(LocalDate.of(2026, 12, 7), Set.of(DayOfWeek.MONDAY), 9, 480, 1);
        assertThat(Duration.between(r.get(0).debut(), r.get(0).fin())).isEqualTo(Duration.ofHours(8));
    }

    @Test
    void duree_hors_bornes_rejetee() {
        assertThatThrownBy(() -> generer(LocalDate.of(2026, 12, 7), LUN_MER_VEN, 9, 4, 3)).isInstanceOf(ValidationMetier.class);
        assertThatThrownBy(() -> generer(LocalDate.of(2026, 12, 7), LUN_MER_VEN, 9, 481, 3)).isInstanceOf(ValidationMetier.class);
    }

    @Test
    void fuseau_Africa_Tunis_09h_locale_vaut_08h_UTC_quel_que_soit_le_fuseau_de_la_JVM() {
        for (String fuseauJvm : List.of("UTC", "Pacific/Auckland", "America/Los_Angeles")) {
            TimeZone.setDefault(TimeZone.getTimeZone(fuseauJvm));
            Occurrence premiere = generer(LocalDate.of(2026, 12, 7), LUN_MER_VEN, 9, 30, 1).get(0);
            assertThat(premiere.debut()).as(fuseauJvm).isEqualTo(Instant.parse("2026-12-07T08:00:00Z"));
            assertThat(ZonedDateTime.ofInstant(premiere.debut(), TUNIS).toLocalTime()).isEqualTo(LocalTime.of(9, 0));
        }
    }
}
