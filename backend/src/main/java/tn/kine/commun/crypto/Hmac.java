package tn.kine.commun.crypto;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Index aveugle HMAC-SHA256 de {@code domaine ":" cabinetId ":" valeurNormalisée} (ADR-007 v0.3, ADR-021) : le domaine sépare
 * CIN, passeport et affiliation ; le cabinet empêche de corréler une même personne entre deux cabinets en lisant la base.
 * Normalisation unique : trim, majuscules (Locale.ROOT), suppression de tout blanc Unicode, des tirets, barres obliques et points.
 */
public class Hmac {

    private final SecretKeySpec cle;

    public Hmac(String cleBase64) {
        this.cle = new SecretKeySpec(AesGcmCipher.decoderCle(cleBase64), "HmacSHA256");
    }

    /** Renvoie nul si la valeur est nulle ou vide après normalisation (une valeur vide n'est pas un identifiant). */
    public String indexAveugle(UUID cabinetId, DomaineIndex domaine, String valeur) {
        Objects.requireNonNull(cabinetId, "cabinetId");
        Objects.requireNonNull(domaine, "domaine");
        if (valeur == null) return null;
        String normalise = normaliser(valeur);
        if (normalise.isEmpty()) return null;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(cle);
            String entree = domaine.name() + ":" + cabinetId + ":" + normalise;
            return HexFormat.of().formatHex(mac.doFinal(entree.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC impossible");
        }
    }

    public static String normaliser(String valeur) {
        return valeur.trim().toUpperCase(Locale.ROOT).replaceAll("(?U)[\\s\\-/.]+", "");
    }

    @Override
    public String toString() {
        return "Hmac[***]";
    }
}
