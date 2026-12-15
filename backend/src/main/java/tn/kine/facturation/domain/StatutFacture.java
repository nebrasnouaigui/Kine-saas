package tn.kine.facturation.domain;

/** EMISE, ou ANNULEE quand un avoir l'annule (seul changement permis d'une facture émise). Un avoir est toujours EMISE. Valeurs de {@code ck_facture_statut}. */
public enum StatutFacture {
    EMISE, ANNULEE
}
