package tn.kine.declaration.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Alerte « à déclarer » (plan S7a 5.2, hypothèse H7a-9 À CONFIRMER) : l'ancienneté d'une facture est le nombre de jours entre la dernière séance qu'elle couvre et le jour
 * du cabinet ; elle est « en alerte » quand elle dépasse STRICTEMENT le seuil du cabinet (plus de N jours). Aucune échéance légale n'est affichée ni calculée (QO-28).
 * Fonctions pures. La requête de comptage de {@code FactureRepository} applique le même sens (« dernière séance avant le jour moins le seuil ») : un test les compare.
 */
public final class AlerteADeclarer {

    private AlerteADeclarer() {}

    /** Négatif si la dernière séance est dans le futur. */
    public static long ancienneteJours(LocalDate derniereSeance, LocalDate jourCabinet) {
        return ChronoUnit.DAYS.between(derniereSeance, jourCabinet);
    }

    public static boolean enAlerte(long ancienneteJours, int seuilJours) {
        return ancienneteJours > seuilJours;
    }
}
