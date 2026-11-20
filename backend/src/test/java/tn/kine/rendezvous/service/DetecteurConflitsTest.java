package tn.kine.rendezvous.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tn.kine.rendezvous.domain.StatutRendezVous;
import tn.kine.rendezvous.service.DetecteurConflits.RdvExistant;

/** Même sémantique que la contrainte de la base (ADR-022) : intervalles semi-ouverts [debut, fin), par praticien, statuts actifs seulement. */
class DetecteurConflitsTest {

    private static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");
    private static final UUID P1 = UUID.randomUUID();
    private static final UUID P2 = UUID.randomUUID();
    private static final Set<DayOfWeek> LUN_MER_VEN = Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY);

    /** Heure locale de Tunis le 2026-12-09 (un mercredi). */
    private static Instant mercredi(int h, int m) {
        return LocalDate.of(2026, 12, 9).atTime(h, m).atZone(TUNIS).toInstant();
    }

    private static RdvExistant existant(UUID praticien, Instant debut, Instant fin, StatutRendezVous statut) {
        return new RdvExistant(praticien, debut, fin, statut);
    }

    private static List<Occurrence> serie(int duree) {
        return GenerateurSerie.generer(LocalDate.of(2026, 12, 7), LUN_MER_VEN, LocalTime.of(9, 0), duree, 3, TUNIS);
    }

    @Test
    void serie_de_30_minutes_adjacente_a_un_rendez_vous_de_09h30_n_a_aucun_conflit() {
        var existants = List.of(existant(P1, mercredi(9, 30), mercredi(10, 0), StatutRendezVous.PLANIFIE));
        List<Occurrence> r = DetecteurConflits.marquer(P1, serie(30), existants);
        assertThat(r).extracting(Occurrence::conflit).containsOnly(false);
    }

    @Test
    void la_meme_serie_a_45_minutes_a_un_conflit_le_mercredi_seulement() {
        var existants = List.of(existant(P1, mercredi(9, 30), mercredi(10, 0), StatutRendezVous.PLANIFIE));
        List<Occurrence> r = DetecteurConflits.marquer(P1, serie(45), existants);
        assertThat(r).extracting(Occurrence::conflit).containsExactly(false, true, false);
        assertThat(r.get(1).debut()).isEqualTo(mercredi(9, 0)); // les bornes de l'occurrence sont conservées
    }

    @Test
    void S3_14_existant_09h_09h45_candidat_09h30_conflit_candidat_09h45_libre() {
        var existants = List.of(existant(P1, mercredi(9, 0), mercredi(9, 45), StatutRendezVous.PLANIFIE));
        assertThat(DetecteurConflits.marquer(P1, List.of(new Occurrence(mercredi(9, 30), mercredi(10, 0), false)), existants).get(0).conflit()).isTrue();
        assertThat(DetecteurConflits.marquer(P1, List.of(new Occurrence(mercredi(9, 45), mercredi(10, 15), false)), existants).get(0).conflit()).isFalse();
        assertThat(DetecteurConflits.marquer(P1, List.of(new Occurrence(mercredi(8, 30), mercredi(9, 0), false)), existants).get(0).conflit()).isFalse();
        assertThat(DetecteurConflits.marquer(P1, List.of(new Occurrence(mercredi(8, 0), mercredi(12, 0), false)), existants).get(0).conflit()).isTrue();
    }

    @Test
    void effectue_occupe_absent_et_annule_liberent() {
        var cand = List.of(new Occurrence(mercredi(9, 0), mercredi(9, 30), false));
        assertThat(DetecteurConflits.marquer(P1, cand, List.of(existant(P1, mercredi(9, 0), mercredi(9, 30), StatutRendezVous.EFFECTUE))).get(0).conflit()).isTrue();
        assertThat(DetecteurConflits.marquer(P1, cand, List.of(existant(P1, mercredi(9, 0), mercredi(9, 30), StatutRendezVous.ABSENT))).get(0).conflit()).isFalse();
        assertThat(DetecteurConflits.marquer(P1, cand, List.of(existant(P1, mercredi(9, 0), mercredi(9, 30), StatutRendezVous.ANNULE))).get(0).conflit()).isFalse();
    }

    @Test
    void un_autre_praticien_est_ignore() {
        var cand = List.of(new Occurrence(mercredi(9, 0), mercredi(9, 30), false));
        assertThat(DetecteurConflits.marquer(P1, cand, List.of(existant(P2, mercredi(9, 0), mercredi(9, 30), StatutRendezVous.PLANIFIE))).get(0).conflit()).isFalse();
    }

    @Test
    void le_nombre_de_conflits_est_compte() {
        var existants = List.of(existant(P1, mercredi(9, 30), mercredi(10, 0), StatutRendezVous.PLANIFIE));
        assertThat(DetecteurConflits.compter(DetecteurConflits.marquer(P1, serie(45), existants))).isEqualTo(1);
    }
}
