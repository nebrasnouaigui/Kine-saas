package tn.kine.facturation.domain;

/** Motif d'un avoir : LISTE FERMÉE (ADR-028), aucun texte libre donc aucune donnée personnelle. Valeurs du CHECK de {@code facture.motif_avoir}. */
public enum MotifAvoir {
    ERREUR_MONTANT, ERREUR_PATIENT, SEANCE_NON_REALISEE, REGULARISATION_CNAM, AUTRE
}
