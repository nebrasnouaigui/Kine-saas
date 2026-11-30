package tn.kine.priseencharge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tn.kine.priseencharge.domain.PriseEnCharge;
import tn.kine.priseencharge.domain.StatutAccord;
import tn.kine.priseencharge.domain.StatutCycle;

/**
 * S7a T5 (ADR-032 H7a-2) : {@code PriseEnCharge.deposer} est la SEULE méthode de domaine qui pose DEPOSEE. Depuis CONFIRMEE seulement ; ni l'accord ni la date de confirmation ne
 * changent (cycle « suivi interne » inchangé) ; depuis tout autre cycle : refus, sans rien changer. Données fictives.
 */
class PriseEnChargeDeposerTest {

    private static final Instant T0 = Instant.parse("2026-12-01T10:00:00Z");
    private static final Instant T1 = Instant.parse("2026-12-07T10:00:00Z");

    private static PriseEnCharge confirmee() {
        PriseEnCharge p = PriseEnCharge.creer(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                new PriseEnCharge.Valeurs("13", 2026, 1, null, "123456", "12", null, null, 10, 11_500L, (short) 3, null), T0);
        p.confirmer(UUID.randomUUID(), T0);
        return p;
    }

    @Test
    void deposer_passe_une_pec_confirmee_a_deposee_sans_toucher_l_accord_ni_la_confirmation() {
        PriseEnCharge p = confirmee();
        StatutAccord accord = p.getStatutAccord();
        p.deposer(T1);
        assertThat(p.getStatutCycle()).isEqualTo(StatutCycle.DEPOSEE);
        assertThat(p.getStatutAccord()).isEqualTo(accord);
        assertThat(p.getNbPrescrites()).isEqualTo(10);
    }

    @Test
    void deposer_est_refuse_depuis_brouillon_et_depuis_deposee_et_ne_change_rien() {
        PriseEnCharge brouillon = PriseEnCharge.creer(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                new PriseEnCharge.Valeurs("13", 2026, 2, null, null, null, null, null, 10, 11_500L, null, null), T0);
        assertThatThrownBy(() -> brouillon.deposer(T1)).isInstanceOf(IllegalStateException.class);
        assertThat(brouillon.getStatutCycle()).isEqualTo(StatutCycle.BROUILLON);
        PriseEnCharge deposee = confirmee();
        deposee.deposer(T1);
        assertThatThrownBy(() -> deposee.deposer(T1.plusSeconds(60))).isInstanceOf(IllegalStateException.class);
        assertThat(deposee.getStatutCycle()).isEqualTo(StatutCycle.DEPOSEE);
    }
}
