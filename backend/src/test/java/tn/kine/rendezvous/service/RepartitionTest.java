package tn.kine.rendezvous.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Plan S4, test 3c (S4-19) : répartition normales / hors accord d'un lot de séances EFFECTUE. Fonction pure, sans date de PEC. */
class RepartitionTest {

    @Test
    void accord_en_attente_tout_est_normal_et_sans_accord() {
        Repartition.Resultat r = Repartition.repartir(new PlacesPec(true, 0), 3);
        assertThat(r.normales()).isEqualTo(3);
        assertThat(r.horsAccord()).isZero();
        assertThat(r.sansAccord()).isTrue();
    }

    @Test
    void cinq_places_trois_seances() {
        Repartition.Resultat r = Repartition.repartir(new PlacesPec(false, 5), 3);
        assertThat(r.normales()).isEqualTo(3);
        assertThat(r.horsAccord()).isZero();
        assertThat(r.sansAccord()).isFalse();
    }

    @Test
    void deux_places_trois_seances_une_hors_accord() {
        Repartition.Resultat r = Repartition.repartir(new PlacesPec(false, 2), 3);
        assertThat(r.normales()).isEqualTo(2);
        assertThat(r.horsAccord()).isEqualTo(1);
    }

    @Test
    void zero_place_accord_epuise_ou_refusee_tout_est_hors_accord() {
        Repartition.Resultat r = Repartition.repartir(new PlacesPec(false, 0), 2);
        assertThat(r.normales()).isZero();
        assertThat(r.horsAccord()).isEqualTo(2);
    }

    @Test
    void aucune_seance() {
        Repartition.Resultat r = Repartition.repartir(new PlacesPec(false, 4), 0);
        assertThat(r.normales()).isZero();
        assertThat(r.horsAccord()).isZero();
    }

    @Test
    void le_surplus_designe_les_dernieres_seances_du_lot_ordonnees_par_debut_puis_identifiant() {
        UUID a = UUID.fromString("00000000-0000-0000-0000-00000000000a");
        UUID b = UUID.fromString("00000000-0000-0000-0000-00000000000b");
        UUID c = UUID.fromString("00000000-0000-0000-0000-00000000000c");
        Instant t1 = Instant.parse("2026-01-05T08:00:00Z");
        Instant t2 = Instant.parse("2026-01-06T08:00:00Z");
        // désordre volontaire ; b et c ont le même début : l'identifiant départage
        List<Repartition.Seance> lot = List.of(new Repartition.Seance(c, t2), new Repartition.Seance(a, t1), new Repartition.Seance(b, t2));
        assertThat(Repartition.designerHorsAccord(lot, 2)).containsExactly(c);
        assertThat(Repartition.designerHorsAccord(lot, 0)).containsExactly(a, b, c);
        assertThat(Repartition.designerHorsAccord(lot, 3)).isEmpty();
    }

    @Test
    void aucun_parametre_de_date_de_pec_dans_la_signature() {
        // garde-fou S4-19 : hors_accord ne dépend QUE des places normales, jamais d'une comparaison de dates
        List<Method> repartir = Arrays.stream(Repartition.class.getDeclaredMethods()).filter(m -> m.getName().equals("repartir")).toList();
        assertThat(repartir).isNotEmpty();
        for (Method m : repartir) {
            assertThat(Arrays.stream(m.getParameterTypes()).map(Class::getSimpleName)).doesNotContain("Instant", "LocalDate", "LocalDateTime", "OffsetDateTime");
        }
    }
}
