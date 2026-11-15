package tn.kine.commun.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class EnvironnementKineTest {

    @Test
    void lecture_normalisee_trim_et_minuscules() {
        assertThat(EnvironnementKine.lire(" PROD ")).isEqualTo(EnvironnementKine.PROD);
        assertThat(EnvironnementKine.lire("Demo")).isEqualTo(EnvironnementKine.DEMO);
        assertThat(EnvironnementKine.lire("dev")).isEqualTo(EnvironnementKine.DEV);
        assertThat(EnvironnementKine.lire("test")).isEqualTo(EnvironnementKine.TEST);
    }

    @Test
    void valeur_vide_nulle_ou_inconnue_n_est_jamais_sure() {
        for (String v : new String[] {null, "", "  ", "production", "Prod-eu", "x"}) {
            EnvironnementKine e = EnvironnementKine.lire(v);
            assertThat(e).isEqualTo(EnvironnementKine.INCONNU);
            assertThat(e.horsProduction()).isFalse();
        }
    }

    @Test
    void seuls_dev_test_demo_sont_hors_production() {
        assertThat(EnvironnementKine.DEV.horsProduction()).isTrue();
        assertThat(EnvironnementKine.TEST.horsProduction()).isTrue();
        assertThat(EnvironnementKine.DEMO.horsProduction()).isTrue();
        assertThat(EnvironnementKine.PROD.horsProduction()).isFalse();
    }
}
