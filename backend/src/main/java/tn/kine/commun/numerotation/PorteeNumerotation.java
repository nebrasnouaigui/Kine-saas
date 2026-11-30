package tn.kine.commun.numerotation;

import java.time.Instant;
import java.time.ZoneId;

/**
 * Portée d'une suite de numéros : UNE seule fonction décide de la clé (ADR-016). Aujourd'hui, par cabinet et par année CIVILE DU FUSEAU DU CABINET
 * (jamais celle d'UTC : à Tunis, le 31 décembre à 23h30 UTC est déjà le 1er janvier). Si la portée devient « par praticien » (QO-37), c'est ICI,
 * et avant la première facture réelle.
 */
public final class PorteeNumerotation {

    private PorteeNumerotation() {}

    public static int annee(Instant instant, ZoneId fuseau) {
        return instant.atZone(fuseau).getYear();
    }

    public static String cle(Instant instant, ZoneId fuseau) {
        return Integer.toString(annee(instant, fuseau));
    }

    /** Suite des codes DEC (ADR-016 amendé) : par cabinet et par ANNÉE civile du fuseau du cabinet (la suite NNN est annuelle, pas mensuelle). */
    public static String cleDeclaration(Instant instant, ZoneId fuseau) {
        return cle(instant, fuseau);
    }

    /** Mois (1 à 12) du fuseau du cabinet, affiché dans le code DEC (jamais le mois d'UTC). */
    public static int mois(Instant instant, ZoneId fuseau) {
        return instant.atZone(fuseau).getMonthValue();
    }

    /** Suite d'un avoir : la MÊME que celle de sa facture (ADR-028 point 3, à confirmer par écrit QO-29 point 2). */
    public static TypeNumero suiteAvoir(TypeNumero suiteDeLaFacture) {
        return suiteDeLaFacture;
    }
}
