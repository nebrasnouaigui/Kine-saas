package tn.kine.commun.crypto;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** AES-256-GCM, IV aléatoire de 12 octets, format stocké {@code v1:<keyId>:<iv>:<texte chiffré>} (ADR-007). */
public class AesGcmCipher {

    private static final String VERSION = "v1";
    private static final SecureRandom RNG = new SecureRandom();

    private final String idCleCourante;
    private final Map<String, SecretKeySpec> cles = new HashMap<>();

    public AesGcmCipher(String idCleCourante, Map<String, String> clesBase64) {
        clesBase64.forEach((id, b64) -> cles.put(id, new SecretKeySpec(decoderCle(b64), "AES")));
        if (!cles.containsKey(idCleCourante)) {
            throw new IllegalArgumentException("clé courante inconnue");
        }
        this.idCleCourante = idCleCourante;
    }

    static byte[] decoderCle(String b64) {
        byte[] cle;
        try {
            cle = Base64.getDecoder().decode(b64);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("clé invalide : base64 attendu");
        }
        if (cle.length != 32) {
            throw new IllegalArgumentException("clé invalide : 32 octets attendus");
        }
        return cle;
    }

    public String chiffrer(String clair) {
        if (clair == null) return null;
        try {
            byte[] iv = new byte[12];
            RNG.nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, cles.get(idCleCourante), new GCMParameterSpec(128, iv));
            byte[] ct = c.doFinal(clair.getBytes(StandardCharsets.UTF_8));
            Base64.Encoder b = Base64.getEncoder();
            return VERSION + ":" + idCleCourante + ":" + b.encodeToString(iv) + ":" + b.encodeToString(ct);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("chiffrement impossible", e);
        }
    }

    public String dechiffrer(String stocke) {
        if (stocke == null) return null;
        try {
            String[] p = stocke.split(":");
            if (p.length != 4 || !VERSION.equals(p[0]) || !cles.containsKey(p[1])) {
                throw new IllegalStateException("format ou clé inconnus");
            }
            Base64.Decoder d = Base64.getDecoder();
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, cles.get(p[1]), new GCMParameterSpec(128, d.decode(p[2])));
            return new String(c.doFinal(d.decode(p[3])), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("déchiffrement impossible", null);
        }
    }
}
