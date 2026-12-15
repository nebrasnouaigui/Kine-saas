package tn.kine.commun.montant;

/**
 * Montant en millimes (ADR-009) : 1 DT = 1000 millimes. Entier signé (un avoir est négatif), jamais de décimale. Les opérations lèvent
 * {@link ArithmeticException} au débordement au lieu de boucler silencieusement.
 */
public record Millimes(long valeur) implements Comparable<Millimes> {

    /**
     * Plafond UNIQUE d'un tarif de séance et d'une créance : 100 000 DT = 100 000 000 millimes. Au-delà, c'est une faute de frappe (un tarif réaliste est de
     * quelques dizaines de DT) et le calcul de la TVA (TTC x 10 000) approcherait la limite d'un long. Repris par l'API (@Max), les services, les CHECK
     * SQL de V5 et le contrat.
     */
    public static final long MAX_TARIF = 100_000_000L;

    public static final Millimes ZERO = new Millimes(0);

    public static Millimes de(long valeur) {
        return new Millimes(valeur);
    }

    public Millimes plus(Millimes autre) {
        return new Millimes(Math.addExact(valeur, autre.valeur));
    }

    public Millimes moins(Millimes autre) {
        return new Millimes(Math.subtractExact(valeur, autre.valeur));
    }

    public Millimes oppose() {
        return new Millimes(Math.negateExact(valeur));
    }

    public Millimes max(Millimes autre) {
        return valeur >= autre.valeur ? this : autre;
    }

    public boolean estPositif() {
        return valeur > 0;
    }

    @Override
    public int compareTo(Millimes autre) {
        return Long.compare(valeur, autre.valeur);
    }
}
