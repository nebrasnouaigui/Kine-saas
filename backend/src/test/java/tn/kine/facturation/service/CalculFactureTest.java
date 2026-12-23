package tn.kine.facturation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Random;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tn.kine.commun.montant.Millimes;
import tn.kine.facturation.service.CalculFacture.Ventilation;

/** ADR-017 point 3 : HT = TTC / (1 + taux) arrondi au millime le plus proche (demi vers le haut), TVA = TTC - HT. Montants fictifs. */
class CalculFactureTest {

    static Stream<Arguments> cas() {
        return Stream.of(
                Arguments.of(115_000L, 107_477L, 7_523L),
                Arguments.of(138_000L, 128_972L, 9_028L),
                Arguments.of(172_500L, 161_215L, 11_285L),
                Arguments.of(26_500L, 24_766L, 1_734L),
                Arguments.of(11_500L, 10_748L, 752L),
                // S6b-1 : totaux de factures CNAM (n séances x 11 500), calcul sur le TOTAL et non ligne par ligne
                Arguments.of(92_000L, 85_981L, 6_019L),
                Arguments.of(34_500L, 32_243L, 2_257L));
    }

    @ParameterizedTest(name = "TTC {0} a 7 % : HT {1}, TVA {2}")
    @MethodSource("cas")
    void ventilation_a_7_pour_cent(long ttc, long ht, long tva) {
        Ventilation v = CalculFacture.depuisTtc(Millimes.de(ttc), 700);
        assertThat(v.ttc().valeur()).isEqualTo(ttc);
        assertThat(v.ht().valeur()).isEqualTo(ht);
        assertThat(v.tva().valeur()).isEqualTo(tva);
    }

    @Test
    void s6b1_le_calcul_sur_le_total_ne_vaut_pas_la_somme_des_lignes_et_ht_plus_tva_egale_ttc_pour_1_a_200_seances() {
        Ventilation dix = CalculFacture.depuisTtc(Millimes.de(10 * 11_500L), 700);
        long sommeDesLignes = 10 * CalculFacture.depuisTtc(Millimes.de(11_500L), 700).ht().valeur();
        assertThat(dix.ht().valeur()).isEqualTo(107_477L).isNotEqualTo(sommeDesLignes);
        for (int n = 1; n <= 200; n++) {
            Ventilation v = CalculFacture.depuisTtc(Millimes.de(n * 11_500L), 700);
            assertThat(v.ht().plus(v.tva())).isEqualTo(v.ttc());
        }
    }

    @Test
    void s6b9_a_taux_zero_le_ht_egale_le_ttc_et_la_tva_est_nulle() {
        Ventilation v = CalculFacture.depuisTtc(Millimes.de(115_000L), 0);
        assertThat(v.ht().valeur()).isEqualTo(115_000L);
        assertThat(v.tva().valeur()).isZero();
    }

    @Test
    void au_plafond_exact_avec_le_taux_maximal_aucun_debordement_et_ht_plus_tva_egale_ttc() {
        Ventilation v = CalculFacture.depuisTtc(Millimes.de(Millimes.MAX_TARIF), 10_000);
        assertThat(v.ht().valeur()).isEqualTo(Millimes.MAX_TARIF / 2);
        assertThat(v.ht().plus(v.tva())).isEqualTo(v.ttc());
    }

    @Test
    void un_millime_ttc_donne_un_millime_ht_et_aucune_tva() {
        Ventilation v = CalculFacture.depuisTtc(Millimes.de(1), 700);
        assertThat(v.ht().valeur()).isEqualTo(1);
        assertThat(v.tva().valeur()).isZero();
    }

    @Test
    void taux_zero_ht_egale_ttc() {
        Ventilation v = CalculFacture.depuisTtc(Millimes.de(11_500), 0);
        assertThat(v.ht().valeur()).isEqualTo(11_500);
        assertThat(v.tva().valeur()).isZero();
    }

    @Test
    void un_taux_hors_bornes_ou_un_ttc_negatif_est_refuse() {
        assertThatThrownBy(() -> CalculFacture.depuisTtc(Millimes.de(1_000), -1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CalculFacture.depuisTtc(Millimes.de(1_000), 10_001)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CalculFacture.depuisTtc(Millimes.de(-1), 700)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void ht_plus_tva_egale_ttc_et_ht_est_l_arrondi_au_plus_proche_sur_10_000_valeurs() {
        Random hasard = new Random(20_261_121L); // graine fixe : le test est déterministe
        for (int i = 0; i < 10_000; i++) {
            long ttc = 1 + hasard.nextInt(10_000_000);
            int taux = hasard.nextInt(10_001);
            Ventilation v = CalculFacture.depuisTtc(Millimes.de(ttc), taux);
            assertThat(v.ht().valeur() + v.tva().valeur()).as("ttc %d taux %d", ttc, taux).isEqualTo(ttc);
            assertThat(v.tva().valeur()).isGreaterThanOrEqualTo(0);
            long attendu = BigDecimal.valueOf(ttc).multiply(BigDecimal.valueOf(10_000))
                    .divide(BigDecimal.valueOf(10_000L + taux), 0, RoundingMode.HALF_UP).longValueExact();
            assertThat(v.ht().valeur()).as("ht de %d a %d", ttc, taux).isEqualTo(attendu);
        }
    }

    @Test
    void l_avoir_reprend_les_montants_de_l_origine_en_negatif_sans_recalcul() {
        Ventilation origine = CalculFacture.depuisTtc(Millimes.de(11_500), 700);
        Ventilation avoir = CalculFacture.avoirDe(origine);
        assertThat(avoir.ttc().valeur()).isEqualTo(-11_500);
        assertThat(avoir.ht().valeur()).isEqualTo(-10_748);
        assertThat(avoir.tva().valeur()).isEqualTo(-752);
        assertThat(CalculFacture.avoirDe(avoir)).isEqualTo(origine);
    }
}
