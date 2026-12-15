package tn.kine.priseencharge.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import tn.kine.priseencharge.domain.AvertissementPec;

/** Plan S4, test 3b : un bureau absent du référentiel AVERTIT, il ne bloque jamais. */
class AvertissementsPecTest {

    private static final Map<String, String> NOMS = Map.of("13", "Ben Arous", "15", "Elmourouj");

    @Test
    void code_connu_aucun_avertissement() {
        assertThat(AvertissementsPec.pour("13", NOMS)).isEmpty();
    }

    @Test
    void code_inconnu_avertit() {
        assertThat(AvertissementsPec.pour("99", NOMS)).containsExactly(AvertissementPec.BUREAU_CNAM_INCONNU);
    }

    @Test
    void code_vide_ou_espaces_donne_le_meme_avertissement() {
        assertThat(AvertissementsPec.pour("", NOMS)).containsExactly(AvertissementPec.BUREAU_CNAM_INCONNU);
        assertThat(AvertissementsPec.pour("   ", NOMS)).containsExactly(AvertissementPec.BUREAU_CNAM_INCONNU);
        assertThat(AvertissementsPec.pour(null, NOMS)).containsExactly(AvertissementPec.BUREAU_CNAM_INCONNU);
    }

    @Test
    void le_code_est_compare_sans_espaces_autour() {
        assertThat(AvertissementsPec.pour(" 13 ", NOMS)).isEmpty();
    }
}
