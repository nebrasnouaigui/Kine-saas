package tn.kine.facturation.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tn.kine.commun.montant.Millimes;
import tn.kine.facturation.service.SelectionSeancesFacturables.Seance;

/** Base PART_CNAM (hypothèse QO-42b) : la ligne d'une séance est le tarif CNAM de la PEC, tel quel (ADR-029 point 1). */
class BaseFacturePartCnamTest extends BaseFacturePecContratTest {

    @Override
    BaseFacturePec base() {
        return new BaseFacturePartCnam();
    }

    @Test
    void la_ligne_est_le_tarif_cnam_de_la_pec() {
        Seance s = new Seance(UUID.randomUUID(), Instant.parse("2026-12-07T08:00:00Z"), false);
        assertThat(new BaseFacturePartCnam().montantTtc(s, Millimes.de(11_500))).isEqualTo(Millimes.de(11_500));
        assertThat(new BaseFacturePartCnam().code()).isEqualTo(BaseFacturation.PART_CNAM);
    }
}
