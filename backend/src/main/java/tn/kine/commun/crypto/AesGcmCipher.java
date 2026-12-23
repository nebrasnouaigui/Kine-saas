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

/**
 * AES-256-GCM, IV aléatoire de 12 octets, format stocké {@code v2:<keyId>:<iv>:<texte chiffré>} (ADR-007, ADR-021).
 * Le contexte « table.colonne » est OBLIGATOIRE : il est passé en AAD ({@code "kine/" + contexte}), si bien qu'un chiffré
 * recopié dans une autre colonne ne se déchiffre pas. Le format v1 (sans AAD) n'existe plus. Aucun message d'erreur
 * ne contient de clair, de chiffré, de clé ni de contexte.
 */
public class AesGcmCipher {

    private static final String VERSION = "v2";
    private static final SecureRandom RNG = new SecureRandom();

    private final String idCleCourante;
    private final Map<String, SecretKeySpec> cles = new HashMap<>();

    public AesGcmCipher(String idCleCourante, Map<String, String> clesBase64) {
        clesBase64.forEach((id, b64) -> {
            if (id == null || id.isBlank() || id.contains(":")) {
                throw new IllegalArgumentException("identifiant de clé invalide");
            }
            cles.put(id, new SecretKeySpec(decoderCle(b64), "AES"));
        });
        if (!cles.containsKey(idCleCourante)) {
            throw new IllegalArgumentException("clé courante inconnue");
        }
        this.idCleCourante = idCleCourante;
    }

    static byte[] decoderCle(String b64) {
        byte[] cle;
        try {
            cle = Base64.getDecoder().decode(b64 == null ? "" : b64.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("clé invalide : base64 attendu");
        }
        if (cle.length != 32) {
            throw new IllegalArgumentException("clé invalide : 32 octets attendus");
        }
        return cle;
    }

    private static byte[] aad(String contexte) {
        if (contexte == null || contexte.isBlank()) {
            throw new IllegalArgumentException("contexte de chiffrement obligatoire");
        }
        return ("kine/" + contexte).getBytes(StandardCharsets.UTF_8);
    }

    public String chiffrer(String clair, String contexte) {
        byte[] aad = aad(contexte); // contrôlé même pour une valeur nulle : un convertisseur sans contexte échoue dès le premier test
        if (clair == null) return null;
        try {
            byte[] iv = new byte[12];
            RNG.nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, cles.get(idCleCourante), new GCMParameterSpec(128, iv));
            c.updateAAD(aad);
            byte[] ct = c.doFinal(clair.getBytes(StandardCharsets.UTF_8));
            Base64.Encoder b = Base64.getEncoder();
            return VERSION + ":" + idCleCourante + ":" + b.encodeToString(iv) + ":" + b.encodeToString(ct);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("chiffrement impossible");
        }
    }

    public String dechiffrer(String stocke, String contexte) {
        byte[] aad = aad(contexte);
        if (stocke == null) return null;
        try {
            String[] p = stocke.split(":", -1);
            if (p.length != 4 || !VERSION.equals(p[0]) || !cles.containsKey(p[1])) {
                throw new IllegalStateException("format ou clé inconnus");
            }
            Base64.Decoder d = Base64.getDecoder();
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, cles.get(p[1]), new GCMParameterSpec(128, d.decode(p[2])));
            c.updateAAD(aad);
            return new String(c.doFinal(d.decode(p[3])), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("déchiffrement impossible");
        }
    }

    @Override
    public String toString() {
        return "AesGcmCipher[***]";
    }
}
