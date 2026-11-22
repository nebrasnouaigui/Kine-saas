package tn.kine.facturation.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tn.kine.commun.montant.Millimes;
import tn.kine.facturation.service.SelectionSeancesFacturables.Seance;

/**
 * Contrat de toute implémentation de {@link BaseFacturePec} (ADR-029 point 1) : montant strictement positif, déterministe, indépendant de l'ordre des appels
 * et des autres séances. S'applique aussi à une future base TOTAL.
 */
abstract class BaseFacturePecContratTest {

    abstract BaseFacturePec base();

    private static Seance seance(long n) {
        return new Seance(new UUID(0, n), Instant.parse("2026-12-07T08:00:00Z").plusSeconds(n), false);
    }

    @Test
    void le_montant_est_strictement_positif() {
        assertThat(base().montantTtc(seance(1), Millimes.de(11_500)).estPositif()).isTrue();
    }

    @Test
    void le_montant_est_deterministe_et_ne_depend_pas_de_l_ordre_des_appels() {
        BaseFacturePec b = base();
        Millimes premier = b.montantTtc(seance(1), Millimes.de(11_500));
        b.montantTtc(seance(7), Millimes.de(11_500));
        b.montantTtc(seance(3), Millimes.de(9_000));
        assertThat(b.montantTtc(seance(1), Millimes.de(11_500))).isEqualTo(premier);
    }

    @Test
    void le_code_est_stable() {
        assertThat(base().code()).isEqualTo(base().code());
    }
}
