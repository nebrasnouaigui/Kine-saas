package tn.kine.commun.numerotation;

/**
 * Numéro affiché d'un document : « n°/année » sur quatre chiffres au moins (0001/2026), préfixe E- pour une facture d'essai, R- pour un reçu.
 * Le stockage reste {@code annee} + {@code numero} (ADR-028 point 7).
 */
public final class FormatNumeroDocument {

    private FormatNumeroDocument() {}

    private static String corps(int annee, int numero) {
        return String.format(java.util.Locale.ROOT, "%04d/%d", numero, annee); // chiffres latins quelle que soit la locale de la JVM
    }

    public static String facture(int annee, int numero, boolean essai) {
        return (essai ? "E-" : "") + corps(annee, numero);
    }

    public static String recu(int annee, int numero) {
        return "R-" + corps(annee, numero);
    }
}
