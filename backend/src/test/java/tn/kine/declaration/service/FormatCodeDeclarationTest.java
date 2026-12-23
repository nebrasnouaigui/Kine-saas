package tn.kine.declaration.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import org.junit.jupiter.api.Test;

/** S7a (ADR-031 point 6, H7a-6) : le code affiché est {@code DEC/MM/AAAA/NNN}, calculé à partir des trois colonnes stockées ; chiffres latins quelle que soit la locale. */
class FormatCodeDeclarationTest {

    @Test
    void le_code_a_le_mois_sur_deux_chiffres_et_le_numero_sur_trois() {
        assertThat(FormatCodeDeclaration.formater(2026, 11, 1)).isEqualTo("DEC/11/2026/001");
        assertThat(FormatCodeDeclaration.formater(2026, 1, 12)).isEqualTo("DEC/01/2026/012");
        assertThat(FormatCodeDeclaration.formater(2027, 12, 345)).isEqualTo("DEC/12/2027/345");
    }

    @Test
    void au_dela_de_999_le_numero_garde_tous_ses_chiffres() {
        assertThat(FormatCodeDeclaration.formater(2026, 6, 1234)).isEqualTo("DEC/06/2026/1234");
    }

    @Test
    void les_chiffres_sont_latins_meme_avec_une_locale_arabe_par_defaut() {
        Locale avant = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("ar-TN-u-nu-arab"));
            assertThat(FormatCodeDeclaration.formater(2026, 11, 1)).isEqualTo("DEC/11/2026/001");
        } finally {
            Locale.setDefault(avant);
        }
    }
}
