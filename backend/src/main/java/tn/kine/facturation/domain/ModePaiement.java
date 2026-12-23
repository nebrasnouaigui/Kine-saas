package tn.kine.facturation.domain;

/** Modes de paiement : liste FIXE (S6a-11). Valeurs du contrat (schéma ModePaiement) et du CHECK de {@code paiement_patient.mode} (tranche T4). */
public enum ModePaiement {
    ESPECES, CHEQUE, VIREMENT
}
