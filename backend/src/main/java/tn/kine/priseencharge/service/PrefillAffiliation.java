package tn.kine.priseencharge.service;

/**
 * Découpage HEURISTIQUE du n° d'affiliation par défaut du patient en racine et clé (QO-32) : coupe au DERNIER séparateur ({@code /}, {@code -}
 * ou espace) ; sans séparateur tout va dans la racine. Les valeurs restent modifiables à l'écran ; la confirmation exige les deux parties.
 */
public final class PrefillAffiliation {

    private PrefillAffiliation() {}

    /** Racine et clé, chacune nulle si absente. {@code toString()} ne révèle rien. */
    public record Affiliation(String racine, String cle) {
        @Override public String toString() { return "Affiliation[***]"; }
    }

    public static Affiliation decouper(String affiliation) {
        if (affiliation == null || affiliation.isBlank()) return new Affiliation(null, null);
        String valeur = affiliation.trim();
        int i = Math.max(valeur.lastIndexOf('/'), Math.max(valeur.lastIndexOf('-'), valeur.lastIndexOf(' ')));
        if (i < 0) return new Affiliation(valeur, null);
        return new Affiliation(vide(valeur.substring(0, i).replaceAll("[ /-]+$", "")), vide(valeur.substring(i + 1)));
    }

    private static String vide(String s) {
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
}
