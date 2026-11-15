package tn.kine.commun.crypto;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tn.kine.commun.config.EnvironnementKine;

@Configuration
class CryptoConfig {

    private static final Logger LOG = LoggerFactory.getLogger(CryptoConfig.class);

    private static String cleOuEphemere(String cle, String env, String nom) {
        if (cle != null && !cle.isBlank()) {
            // B3 : les clés fictives publiques (demo, test) ne protègent rien ; refusées hors dev, test et demo.
            if (CleFictives.estFictive(cle) && !EnvironnementKine.lire(env).horsProduction()) {
                throw new IllegalStateException("clé " + nom + " : clé fictive interdite hors kine.env dev, test ou demo");
            }
            return cle;
        }
        // B-1 : liste blanche. Valeur vide, inconnue, « Prod », « production » : échec au démarrage.
        if (!EnvironnementKine.lire(env).horsProduction()) {
            throw new IllegalStateException("clé " + nom + " absente : clé éphémère interdite hors kine.env dev, test ou demo");
        }
        LOG.warn("Clé {} absente : clé éphémère générée (dev, test ou demo uniquement)", nom);
        byte[] b = new byte[32];
        new SecureRandom().nextBytes(b);
        return Base64.getEncoder().encodeToString(b);
    }

    @Bean
    AesGcmCipher aesGcmCipher(@Value("${kine.crypto.data-key-v1:}") String cle, @Value("${kine.env:dev}") String env) {
        return new AesGcmCipher("v1", Map.of("v1", cleOuEphemere(cle, env, "DATA_KEY_V1")));
    }

    @Bean
    Hmac hmac(@Value("${kine.crypto.bidx-key-v1:}") String cle, @Value("${kine.env:dev}") String env) {
        return new Hmac(cleOuEphemere(cle, env, "BIDX_KEY_V1"));
    }
}
