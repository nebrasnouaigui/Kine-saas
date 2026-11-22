package tn.kine.commun.numerotation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

/** La clé d'une suite est l'année du FUSEAU DU CABINET, jamais celle d'UTC (ADR-016 amendé, ADR-009). */
class PorteeNumerotationTest {

    private static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");

    @Test
    void le_31_decembre_23h30_utc_est_deja_l_annee_suivante_a_tunis() {
        assertThat(PorteeNumerotation.cle(Instant.parse("2026-12-31T23:30:00Z"), TUNIS)).isEqualTo("2027");
        assertThat(PorteeNumerotation.annee(Instant.parse("2026-12-31T23:30:00Z"), TUNIS)).isEqualTo(2027);
    }

    @Test
    void le_31_decembre_22h30_utc_reste_dans_l_annee_a_tunis() {
        assertThat(PorteeNumerotation.cle(Instant.parse("2026-12-31T22:30:00Z"), TUNIS)).isEqualTo("2026");
    }

    @Test
    void l_avoir_partage_la_suite_de_sa_facture_d_origine() {
        assertThat(PorteeNumerotation.suiteAvoir(TypeNumero.FACTURE)).isEqualTo(TypeNumero.FACTURE);
        assertThat(PorteeNumerotation.suiteAvoir(TypeNumero.FACTURE_ESSAI)).isEqualTo(TypeNumero.FACTURE_ESSAI);
    }
}
