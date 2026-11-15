package tn.kine.commun.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;

/** ADR-021 point 4 : index aveugle séparé par domaine et par cabinet, normalisation unique. */
class HmacTest {

    static final UUID CAB_A = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    static final UUID CAB_B = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    final Hmac h = new Hmac(CryptoTest.CLE);

    @Test
    void deterministe_hexadecimal_de_64_caracteres() {
        String i = h.indexAveugle(CAB_A, DomaineIndex.CIN, "01234567");
        assertThat(i).hasSize(64).matches("[0-9a-f]{64}").isEqualTo(h.indexAveugle(CAB_A, DomaineIndex.CIN, "01234567"));
    }

    @Test
    void memes_entrees_dans_deux_cabinets_donnent_des_index_differents() {
        for (DomaineIndex d : DomaineIndex.values()) {
            assertThat(h.indexAveugle(CAB_A, d, "01234567")).isNotEqualTo(h.indexAveugle(CAB_B, d, "01234567"));
        }
    }

    @Test
    void separation_de_domaine() {
        String cin = h.indexAveugle(CAB_A, DomaineIndex.CIN, "01234567");
        String passeport = h.indexAveugle(CAB_A, DomaineIndex.PASSEPORT, "01234567");
        String affiliation = h.indexAveugle(CAB_A, DomaineIndex.AFFILIATION, "01234567");
        assertThat(cin).isNotEqualTo(passeport).isNotEqualTo(affiliation);
        assertThat(passeport).isNotEqualTo(affiliation);
    }

    @Test
    void cle_differente_index_different() {
        assertThat(h.indexAveugle(CAB_A, DomaineIndex.CIN, "AB12")).isNotEqualTo(new Hmac(CryptoTest.CLE2).indexAveugle(CAB_A, DomaineIndex.CIN, "AB12"));
    }

    @Test
    void normalisation_tirets_barres_points_blancs_et_casse() {
        String attendu = h.indexAveugle(CAB_A, DomaineIndex.AFFILIATION, "12345678");
        assertThat(h.indexAveugle(CAB_A, DomaineIndex.AFFILIATION, "12 34-56/78")).isEqualTo(attendu);
        assertThat(h.indexAveugle(CAB_A, DomaineIndex.AFFILIATION, "12\t34\n56.78")).isEqualTo(attendu);
        assertThat(h.indexAveugle(CAB_A, DomaineIndex.AFFILIATION, "12" + (char) 0xA0 + "34" + (char) 0x2007 + "56" + (char) 0x202F + "78")).isEqualTo(attendu);
        assertThat(h.indexAveugle(CAB_A, DomaineIndex.AFFILIATION, (char) 0x3000 + " 12-34-56-78 ")).isEqualTo(attendu);
        String lettres = h.indexAveugle(CAB_A, DomaineIndex.PASSEPORT, "AB12CD");
        assertThat(h.indexAveugle(CAB_A, DomaineIndex.PASSEPORT, " ab 12-cd ")).isEqualTo(lettres);
    }

    @Test
    void valeurs_differentes_index_differents() {
        assertThat(h.indexAveugle(CAB_A, DomaineIndex.CIN, "01234567")).isNotEqualTo(h.indexAveugle(CAB_A, DomaineIndex.CIN, "01234568"));
    }

    @Test
    void nul_donne_nul_et_vide_apres_normalisation_donne_nul() {
        assertThat(h.indexAveugle(CAB_A, DomaineIndex.CIN, null)).isNull();
        assertThat(h.indexAveugle(CAB_A, DomaineIndex.CIN, " - / . ")).isNull();
    }

    @Test
    void cabinet_et_domaine_obligatoires() {
        assertThatThrownBy(() -> h.indexAveugle(null, DomaineIndex.CIN, "1")).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> h.indexAveugle(CAB_A, null, "1")).isInstanceOf(NullPointerException.class);
    }

    @Test
    void to_string_ne_revele_aucune_cle() {
        assertThat(h.toString()).doesNotContain(CryptoTest.CLE);
    }
}
