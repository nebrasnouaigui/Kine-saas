package tn.kine.rendezvous.service;

/**
 * État de paiement d'une séance pour l'agenda (D-120) : le statut (AUCUN, PARTIEL, SOLDE) et le solde restant en millimes entiers, RIEN d'autre (ni
 * patient, ni mode, ni détail de paiement).
 */
public record EncaissementResume(Statut statut, long soldeMillimes) {

    /** AUCUN : rien d'encaissé net ; PARTIEL : une part encaissée, solde restant ; SOLDE : plus rien à encaisser. */
    public enum Statut { AUCUN, PARTIEL, SOLDE }
}
