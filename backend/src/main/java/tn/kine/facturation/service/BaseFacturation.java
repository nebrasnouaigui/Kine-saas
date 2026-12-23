package tn.kine.facturation.service;

/** Base de la facture CNAM (ADR-029 point 1) : PART_CNAM est le défaut (hypothèse QO-42b) ; TOTAL n'est pas implémentée (dette D-70). */
public enum BaseFacturation {
    PART_CNAM, TOTAL
}
