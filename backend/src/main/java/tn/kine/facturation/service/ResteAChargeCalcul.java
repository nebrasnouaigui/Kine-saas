package tn.kine.facturation.service;

import tn.kine.commun.montant.Millimes;

/** Reste à charge du patient (ADR-025) : le tarif total moins la part CNAM, jamais négatif (un tarif inférieur ou égal à la part ne laisse rien à payer). */
public final class ResteAChargeCalcul {

    private ResteAChargeCalcul() {}

    public static Millimes reste(Millimes total, Millimes partCnam) {
        return total.moins(partCnam).max(Millimes.ZERO);
    }
}
