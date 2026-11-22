package archfictif.montant;

import java.math.BigDecimal;

/** Fictif : un montant en entier (conforme) et des types décimaux interdits (violations). Hors de tn.kine : jamais chargé par Spring. */
public class FixturesMontant {

    public static class Conforme {
        long total;
        public long ajouter(long a, long b) { return a + b; }
    }

    public static class ChampDouble {
        double tva;
    }

    public static class RetourFloat {
        public float taux() { return 0.07f; }
    }

    public static class ParametreBigDecimal {
        public long ht(BigDecimal ttc) { return ttc.longValue(); }
    }

    public static class AppelMathDouble {
        public long arrondir(long x) { return Math.round(Math.floor(x / 1000.0)); }
    }

    public static class ChampDoubleObjet {
        Double tva;
    }
}
