package tn.kine.commun.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** ADR-021 : AES-256-GCM, format v2 avec AAD obligatoire par colonne. */
class CryptoTest {

    static final String CLE = Base64.getEncoder().encodeToString(new byte[32]);
    static final String CLE2 = Base64.getEncoder().encodeToString(new byte[] {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16,
            17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32});
    static final String CTX = "patient.numero_piece";

    @Test
    void aller_retour_format_v2_et_iv_aleatoire() {
        AesGcmCipher c = new AesGcmCipher("k1", Map.of("k1", CLE));
        String a = c.chiffrer("00000000", CTX);
        String b = c.chiffrer("00000000", CTX);
        assertThat(a).startsWith("v2:k1:").doesNotContain("00000000").isNotEqualTo(b);
        assertThat(c.dechiffrer(a, CTX)).isEqualTo("00000000");
        assertThat(c.dechiffrer(b, CTX)).isEqualTo("00000000");
        assertThat(c.chiffrer(null, CTX)).isNull();
        assertThat(c.dechiffrer(null, CTX)).isNull();
    }

    @Test
    void aller_retour_valeur_vide_et_unicode() {
        AesGcmCipher c = new AesGcmCipher("k1", Map.of("k1", CLE));
        assertThat(c.dechiffrer(c.chiffrer("", CTX), CTX)).isEmpty();
        assertThat(c.dechiffrer(c.chiffrer("é ß 😀 العربية", CTX), CTX)).isEqualTo("é ß 😀 العربية");
    }

    @Test
    void mauvais_contexte_refuse_sans_rien_reveler() {
        AesGcmCipher c = new AesGcmCipher("k1", Map.of("k1", CLE));
        String chiffre = c.chiffrer("secret-fictif", "patient.numero_piece");
        assertThatThrownBy(() -> c.dechiffrer(chiffre, "patient.numero_affiliation"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageNotContaining("secret-fictif").hasMessageNotContaining("patient");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  ", "\t"})
    void contexte_obligatoire(String contexte) {
        AesGcmCipher c = new AesGcmCipher("k1", Map.of("k1", CLE));
        String chiffre = c.chiffrer("x", CTX);
        assertThatThrownBy(() -> c.chiffrer("x", contexte)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> c.dechiffrer(chiffre, contexte)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void contexte_obligatoire_meme_pour_une_valeur_nulle() {
        AesGcmCipher c = new AesGcmCipher("k1", Map.of("k1", CLE));
        assertThatThrownBy(() -> c.chiffrer(null, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void falsification_et_mauvaise_cle_detectees() {
        AesGcmCipher c = new AesGcmCipher("k1", Map.of("k1", CLE));
        String chiffre = c.chiffrer("secret", CTX);
        String[] p = chiffre.split(":");
        String abime = p[0] + ":" + p[1] + ":" + p[2] + ":" + (p[3].startsWith("A") ? "B" : "A") + p[3].substring(1);
        assertThatThrownBy(() -> c.dechiffrer(abime, CTX)).isInstanceOf(IllegalStateException.class);
        AesGcmCipher autre = new AesGcmCipher("k1", Map.of("k1", CLE2));
        assertThatThrownBy(() -> autre.dechiffrer(chiffre, CTX)).isInstanceOf(IllegalStateException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"v1:k1:AAAAAAAAAAAAAAAA:AAAA", "v3:k1:AAAAAAAAAAAAAAAA:AAAA", "V2:k1:AAAAAAAAAAAAAAAA:AAAA", ":k1:AAAAAAAAAAAAAAAA:AAAA",
            "v2:inconnue:AAAAAAAAAAAAAAAA:AAAA", "v2:k1:AAAA", "v2:k1:AAAA:AAAA:AAAA", "n importe quoi", "", "v2:k1:!!!:???"})
    void format_ou_version_inconnus_refuses(String stocke) {
        AesGcmCipher c = new AesGcmCipher("k1", Map.of("k1", CLE));
        assertThatThrownBy(() -> c.dechiffrer(stocke, CTX)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void le_format_v1_n_est_plus_lu() {
        // Un chiffré v1 (sans AAD) doit être refusé : le décodeur v1 est supprimé (ADR-021, aucune donnée n'existe).
        assertThatThrownBy(() -> new AesGcmCipher("k1", Map.of("k1", CLE)).dechiffrer("v1:k1:AAAAAAAAAAAAAAAA:AAAAAAAAAAAAAAAAAAAAAAAAAAAAAA==", CTX))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rotation_les_anciennes_cles_restent_lisibles() {
        String ancien = new AesGcmCipher("k1", Map.of("k1", CLE)).chiffrer("x", CTX);
        AesGcmCipher nouveau = new AesGcmCipher("k2", Map.of("k1", CLE, "k2", CLE2));
        assertThat(nouveau.dechiffrer(ancien, CTX)).isEqualTo("x");
        assertThat(nouveau.chiffrer("x", CTX)).startsWith("v2:k2:");
        // et la nouvelle clé reste soumise à l'AAD
        assertThatThrownBy(() -> nouveau.dechiffrer(nouveau.chiffrer("x", CTX), "autre.colonne")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void identifiant_de_cle_avec_deux_points_refuse() {
        assertThatThrownBy(() -> new AesGcmCipher("a:b", Map.of("a:b", CLE))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void cle_invalide_refusee_sans_reveler_la_valeur() {
        assertThatThrownBy(() -> new AesGcmCipher("k1", Map.of("k1", "court"))).isInstanceOf(IllegalArgumentException.class)
                .hasMessageNotContaining("court");
    }

    @Test
    void to_string_ne_revele_aucune_cle() {
        assertThat(new AesGcmCipher("k1", Map.of("k1", CLE)).toString()).doesNotContain(CLE).doesNotContain("k1");
    }
}
