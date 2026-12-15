package tn.kine.commun.montant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** ADR-009 : un montant est un entier en millimes ; aucune décimale, aucun débordement silencieux. */
class MillimesTest {

    @Test
    void les_operations_sont_exactes_en_entiers() {
        assertThat(Millimes.de(26_500).moins(Millimes.de(11_500))).isEqualTo(Millimes.de(15_000));
        assertThat(Millimes.de(15_000).plus(Millimes.de(5_000)).valeur()).isEqualTo(20_000L);
        assertThat(Millimes.de(11_500).oppose()).isEqualTo(Millimes.de(-11_500));
        assertThat(Millimes.ZERO.valeur()).isZero();
    }

    @Test
    void le_plus_grand_de_deux_montants_et_le_signe() {
        assertThat(Millimes.de(-5).max(Millimes.ZERO)).isEqualTo(Millimes.ZERO);
        assertThat(Millimes.de(1).estPositif()).isTrue();
        assertThat(Millimes.ZERO.estPositif()).isFalse();
        assertThat(Millimes.de(3).compareTo(Millimes.de(4))).isNegative();
    }

    @Test
    void le_plafond_d_un_tarif_est_100_000_dt_soit_100_millions_de_millimes() {
        assertThat(Millimes.MAX_TARIF).isEqualTo(100_000_000L);
    }

    @Test
    void un_debordement_leve_une_exception_au_lieu_de_boucler() {
        assertThatThrownBy(() -> Millimes.de(Long.MAX_VALUE).plus(Millimes.de(1))).isInstanceOf(ArithmeticException.class);
    }
}
