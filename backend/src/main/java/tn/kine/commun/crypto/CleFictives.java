package tn.kine.commun.crypto;

import java.util.Set;

/**
 * Clés FICTIVES, publiques (versionnées) et STABLES des profils demo et test (B3) : elles gardent lisibles les champs chiffrés et
 * les index aveugles d'une base de démo persistante après un redémarrage. {@code application-demo.yml} et
 * {@code application-test.yml} en portent la même valeur (un test le vérifie). Elles ne protègent RIEN : {@link CryptoConfig}
 * refuse de les utiliser si {@code kine.env} n'est pas dev, test ou demo.
 */
public final class CleFictives {

    public static final String DONNEES_DEMO = "RklDVElWRS1ERU1PLUNMRS1ET05ORUVTLTAwMDAwMDE=";
    public static final String INDEX_DEMO = "RklDVElWRS1ERU1PLUNMRS1JTkRFWC0tLTAwMDAwMDE=";
    public static final String DONNEES_TEST = "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=";
    public static final String INDEX_TEST = "ICEiIyQlJicoKSorLC0uLzAxMjM0NTY3ODk6Ozw9Pj8=";

    private static final Set<String> TOUTES = Set.of(DONNEES_DEMO, INDEX_DEMO, DONNEES_TEST, INDEX_TEST);

    private CleFictives() {}

    public static boolean estFictive(String cleBase64) {
        return cleBase64 != null && TOUTES.contains(cleBase64.trim());
    }
}
