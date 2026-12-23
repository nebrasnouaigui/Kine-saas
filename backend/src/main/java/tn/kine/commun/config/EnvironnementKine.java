package tn.kine.commun.config;

import java.util.Locale;

/**
 * Règle unique de lecture de {@code kine.env} (B-1). Tout ce qui n'est pas exactement dev, test, demo ou prod
 * (après trim et minuscules) vaut {@link #INCONNU} et est traité comme potentiellement réel : jamais de clé
 * éphémère ni de profil demo.
 */
public enum EnvironnementKine {
    DEV, TEST, DEMO, PROD, INCONNU;

    public static EnvironnementKine lire(String valeur) {
        if (valeur == null) return INCONNU;
        return switch (valeur.trim().toLowerCase(Locale.ROOT)) {
            case "dev" -> DEV;
            case "test" -> TEST;
            case "demo" -> DEMO;
            case "prod" -> PROD;
            default -> INCONNU;
        };
    }

    /** Seuls dev, test et demo sont sûrs pour des données fictives et des clés éphémères. */
    public boolean horsProduction() {
        return this == DEV || this == TEST || this == DEMO;
    }
}
