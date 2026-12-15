package tn.kine.facturation.domain;

/** Nature d'une ligne de {@code facture} : FACTURE, ou AVOIR (annulation, montants négatifs). Valeurs du CHECK {@code ck_facture_type}. */
public enum TypeFacture {
    FACTURE, AVOIR
}
