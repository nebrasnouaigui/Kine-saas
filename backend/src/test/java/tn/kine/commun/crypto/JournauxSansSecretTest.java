package tn.kine.commun.crypto;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.read.ListAppender;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

/** ADR-021 point 6 : ni clé, ni clair, ni chiffré, ni index dans les journaux ni dans les messages d'erreur. */
class JournauxSansSecretTest {

    final Logger racine = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
    final ListAppender<ILoggingEvent> appender = new ListAppender<>();
    Level niveauAvant;

    @BeforeEach
    void capturer() {
        niveauAvant = racine.getLevel();
        racine.setLevel(Level.ALL);
        appender.start();
        racine.addAppender(appender);
    }

    @AfterEach
    void restituer() {
        racine.detachAppender(appender);
        racine.setLevel(niveauAvant);
    }

    private String tout() {
        StringBuilder sb = new StringBuilder();
        for (ILoggingEvent e : appender.list) {
            sb.append(e.getFormattedMessage()).append('\n');
            if (e.getThrowableProxy() != null) sb.append(ThrowableProxyUtil.asString(e.getThrowableProxy())).append('\n');
        }
        return sb.toString();
    }

    @Test
    void aucun_secret_dans_les_journaux_ni_les_erreurs() {
        String clair = "CIN-FICTIF-98765432";
        AesGcmCipher c = new AesGcmCipher("k1", Map.of("k1", CryptoTest.CLE));
        Hmac h = new Hmac(CryptoTest.CLE2);
        String chiffre = c.chiffrer(clair, "patient.numero_piece");
        String index = h.indexAveugle(UUID.randomUUID(), DomaineIndex.CIN, clair);
        StringBuilder erreurs = new StringBuilder();
        try {
            c.dechiffrer(chiffre, "patient.numero_affiliation");
        } catch (IllegalStateException e) {
            erreurs.append(e).append(Arrays.toString(e.getStackTrace())).append(e.getCause());
        }
        try {
            new AesGcmCipher("k1", Map.of("k1", "pas-du-base64-" + clair));
        } catch (IllegalArgumentException e) {
            erreurs.append(e.getMessage());
        }
        try {
            c.dechiffrer("v1:k1:AAAA:" + clair, "patient.numero_piece");
        } catch (IllegalStateException e) {
            erreurs.append(e.getMessage());
        }
        // Chemins qui journalisent : configuration avec clés éphémères.
        new CryptoConfig().aesGcmCipher("", "dev");
        new CryptoConfig().hmac("", "demo");

        String journal = tout() + erreurs;
        assertThat(journal).doesNotContain(clair).doesNotContain(chiffre).doesNotContain(index)
                .doesNotContain(CryptoTest.CLE).doesNotContain(CryptoTest.CLE2)
                .doesNotContain(CleFictives.DONNEES_DEMO).doesNotContain(CleFictives.INDEX_DEMO)
                .doesNotContain(CleFictives.DONNEES_TEST).doesNotContain(CleFictives.INDEX_TEST);
        assertThat(appender.list).isNotEmpty(); // l'avertissement de clé éphémère est bien capturé
    }
}
