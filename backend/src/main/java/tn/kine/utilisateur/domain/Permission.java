package tn.kine.utilisateur.domain;

/** Permissions nommées (ADR-005). Les endpoints se protègent par permission, jamais par nom de rôle. */
public enum Permission {
    UTILISATEUR_GERER,
    AUDIT_LIRE,
    PATIENT_LIRE,
    PATIENT_ECRIRE,
    CONSENTEMENT_ECRIRE,
    AGENDA_LIRE,
    AGENDA_ECRIRE,
    PRISE_EN_CHARGE_LIRE,
    PRISE_EN_CHARGE_ECRIRE,
    CLINIQUE_LIRE,
    CLINIQUE_ECRIRE,
    ENCAISSER,
    BORDEREAU_GERER,
    /** Paramètres du cabinet (S3, ADR-005 amendement v0.3) : KINE seulement. */
    CABINET_PARAMETRER,
    /** Annuler un paiement, émettre un avoir, corriger un encaissement (S6a, ADR-005 v0.4) : KINE seulement. ENCAISSER (KINE et SECRETAIRE) couvre le reste. */
    ENCAISSEMENT_ANNULER
}
