package tn.kine.priseencharge.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tn.kine.patient.TypeAssure;
import tn.kine.priseencharge.domain.QualitePec;

/** Plan S4, test 3 (S4-20) : la qualité n'est suggérée que pour un assuré principal. */
class SuggestionQualiteTest {

    @Test
    void assure_principal_donne_assure() {
        assertThat(SuggestionQualite.suggerer(TypeAssure.ASSURE_PRINCIPAL)).contains(QualitePec.ASSURE);
    }

    @Test
    void ayant_droit_ne_donne_aucune_suggestion() {
        assertThat(SuggestionQualite.suggerer(TypeAssure.AYANT_DROIT)).isEmpty();
    }

    @Test
    void type_absent_ne_donne_aucune_suggestion() {
        assertThat(SuggestionQualite.suggerer(null)).isEmpty();
    }
}
