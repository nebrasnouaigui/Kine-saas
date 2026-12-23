package tn.kine.facturation.service;

/**
 * Document remis à un patient pour une séance encaissée (plan S6a 3.2, QO-49 provisoire) : FACTURE s'il paie tout (aucune PEC, ou séance hors accord),
 * sinon REÇU non fiscal pour sa part. Valeurs du contrat (schéma TypeDocument).
 */
public enum TypeDocument {
    FACTURE, RECU
}
