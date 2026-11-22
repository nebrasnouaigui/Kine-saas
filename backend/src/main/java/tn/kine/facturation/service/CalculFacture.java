package tn.kine.facturation.service;

import tn.kine.commun.montant.Millimes;

/**
 * Calcul de la TVA d'une facture (ADR-017 point 3), en entiers : la SEULE règle d'arrondi du code. Le tarif est TTC ; HT = TTC / (1 + taux) arrondi au
 * millime le plus proche (demi vers le haut), TVA = TTC - HT, donc HT + TVA = TTC exactement. Le taux est en points de base (700 = 7 %). Un avoir
 * REPREND les montants de la facture d'origine en négatif : jamais de recalcul (le taux du cabinet a pu changer entre-temps).
 */
public final class CalculFacture {

    private static final long BASE = 10_000L;

    private CalculFacture() {}

    /** Ventilation d'un montant TTC ; les trois montants ont le même signe (négatifs pour un avoir). */
    public record Ventilation(Millimes ttc, Millimes ht, Millimes tva) {}

    public static Ventilation depuisTtc(Millimes ttc, int tauxBp) {
        if (tauxBp < 0 || tauxBp > BASE) throw new IllegalArgumentException("taux de TVA hors de 0 à 10000 points de base");
        if (ttc.valeur() < 0) throw new IllegalArgumentException("montant TTC négatif");
        long diviseur = BASE + tauxBp;
        long ht = Math.addExact(Math.multiplyExact(ttc.valeur(), BASE), diviseur / 2) / diviseur;
        return new Ventilation(ttc, Millimes.de(ht), ttc.moins(Millimes.de(ht)));
    }

    public static Ventilation avoirDe(Ventilation origine) {
        return new Ventilation(origine.ttc().oppose(), origine.ht().oppose(), origine.tva().oppose());
    }
}
