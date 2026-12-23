package tn.kine.facturation.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tn.kine.AbstractIntegrationTest;

/**
 * FIGE le défaut de QO-42b : la base de la facture CNAM est la part CNAM seule, par UN seul bean, sans propriété d'environnement (ADR-029 point 1). Ce test
 * échoue si le défaut change sans être réécrit : passer à TOTAL est une décision (tarif total d'une séance sans créance, double compte avec les reçus), pas un
 * simple réglage.
 */
class BaseFacturePecParDefautTest extends AbstractIntegrationTest {

    @Autowired List<BaseFacturePec> bases;

    @Test
    void le_bean_actif_est_unique_et_c_est_la_part_cnam() {
        assertThat(bases).singleElement().satisfies(b -> assertThat(b.code()).isEqualTo(BaseFacturation.PART_CNAM));
    }
}
