package tn.kine.facturation.service;

/** Pourquoi une séance EFFECTUE d'une PEC n'est pas sur la facture CNAM (ADR-029 point 3). */
public enum RaisonNonFacturable {
    HORS_ACCORD, AU_DELA_ACCORD, ENCAISSEE_HORS_CNAM
}
