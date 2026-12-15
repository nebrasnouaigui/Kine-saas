package tn.kine.declaration.service;

import java.util.List;
import tn.kine.declaration.service.VuesDeclaration.ResumeVue;

/**
 * Totaux d'une déclaration (ADR-031 point 5, QO-66, hypothèse H7a-5 À CONFIRMER par le comptable) : la SOMME des TTC, des HT et des TVA des factures liées, en millimes
 * entiers. Aucun recalcul global : la TVA de la déclaration est la somme des TVA des factures, donc le total de l'écran est égal à la somme des documents imprimés. HT + TVA
 * = TTC par construction (chaque facture le vérifie en base). Si le comptable répond « recalcul sur le total », seule cette classe change (l'écart d'un millime avec les
 * factures devient alors visible : à décider avec lui). Fonction pure, sans état.
 */
public final class TotauxDeclaration {

    private TotauxDeclaration() {}

    /** Les trois montants d'une facture, en millimes. */
    public record Montants(long ttcMillimes, long htMillimes, long tvaMillimes) {}

    public static ResumeVue somme(List<Montants> factures) {
        long ttc = 0;
        long ht = 0;
        long tva = 0;
        for (Montants m : factures) {
            ttc = Math.addExact(ttc, m.ttcMillimes());
            ht = Math.addExact(ht, m.htMillimes());
            tva = Math.addExact(tva, m.tvaMillimes());
        }
        return new ResumeVue(factures.size(), ttc, ht, tva);
    }
}
