package tn.kine.commun.numerotation;

/**
 * Suites de numéros (ADR-016, ADR-028). FACTURE_ESSAI numérote les factures du MODE ESSAI : la suite FACTURE n'est alors jamais touchée, donc la
 * première facture réelle est le numéro 1 de l'année. L'avoir n'a pas de suite propre : il partage celle de sa facture (PorteeNumerotation.suiteAvoir).
 * Les valeurs sont celles du CHECK de {@code compteur_numerotation}.
 */
public enum TypeNumero {
    FACTURE, FACTURE_ESSAI, RECU, DECLARATION
}
