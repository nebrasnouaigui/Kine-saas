package tn.kine.rendezvous.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tn.kine.rendezvous.service.GenerateurSerie.Generation;

/**
 * Non-régression PAR ORACLE (plan S3b, test 2) : l'algorithme de {@code generer} de S3 est copié ci-dessous, FIGÉ. Sans férié (carte vide) ou avec
 * {@code sauter = false}, la nouvelle génération doit produire exactement la liste de l'oracle. Ne jamais « corriger » l'oracle pour faire passer le test.
 */
class GenerateurSerieSansFerieTest {

    /** Copie figée de la boucle de S3 (v3), sans validation. */
    private static List<Occurrence> oracle(LocalDate dateDebut, Collection<DayOfWeek> jours, LocalTime heure, int dureeMinutes, int nombre, ZoneId fuseau) {
        Set<DayOfWeek> distincts = EnumSet.copyOf(jours);
        Duration duree = Duration.ofMinutes(dureeMinutes);
        List<Occurrence> resultat = new ArrayList<>(nombre);
        for (LocalDate jour = dateDebut; resultat.size() < nombre; jour = jour.plusDays(1)) {
            if (!distincts.contains(jour.getDayOfWeek())) continue;
            Instant debut = jour.atTime(heure).atZone(fuseau).toInstant();
            resultat.add(Occurrence.libre(debut, debut.plus(duree)));
        }
        return resultat;
    }

    private static List<Set<DayOfWeek>> ensembles() {
        List<Set<DayOfWeek>> r = new ArrayList<>();
        for (DayOfWeek d : DayOfWeek.values()) r.add(EnumSet.of(d));
        r.add(EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY));
        r.add(EnumSet.of(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY));
        r.add(EnumSet.allOf(DayOfWeek.class));
        return r;
    }

    @Test
    void sans_ferie_ou_sans_saut_la_generation_est_celle_de_S3_sur_toutes_les_combinaisons() {
        List<LocalDate> debuts = List.of(LocalDate.of(2026, 12, 28), LocalDate.of(2026, 3, 27), LocalDate.of(2026, 10, 24));
        // Paris : changements d'heure les 29 mars et 25 octobre 2026
        List<ZoneId> fuseaux = List.of(ZoneId.of("Africa/Tunis"), ZoneId.of("Europe/Paris"));
        Map<LocalDate, String> quelconques = new HashMap<>();
        for (LocalDate j = LocalDate.of(2026, 1, 1); j.isBefore(LocalDate.of(2028, 1, 1)); j = j.plusDays(3)) quelconques.put(j, "Férié fictif");
        int cas = 0;
        for (ZoneId fuseau : fuseaux) {
            for (LocalDate debut : debuts) {
                for (Set<DayOfWeek> jours : ensembles()) {
                    for (int duree : new int[] {5, 30, 45, 480}) {
                        for (int nombre = 1; nombre <= 30; nombre++) {
                            LocalTime heure = LocalTime.of(nombre % 24, (nombre % 4) * 15);
                            List<Occurrence> attendu = oracle(debut, jours, heure, duree, nombre, fuseau);
                            Generation vide = GenerateurSerie.genererAvecFeries(debut, jours, heure, duree, nombre, fuseau, Map.of(), true);
                            Generation sansSaut = GenerateurSerie.genererAvecFeries(debut, jours, heure, duree, nombre, fuseau, quelconques, false);
                            assertThat(vide.occurrences()).as("vide %s %s %s %d %d", fuseau, debut, jours, duree, nombre).isEqualTo(attendu);
                            assertThat(sansSaut.occurrences()).as("sans saut %s %s %s %d %d", fuseau, debut, jours, duree, nombre).isEqualTo(attendu);
                            assertThat(vide.joursFeriesSautes()).isEmpty();
                            assertThat(sansSaut.joursFeriesSautes()).isEmpty();
                            cas++;
                        }
                    }
                }
            }
        }
        assertThat(cas).isEqualTo(2 * 3 * 10 * 4 * 30);
    }

    @Test
    void la_methode_historique_a_six_parametres_donne_celle_de_l_oracle() {
        ZoneId tunis = ZoneId.of("Africa/Tunis");
        for (int nombre = 1; nombre <= 30; nombre++) {
            assertThat(GenerateurSerie.generer(LocalDate.of(2026, 12, 7), Set.of(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), LocalTime.of(9, 0), 30, nombre, tunis))
                    .isEqualTo(oracle(LocalDate.of(2026, 12, 7), Set.of(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), LocalTime.of(9, 0), 30, nombre, tunis));
        }
    }
}
