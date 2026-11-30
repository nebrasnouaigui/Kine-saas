package tn.kine.priseencharge.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.Test;
import tn.kine.priseencharge.domain.StatutCycle;

/**
 * S7a T5 (ADR-032 H7a-2, plan 5.5) : UNE PEC est déposable si et seulement si son cycle est CONFIRMEE (validation interne faite, pas encore déposée). Brouillon : non ; déjà
 * déposée ou remboursée : non (aucun double dépôt, aucun retour).
 */
class ReglesPecDeposableTest {

    @Test
    void seule_une_pec_confirmee_est_deposable() {
        assertThat(Arrays.stream(StatutCycle.values()).filter(ReglesPec::deposable)).containsExactly(StatutCycle.CONFIRMEE);
    }

    @Test
    void une_pec_deja_deposee_ou_remboursee_ne_se_redepose_pas() {
        assertThat(ReglesPec.deposable(StatutCycle.DEPOSEE)).isFalse();
        assertThat(ReglesPec.deposable(StatutCycle.REMBOURSEE)).isFalse();
        assertThat(ReglesPec.deposable(StatutCycle.BROUILLON)).isFalse();
    }
}
