package tn.kine.commun.duree;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;

/** Bornes de durée d'une séance (ADR-022) : une seule règle pour le cabinet, la série et la séance. */
class ReglesDureeTest {

    @ParameterizedTest
    @ValueSource(ints = {5, 6, 30, 479, 480})
    void durees_dans_les_bornes_acceptees(int minutes) {
        assertThat(ReglesDuree.resoudre(minutes, 30)).isEqualTo(minutes);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -5, -1, 4, 481, 10000})
    void durees_hors_bornes_refusees_avec_le_code_OUT_OF_RANGE_sur_le_champ(int minutes) {
        assertThatThrownBy(() -> ReglesDuree.resoudre(minutes, 30))
                .isInstanceOfSatisfying(ValidationMetier.class, e -> {
                    assertThat(e.erreurs()).hasSize(1);
                    assertThat(e.erreurs().get(0).field()).isEqualTo("dureeMinutes");
                    assertThat(e.erreurs().get(0).code()).isEqualTo("OUT_OF_RANGE");
                });
    }

    @Test
    void duree_absente_prend_la_duree_par_defaut_du_cabinet() {
        assertThat(ReglesDuree.resoudre(null, 30)).isEqualTo(30);
        assertThat(ReglesDuree.resoudre(null, 45)).isEqualTo(45);
    }

    @Test
    void la_duree_demandee_prime_sur_le_defaut() {
        assertThat(ReglesDuree.resoudre(20, 45)).isEqualTo(20);
    }

    @Test
    void le_champ_de_l_erreur_est_choisi_par_l_appelant() {
        assertThatThrownBy(() -> ReglesDuree.verifier(4, "dureeSeanceDefautMinutes"))
                .isInstanceOfSatisfying(ValidationMetier.class, e -> assertThat(e.erreurs().get(0).field()).isEqualTo("dureeSeanceDefautMinutes"));
    }
}
