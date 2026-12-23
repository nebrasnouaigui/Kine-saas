package tn.kine.priseencharge.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tn.kine.priseencharge.domain.StatutAccord;

/** Plan S4, test 2 (ADR-024) : compteurs calculés à partir de nombres bruts. */
class CompteursPecTest {

    private static Compteurs c(StatutAccord accord, int prescrites, int autorisees, int faites, int horsAccord, int planifiees) {
        return ReglesPec.compteurs(accord, prescrites, autorisees, faites, horsAccord, planifiees);
    }

    @Test
    void accord_en_attente_restantes_et_a_planifier_sont_inconnus() {
        Compteurs k = c(StatutAccord.EN_ATTENTE, 10, 0, 3, 0, 4);
        assertThat(k.restantes()).isNull();
        assertThat(k.aPlanifier()).isNull();
        assertThat(k.alerte()).isFalse();
        assertThat(k.faites()).isEqualTo(3);
        assertThat(k.planifiees()).isEqualTo(4);
        assertThat(k.prescrites()).isEqualTo(10);
        assertThat(k.autorisees()).isZero();
    }

    @Test
    void huit_autorisees_et_trois_faites_donnent_cinq_restantes() {
        Compteurs k = c(StatutAccord.REDUITE, 10, 8, 3, 0, 0);
        assertThat(k.restantes()).isEqualTo(5);
        assertThat(k.aPlanifier()).isEqualTo(5);
    }

    @Test
    void quatre_planifiees_laissent_une_seance_a_planifier() {
        Compteurs k = c(StatutAccord.REDUITE, 10, 8, 3, 0, 4);
        assertThat(k.restantes()).isEqualTo(5);
        assertThat(k.aPlanifier()).isEqualTo(1);
    }

    @Test
    void a_planifier_n_est_jamais_negatif() {
        assertThat(c(StatutAccord.ACCORDEE, 10, 10, 8, 0, 5).aPlanifier()).isZero();
    }

    @Test
    void zero_restante() {
        Compteurs k = c(StatutAccord.ACCORDEE, 6, 6, 6, 0, 0);
        assertThat(k.restantes()).isZero();
        assertThat(k.aPlanifier()).isZero();
        assertThat(k.alerte()).isTrue();
        assertThat(k.depassement()).isZero();
    }

    @Test
    void depassement_quand_l_accord_est_reduit_sous_les_faites() {
        Compteurs k = c(StatutAccord.REDUITE, 10, 6, 8, 0, 0);
        assertThat(k.restantes()).isZero();
        assertThat(k.depassement()).isEqualTo(2);
    }

    @Test
    void les_seances_hors_accord_sont_exclues_des_faites_et_comptees_a_part() {
        Compteurs k = c(StatutAccord.ACCORDEE, 6, 6, 6, 1, 1);
        assertThat(k.faites()).isEqualTo(6);
        assertThat(k.horsAccord()).isEqualTo(1);
        assertThat(k.restantes()).isZero();
        assertThat(k.depassement()).isZero();
    }

    @Test
    void refusee_a_zero_autorisee_et_zero_restante() {
        Compteurs k = c(StatutAccord.REFUSEE, 8, 0, 0, 1, 2);
        assertThat(k.restantes()).isZero();
        assertThat(k.alerte()).isTrue();
    }

    @Test
    void seuil_d_alerte_deux_oui_trois_non_accord_en_attente_non() {
        assertThat(c(StatutAccord.ACCORDEE, 10, 10, 8, 0, 0).alerte()).isTrue();  // 2 restantes
        assertThat(c(StatutAccord.ACCORDEE, 10, 10, 7, 0, 0).alerte()).isFalse(); // 3 restantes
        assertThat(c(StatutAccord.EN_ATTENTE, 10, 0, 9, 0, 0).alerte()).isFalse();
    }
}
