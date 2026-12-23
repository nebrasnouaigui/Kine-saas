package tn.kine.cabinet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import tn.kine.cabinet.service.ReglesJourFerie;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;

/** S3b (plan test 3) : normalisation et bornes, sans Spring. Libellés fictifs. */
class JoursFeriesNormalisationTest {

    private static void refuse(String libelle, String code) {
        assertThatThrownBy(() -> ReglesJourFerie.normaliserLibelle(libelle)).isInstanceOfSatisfying(ValidationMetier.class, e -> {
            assertThat(e.erreurs().get(0).field()).isEqualTo("libelle");
            assertThat(e.erreurs().get(0).code()).isEqualTo(code);
        });
    }

    @Test
    void le_libelle_est_rogne() {
        assertThat(ReglesJourFerie.normaliserLibelle("  Férié fictif \t")).isEqualTo("Férié fictif");
    }

    @Test
    void arabe_de_80_caracteres_accepte_81_refuse() {
        assertThat(ReglesJourFerie.normaliserLibelle("ع".repeat(80))).hasSize(80);
        refuse("ع".repeat(81), "INVALID_LENGTH");
    }

    @Test
    void la_longueur_s_apprecie_apres_rognage() {
        assertThat(ReglesJourFerie.normaliserLibelle(" " + "x".repeat(80) + " ")).hasSize(80);
        refuse(" " + "x".repeat(81) + " ", "INVALID_LENGTH");
    }

    @Test
    void les_caracteres_hors_plan_de_base_comptent_pour_un_caractere() {
        String emoji = "🎉"; // 1 caractère (2 unités UTF-16) : la limite est en caractères comme VARCHAR(80)
        assertThat(ReglesJourFerie.normaliserLibelle(emoji.repeat(80))).isEqualTo(emoji.repeat(80));
        refuse(emoji.repeat(81), "INVALID_LENGTH");
    }

    @Test
    void vide_espaces_ou_nul_refuses_comme_obligatoires() {
        refuse("", "REQUIRED");
        refuse("   \t ", "REQUIRED");
        refuse(null, "REQUIRED");
    }

    @Test
    void le_jour_doit_etre_entre_2000_et_2100() {
        ReglesJourFerie.verifierJour(LocalDate.of(2000, 1, 1));
        ReglesJourFerie.verifierJour(LocalDate.of(2100, 12, 31));
        for (LocalDate hors : new LocalDate[] {LocalDate.of(1999, 12, 31), LocalDate.of(2101, 1, 1)}) {
            assertThatThrownBy(() -> ReglesJourFerie.verifierJour(hors)).isInstanceOfSatisfying(ValidationMetier.class, e -> {
                assertThat(e.erreurs().get(0).field()).isEqualTo("jour");
                assertThat(e.erreurs().get(0).code()).isEqualTo("OUT_OF_RANGE");
            });
        }
    }

    @Test
    void la_periode_de_lecture_est_au_plus_de_366_jours_et_ordonnee() {
        ReglesJourFerie.verifierPeriode(LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 2));
        ReglesJourFerie.verifierPeriode(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 1));
        assertThatThrownBy(() -> ReglesJourFerie.verifierPeriode(LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 3))).isInstanceOf(ValidationMetier.class);
        assertThatThrownBy(() -> ReglesJourFerie.verifierPeriode(LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 1))).isInstanceOfSatisfying(
                ValidationMetier.class, e -> {
                    assertThat(e.erreurs().get(0).field()).isEqualTo("to");
                    assertThat(e.erreurs().get(0).code()).isEqualTo("OUT_OF_RANGE");
                });
    }
}
