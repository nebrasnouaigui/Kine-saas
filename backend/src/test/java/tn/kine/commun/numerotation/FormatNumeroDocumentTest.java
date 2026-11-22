package tn.kine.commun.numerotation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Forme « n°/année » observée [CC] ; le stockage reste annee + numero (ADR-028 point 7). */
class FormatNumeroDocumentTest {

    @Test
    void facture_reelle_en_quatre_chiffres_puis_l_annee() {
        assertThat(FormatNumeroDocument.facture(2026, 1, false)).isEqualTo("0001/2026");
        assertThat(FormatNumeroDocument.facture(2026, 42, false)).isEqualTo("0042/2026");
    }

    @Test
    void facture_d_essai_prefixee_E() {
        assertThat(FormatNumeroDocument.facture(2026, 1, true)).isEqualTo("E-0001/2026");
    }

    @Test
    void recu_prefixe_R() {
        assertThat(FormatNumeroDocument.recu(2026, 3)).isEqualTo("R-0003/2026");
    }

    @Test
    void au_dela_de_9999_le_numero_s_allonge_sans_troncature() {
        assertThat(FormatNumeroDocument.facture(2027, 10_000, false)).isEqualTo("10000/2027");
        assertThat(FormatNumeroDocument.facture(2027, 123_456, true)).isEqualTo("E-123456/2027");
    }
}
