package tn.kine.facturation.domain;

/** Statut de la créance (valeurs du CHECK de {@code encaissement.statut}) ; le solde dit si elle est payée. ABANDONNEE : la séance a quitté EFFECTUE sans paiement. */
public enum StatutEncaissement {
    OUVERTE, ABANDONNEE
}
