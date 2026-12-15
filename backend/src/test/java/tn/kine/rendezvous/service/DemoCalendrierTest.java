package tn.kine.rendezvous.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Dates relatives de la démo (plan S3 section 4) : EXACTEMENT k séances dans le passé, quel que soit le jour du lancement. */
class DemoCalendrierTest {

    private static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");
    private static final Set<DayOfWeek> LUN_MER_VEN = Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY);

    private static long passees(Instant maintenant, Set<DayOfWeek> jours, LocalTime heure, int duree, int nombre, int k) {
        LocalDate debut = DemoCalendrier.dateDebut(maintenant, TUNIS, jours, heure, k);
        List<Occurrence> occurrences = GenerateurSerie.generer(debut, jours, heure, duree, nombre, TUNIS);
        return occurrences.stream().filter(o -> o.debut().isBefore(maintenant)).count();
    }

    @Test
    void un_mercredi_apres_la_seance_du_jour_la_premiere_seance_est_le_vendredi_precedent_pour_trois_passees() {
        Instant mercredi12h = LocalDate.of(2026, 12, 9).atTime(12, 0).atZone(TUNIS).toInstant();
        assertThat(DemoCalendrier.dateDebut(mercredi12h, TUNIS, LUN_MER_VEN, LocalTime.of(9, 0), 3)).isEqualTo(LocalDate.of(2026, 12, 4));
        assertThat(passees(mercredi12h, LUN_MER_VEN, LocalTime.of(9, 0), 30, 7, 3)).isEqualTo(3);
    }

    @Test
    void un_mercredi_avant_la_seance_du_jour_celle_ci_est_a_venir() {
        Instant mercredi8h = LocalDate.of(2026, 12, 9).atTime(8, 0).atZone(TUNIS).toInstant();
        assertThat(DemoCalendrier.dateDebut(mercredi8h, TUNIS, LUN_MER_VEN, LocalTime.of(9, 0), 3)).isEqualTo(LocalDate.of(2026, 12, 2));
        assertThat(passees(mercredi8h, LUN_MER_VEN, LocalTime.of(9, 0), 30, 7, 3)).isEqualTo(3);
    }

    @Test
    void zero_passee_la_serie_commence_a_la_prochaine_occurrence() {
        Instant mercredi12h = LocalDate.of(2026, 12, 9).atTime(12, 0).atZone(TUNIS).toInstant();
        assertThat(DemoCalendrier.dateDebut(mercredi12h, TUNIS, LUN_MER_VEN, LocalTime.of(9, 0), 0)).isEqualTo(LocalDate.of(2026, 12, 11));
        assertThat(passees(mercredi12h, LUN_MER_VEN, LocalTime.of(9, 0), 30, 5, 0)).isZero();
    }

    @Test
    void un_dimanche() {
        Instant dimanche = LocalDate.of(2026, 12, 6).atTime(10, 0).atZone(TUNIS).toInstant();
        assertThat(DemoCalendrier.dateDebut(dimanche, TUNIS, Set.of(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY), LocalTime.of(10, 0), 8))
                .isEqualTo(LocalDate.of(2026, 11, 10));
        assertThat(passees(dimanche, Set.of(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY), LocalTime.of(10, 0), 45, 10, 8)).isEqualTo(8);
    }

    @Test
    void le_31_decembre_passage_d_annee() {
        Instant reveillon = LocalDate.of(2026, 12, 31).atTime(18, 0).atZone(TUNIS).toInstant(); // un jeudi
        assertThat(passees(reveillon, Set.of(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY), LocalTime.of(8, 0), 20, 8, 7)).isEqualTo(7);
        assertThat(passees(reveillon, Set.of(DayOfWeek.MONDAY), LocalTime.of(14, 0), 60, 6, 2)).isEqualTo(2);
    }

    @Test
    void invariant_pour_chaque_jour_de_l_annee_et_plusieurs_heures_et_motifs() {
        List<Set<DayOfWeek>> motifs = List.of(LUN_MER_VEN, Set.of(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY), Set.of(DayOfWeek.WEDNESDAY),
                Set.of(DayOfWeek.MONDAY, DayOfWeek.THURSDAY), Set.of(DayOfWeek.FRIDAY));
        for (LocalDate jour = LocalDate.of(2026, 1, 1); jour.isBefore(LocalDate.of(2027, 1, 2)); jour = jour.plusDays(1)) {
            for (int heureMaintenant : new int[] {0, 8, 9, 12, 23}) {
                Instant maintenant = jour.atTime(heureMaintenant, 0).atZone(TUNIS).toInstant();
                for (Set<DayOfWeek> motif : motifs) {
                    for (int k : new int[] {0, 1, 3, 8}) {
                        int nombre = Math.max(k + 1, 8);
                        assertThat(passees(maintenant, motif, LocalTime.of(9, 0), 30, nombre, k)).as(jour + " " + heureMaintenant + "h " + motif + " k=" + k).isEqualTo(k);
                    }
                }
            }
        }
    }

    @Test
    void une_seance_exactement_a_l_instant_present_est_a_venir() {
        Instant neufHeures = LocalDate.of(2026, 12, 9).atTime(9, 0).atZone(TUNIS).toInstant();
        assertThat(DemoCalendrier.dateDebut(neufHeures, TUNIS, LUN_MER_VEN, LocalTime.of(9, 0), 0)).isEqualTo(LocalDate.of(2026, 12, 9));
        assertThat(DemoCalendrier.dateDebut(neufHeures, TUNIS, LUN_MER_VEN, LocalTime.of(9, 0), 1)).isEqualTo(LocalDate.of(2026, 12, 7));
    }

    @Test
    void aucun_jour_est_refuse() {
        assertThatThrownBy(() -> DemoCalendrier.dateDebut(Instant.parse("2026-12-09T10:00:00Z"), TUNIS, Set.of(), LocalTime.of(9, 0), 1))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
