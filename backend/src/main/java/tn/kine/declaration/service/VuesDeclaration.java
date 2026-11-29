package tn.kine.declaration.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import tn.kine.declaration.domain.StatutDeclaration;

/**
 * Vues publiques du module déclaration (ADR-001 : aucune entité exposée). Montants en millimes entiers. Le nom du client est une donnée personnelle :
 * {@code toString()} ne le révèle jamais, ni aucun montant.
 */
public final class VuesDeclaration {

    private VuesDeclaration() {}

    /** Avertissement non bloquant d'une déclaration : le bureau n'est pas dans le référentiel (liste non officielle, ADR-026). */
    public enum AvertissementDeclaration { BUREAU_CNAM_INCONNU }

    /** Code DEC stocké (année, mois du cabinet, numéro de la suite annuelle) ; l'affichage {@code DEC/MM/AAAA/NNN} est calculé par {@link FormatCodeDeclaration}. */
    public record CodeVue(int annee, int mois, int numero) {}

    /** Totaux CALCULÉS d'une déclaration (somme des factures liées non retirées, jamais stockés). */
    public record ResumeVue(int nbFactures, long totalTtcMillimes, long totalHtMillimes, long totalTvaMillimes) {
        @Override public String toString() { return "ResumeVue[" + nbFactures + "]"; }
    }

    /** Une facture de la déclaration (nom copié sur la facture, jamais d'autre donnée du patient). */
    public record LigneVue(UUID factureId, String numeroAffiche, LocalDate dateEmission, String clientNom, UUID pecId, String pecCode, String bureauCnam, int nbSeances,
                           LocalDate datePremiereSeance, LocalDate dateDerniereSeance, Integer frequenceParSemaine, long totalTtcMillimes) {
        @Override public String toString() { return "LigneVue[" + factureId + "]"; }
    }

    /** Une facture à déclarer : sa ligne et son ancienneté (jours depuis la dernière séance, jour du cabinet) ; {@code autreBureau} est toujours faux (voir le contrat). */
    public record ADeclarerItemVue(LigneVue ligne, long ancienneteJours, boolean enAlerte, boolean autreBureau) {
        @Override public String toString() { return "ADeclarerItemVue[" + ligne.factureId() + "]"; }
    }

    /**
     * Les factures à déclarer. {@code modeEssai} : le cabinet n'a pas de confirmation écrite du comptable (aucune facture n'est déclarable) ; {@code nbEssaiIgnorees} : les
     * factures d'essai non proposées ; {@code tronque} : la liste est limitée ; {@code nbAutreBureau} : nul hors propositions d'un brouillon.
     */
    public record ADeclarerVue(int seuilJours, boolean modeEssai, long nbEssaiIgnorees, boolean tronque, Integer nbAutreBureau, List<ADeclarerItemVue> items) {}

    /** Les comptes de la pastille du menu : des nombres seuls. */
    public record ADeclarerResumeVue(int seuilJours, long nbADeclarer, long nbEnAlerte, boolean modeEssai) {}

    /** La déclaration complète : résumé calculé et lignes triées par numéro de facture. */
    public record DeclarationVue(UUID id, CodeVue code, String codeAffiche, StatutDeclaration statut, String bureauCnam, List<AvertissementDeclaration> avertissements,
                                 Instant creeeLe, String creeParNom, Instant confirmeeLe, LocalDate dateDepot, Instant termineeLe, ResumeVue resume,
                                 List<LigneVue> lignes) {
        @Override public String toString() { return "DeclarationVue[" + id + "]"; }
    }

    /** Une ligne de la liste des déclarations : nombre de factures et total TTC calculés. */
    public record DeclarationResumeVue(UUID id, CodeVue code, String codeAffiche, StatutDeclaration statut, String bureauCnam, Instant creeeLe, int nbFactures,
                                       long totalTtcMillimes) {
        @Override public String toString() { return "DeclarationResumeVue[" + id + "]"; }
    }

    /** Une page de déclarations : {@code totalElements} compte TOUTES les déclarations du filtre. */
    public record PageDeclarationsVue(List<DeclarationResumeVue> content, int page, int size, long totalElements) {}
}
