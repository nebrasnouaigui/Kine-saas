package tn.kine.facturation.service;

/** Pourquoi la facture CNAM d'une PEC ne peut pas être générée (aperçu ; codes 409 de la génération, lot 2). */
public enum RefusFacturation {
    PEC_NON_CONFIRMEE, PEC_VERROUILLEE, ACCORD_REQUIS, TARIF_PEC_MANQUANT, AUCUNE_SEANCE_FACTURABLE
}
