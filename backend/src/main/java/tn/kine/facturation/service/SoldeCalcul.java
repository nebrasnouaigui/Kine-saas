package tn.kine.facturation.service;

import tn.kine.commun.montant.Millimes;

/**
 * Solde d'une créance (ADR-025), calcul PUR : le reste à charge, moins les PAIEMENTS, plus les ANNULATIONS (une annulation est une écriture inverse). Jamais
 * stocké : toujours recalculé depuis les lignes de {@code paiement_patient}.
 */
public final class SoldeCalcul {

    private SoldeCalcul() {}

    /** Total payé net : les paiements moins les annulations. */
    public static Millimes totalPaye(Millimes paiements, Millimes annulations) {
        return paiements.moins(annulations);
    }

    public static Millimes solde(Millimes resteACharge, Millimes paiements, Millimes annulations) {
        return resteACharge.moins(totalPaye(paiements, annulations));
    }
}
