package tn.kine.priseencharge.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Plan S4, test 3 : code bureau/année/n° d'ordre sur 4 chiffres (codes fictifs). */
class CodePecTest {

    @Test
    void formate_le_code_avec_un_numero_sur_quatre_chiffres() {
        assertThat(CodePec.formater("99", 2026, 1)).isEqualTo("99/2026/0001");
        assertThat(CodePec.formater("13", 2026, 123)).isEqualTo("13/2026/0123");
    }

    @Test
    void un_numero_plus_long_n_est_pas_tronque() {
        assertThat(CodePec.formater("13", 2026, 12345)).isEqualTo("13/2026/12345");
    }
}
