package tn.kine.declaration.domain;

/**
 * Statut d'une déclaration CNAM (plan S7a 4). Les valeurs sont celles du CHECK {@code ck_declaration_statut} de V8. Le lot 1 n'atteint que BROUILLON ; CONFIRMEE, DEPOSEE et
 * TERMINEE sont posés par le lot 2 (confirmation, dépôt, clôture) et déjà acceptés par la base.
 */
public enum StatutDeclaration {
    BROUILLON, CONFIRMEE, DEPOSEE, TERMINEE
}
