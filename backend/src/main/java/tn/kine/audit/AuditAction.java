package tn.kine.audit;

/** Catalogue des actions auditées (ADR-006 et contrat openapi.yaml). Vocabulaire public du module audit. */
public enum AuditAction {
    LOGIN, LOGIN_ECHEC, LOGOUT, COMPTE_VERROUILLE, CREATE_UTILISATEUR, UPDATE_UTILISATEUR, READ_AUDIT,
    CREATE_PATIENT, READ_PATIENT, UPDATE_PATIENT, SEARCH_PATIENT, CREATE_CONSENTEMENT, UPDATE_CONSENTEMENT,
    CREATE_SERIE, LIST_RDV, UPDATE_RDV
}
