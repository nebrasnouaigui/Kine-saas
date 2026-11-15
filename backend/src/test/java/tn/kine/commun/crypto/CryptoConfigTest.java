package tn.kine.commun.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** B-1 : les clés éphémères ne sont tolérées que pour dev, test et demo (trim, minuscules) ; tout le reste échoue au démarrage. */
class CryptoConfigTest {

    static final String CLE = Base64.getEncoder().encodeToString(new byte[32]);
    final CryptoConfig config = new CryptoConfig();

    @ParameterizedTest
    @ValueSource(strings = {"dev", "test", "demo", " DEV ", "Demo", "TEST"})
    void cle_ephemere_autorisee_pour_dev_test_demo(String env) {
        assertThat(config.aesGcmCipher("", env)).isNotNull();
        assertThat(config.hmac("", env)).isNotNull();
        assertThat(config.hmac(null, env)).isNotNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"prod", "PROD", "Prod", " prod ", "production", "", "   ", "inconnu", "stagin", "devv"})
    void cle_absente_refusee_hors_dev_test_demo(String env) {
        assertThatThrownBy(() -> config.aesGcmCipher("", env)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> config.hmac("  ", env)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void environnement_null_refuse() {
        assertThatThrownBy(() -> config.aesGcmCipher("", null)).isInstanceOf(IllegalStateException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"prod", "PROD", "", "inconnu"})
    void cle_fournie_acceptee_quel_que_soit_l_environnement(String env) {
        assertThatCode(() -> config.aesGcmCipher(CLE, env)).doesNotThrowAnyException();
        assertThatCode(() -> config.hmac(CLE, env)).doesNotThrowAnyException();
    }
}
