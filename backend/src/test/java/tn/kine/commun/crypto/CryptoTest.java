package tn.kine.commun.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CryptoTest {

    static final String CLE = Base64.getEncoder().encodeToString(new byte[32]);
    static final String CLE2 = Base64.getEncoder().encodeToString(new byte[] {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16,
            17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32});

    @Test
    void aes_gcm_aller_retour_format_versionne_et_iv_aleatoire() {
        AesGcmCipher c = new AesGcmCipher("v1", Map.of("v1", CLE));
        String a = c.chiffrer("00000000");
        String b = c.chiffrer("00000000");
        assertThat(a).startsWith("v1:v1:").doesNotContain("00000000").isNotEqualTo(b);
        assertThat(c.dechiffrer(a)).isEqualTo("00000000");
        assertThat(c.chiffrer(null)).isNull();
    }

    @Test
    void aes_gcm_detecte_la_falsification_et_une_mauvaise_cle() {
        AesGcmCipher c = new AesGcmCipher("v1", Map.of("v1", CLE));
        String chiffre = c.chiffrer("secret");
        String[] p = chiffre.split(":");
        String abime = p[0] + ":" + p[1] + ":" + p[2] + ":" + (p[3].startsWith("A") ? "B" : "A") + p[3].substring(1);
        assertThatThrownBy(() -> c.dechiffrer(abime)).isInstanceOf(IllegalStateException.class);
        AesGcmCipher autre = new AesGcmCipher("v1", Map.of("v1", CLE2));
        assertThatThrownBy(() -> autre.dechiffrer(chiffre)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rotation_les_anciennes_cles_restent_lisibles() {
        String ancien = new AesGcmCipher("v1", Map.of("v1", CLE)).chiffrer("x");
        AesGcmCipher nouveau = new AesGcmCipher("v2", Map.of("v1", CLE, "v2", CLE2));
        assertThat(nouveau.dechiffrer(ancien)).isEqualTo("x");
        assertThat(nouveau.chiffrer("x")).startsWith("v1:v2:");
    }

    @Test
    void hmac_normalise_et_deterministe() {
        Hmac h = new Hmac(CLE);
        assertThat(h.indexAveugle(" ab 12 ")).isEqualTo(h.indexAveugle("AB12")).hasSize(64);
        assertThat(h.indexAveugle("AB12")).isNotEqualTo(new Hmac(CLE2).indexAveugle("AB12"));
        assertThat(h.indexAveugle(null)).isNull();
    }

    @Test
    void hmac_ignore_tout_blanc_unicode_et_ascii() {
        Hmac h = new Hmac(CLE);
        String attendu = h.indexAveugle("AB12CD");
        assertThat(h.indexAveugle("ab\t12\ncd")).isEqualTo(attendu);
        assertThat(h.indexAveugle("ab\r\n 12\fcd")).isEqualTo(attendu);
        assertThat(h.indexAveugle("ab" + (char) 0xA0 + "12" + (char) 0x2007 + "cd" + (char) 0x202F)).isEqualTo(attendu);
        assertThat(h.indexAveugle((char) 0x3000 + "ab 12 cd")).isEqualTo(attendu);
    }

    @Test
    void cle_invalide_refusee() {
        assertThatThrownBy(() -> new AesGcmCipher("v1", Map.of("v1", "court"))).isInstanceOf(IllegalArgumentException.class);
    }
}
