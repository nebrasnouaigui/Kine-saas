package tn.kine.declaration.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/**
 * S7a T2 (plan 5.2, H7a-9) : l'ancienneté est le nombre de jours entre la dernière séance de la facture et le jour du cabinet ; l'alerte est « plus de N jours »
 * (strictement). La borne est une HYPOTHÈSE à confirmer (suffixe a_confirmer). Aucune échéance légale n'est calculée (QO-28).
 */
class AlerteADeclarerTest {

    private static final LocalDate DERNIERE = LocalDate.parse("2026-12-11");

    @Test
    void l_anciennete_est_le_nombre_de_jours_entre_la_derniere_seance_et_le_jour_du_cabinet() {
        assertThat(AlerteADeclarer.ancienneteJours(DERNIERE, LocalDate.parse("2026-12-11"))).isZero();
        assertThat(AlerteADeclarer.ancienneteJours(DERNIERE, LocalDate.parse("2027-01-10"))).isEqualTo(30);
        assertThat(AlerteADeclarer.ancienneteJours(DERNIERE, LocalDate.parse("2027-01-11"))).isEqualTo(31);
        assertThat(AlerteADeclarer.ancienneteJours(DERNIERE, LocalDate.parse("2026-12-09"))).as("dernière séance dans le futur").isEqualTo(-2);
    }

    @Test
    void a_30_jours_pas_d_alerte_a_31_jours_alerte_pour_un_seuil_de_30_a_confirmer() {
        assertThat(AlerteADeclarer.enAlerte(30, 30)).isFalse();
        assertThat(AlerteADeclarer.enAlerte(31, 30)).isTrue();
    }

    @Test
    void les_bornes_du_seuil_1_et_365_sont_strictes() {
        assertThat(AlerteADeclarer.enAlerte(1, 1)).isFalse();
        assertThat(AlerteADeclarer.enAlerte(2, 1)).isTrue();
        assertThat(AlerteADeclarer.enAlerte(365, 365)).isFalse();
        assertThat(AlerteADeclarer.enAlerte(366, 365)).isTrue();
    }

    @Test
    void une_facture_dont_la_derniere_seance_est_dans_le_futur_n_est_jamais_en_alerte() {
        assertThat(AlerteADeclarer.enAlerte(-5, 30)).isFalse();
    }
}
