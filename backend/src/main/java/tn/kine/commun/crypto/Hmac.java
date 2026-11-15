package tn.kine.commun.crypto;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import java.util.Locale;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Index aveugle HMAC-SHA256 de la valeur normalisée (trim, majuscules, sans espaces) - ADR-007. */
public class Hmac {

    private final SecretKeySpec cle;

    public Hmac(String cleBase64) {
        this.cle = new SecretKeySpec(AesGcmCipher.decoderCle(cleBase64), "HmacSHA256");
    }

    public String indexAveugle(String valeur) {
        if (valeur == null) return null;
        String normalise = valeur.replaceAll("(?U)\\s+", "").toUpperCase(Locale.ROOT);
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(cle);
            return HexFormat.of().formatHex(mac.doFinal(normalise.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC impossible", e);
        }
    }
}
