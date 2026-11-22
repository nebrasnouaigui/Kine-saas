package tn.kine.facturation.service;

/** Avertissements non bloquants d'un encaissement (valeurs du contrat). Calculés à la lecture, jamais stockés. */
public enum AvertissementEncaissement {
    /** La PEC de la séance n'a pas de tarif CNAM : part 0, document REÇU (on ne facture jamais « tout » au patient par défaut d'information). */
    TARIF_PEC_MANQUANT,
    /** La PEC de la séance a changé depuis l'ouverture : la part CNAM figée est à régulariser. */
    PART_CNAM_A_REGULARISER
}
