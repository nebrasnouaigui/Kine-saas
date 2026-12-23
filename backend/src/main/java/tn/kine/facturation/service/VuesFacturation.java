package tn.kine.facturation.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import tn.kine.facturation.domain.ModePaiement;
import tn.kine.facturation.domain.MotifAvoir;
import tn.kine.facturation.domain.StatutEncaissement;
import tn.kine.facturation.domain.StatutFacture;
import tn.kine.facturation.domain.StatutRecu;
import tn.kine.facturation.domain.TypeFacture;

/**
 * Vues publiques du module facturation (ADR-001 : aucune entité exposée). Montants en millimes entiers ({@code long}). Le nom du patient est une donnée
 * personnelle : {@code toString()} ne le révèle jamais.
 */
public final class VuesFacturation {

    private VuesFacturation() {}

    /** Patient minimal (D-26) : ni téléphone, ni date de naissance, ni adresse. Nom et prénom VIDES si le patient est archivé ou indisponible. */
    public record PatientNomVue(UUID id, String nom, String prenom) {
        @Override public String toString() { return "PatientNomVue[" + id + "]"; }
    }

    /** Une ligne de paiement ou d'annulation ; {@code recuId} est nul pour une annulation et pour un document FACTURE. */
    public record PaiementVue(UUID id, String type, long montantMillimes, ModePaiement mode, LocalDate datePaiement, UUID annulePaiementId, UUID recuId,
                              Instant createdAt) {
        @Override public String toString() { return "PaiementVue[" + id + "]"; }
    }

    /** Référence d'une facture ou d'un avoir (null tant qu'aucune facture active n'existe pour l'encaissement). */
    public record FactureRefVue(UUID id, String numeroAffiche, String statut, String type, boolean essai, DeclarationDeFacture.RefDeclaration declaration) {
        /** Sans déclaration (facture de séance, ou facture CNAM hors de toute déclaration). */
        public FactureRefVue(UUID id, String numeroAffiche, String statut, String type, boolean essai) {
            this(id, numeroAffiche, statut, type, essai, null);
        }

        /** La même référence avec la déclaration ACTIVE qui contient la facture (S7a, additif) ; nulle si la facture n'est dans aucune déclaration. */
        public FactureRefVue avecDeclaration(DeclarationDeFacture.RefDeclaration declaration) {
            return new FactureRefVue(id, numeroAffiche, statut, type, essai, declaration);
        }
    }

    public record EncaissementVue(UUID id, long version, UUID rendezVousId, PatientNomVue patient, UUID pecId, boolean horsAccord, Instant debutSeance,
                                  long tarifTotalMillimes, long partCnamMillimes, long resteAChargeMillimes, long totalPayeMillimes, long soldeMillimes,
                                  StatutEncaissement statut, TypeDocument typeDocument, List<PaiementVue> paiements, FactureRefVue facture,
                                  FactureRefVue factureCnam, Regularisation regularisation, List<AvertissementEncaissement> avertissements) {
        @Override public String toString() { return "EncaissementVue[" + id + "]"; }
    }

    /** Résultat de l'ouverture : {@code cree} vaut vrai pour une création ou une réouverture (201), faux pour une créance déjà ouverte (200). */
    public record ResultatOuverture(EncaissementVue encaissement, boolean cree) {}

    /**
     * Facture OU avoir à imprimer : INSTANTANÉ figé à l'émission. Le nom du client, l'identification de l'émetteur et les montants ne figurent jamais dans
     * {@code toString()}. {@code totalTtcMillimes} est négatif pour un avoir.
     */
    public record FactureVue(UUID id, TypeFacture type, boolean essai, int annee, int numero, String numeroAffiche, StatutFacture statut, LocalDate dateEmission,
                             LocalDate datePrestation, UUID encaissementId, UUID patientId, UUID factureOrigineId, MotifAvoir motifAvoir, int tauxTvaBp,
                             long totalTtcMillimes, long totalHtMillimes, long totalTvaMillimes, String clientNom, String emetteurNom,
                             String emetteurIdentifiantFiscal, String emetteurAdresse) {
        @Override public String toString() { return "FactureVue[" + id + "]"; }
    }

    /** Résultat d'une émission : {@code cree} vaut vrai pour la première émission (201), faux pour la facture déjà émise (200, aucun numéro consommé). */
    public record ResultatEmission(FactureVue facture, boolean cree) {}

    /** Reçu à imprimer (patient AVEC PEC) : non fiscal, provisoire (QO-49). Le nom du patient ne figure jamais dans {@code toString()}. */
    public record RecuVue(UUID id, UUID encaissementId, UUID paiementId, int annee, int numero, String numeroAffiche, StatutRecu statut, PatientNomVue patient, Instant debutSeance,
                          long montantMillimes, ModePaiement mode, LocalDate datePaiement, String mentionCle) {
        @Override public String toString() { return "RecuVue[" + id + "]"; }
    }

    /** Résultat d'un paiement ou d'une annulation : l'écriture, le reçu (le cas échéant), la facture émise au solde nul (le cas échéant), la créance à jour. */
    public record PaiementEmisVue(PaiementVue paiement, RecuVue recu, FactureVue facture, EncaissementVue encaissement) {
        @Override public String toString() { return "PaiementEmisVue[" + paiement.id() + "]"; }
    }

    /** Une ligne de la caisse : le paiement ou l'annulation et le patient (nom vide si la fiche est archivée : la caisse doit rester complète). */
    public record LigneCaisseVue(PaiementVue paiement, UUID encaissementId, PatientNomVue patient) {
        @Override public String toString() { return "LigneCaisseVue[" + paiement.id() + "]"; }
    }

    /** Caisse d'un jour du cabinet : totaux NETS par mode (un paiement compte en positif, une annulation en négatif) et général, en millimes. */
    public record CaisseVue(java.time.LocalDate date, long especesMillimes, long chequeMillimes, long virementMillimes, long totalGeneralMillimes,
                            List<LigneCaisseVue> lignes) {
        @Override public String toString() { return "CaisseVue[" + date + "]"; }
    }

    /** Une page de créances (impayés) : {@code totalElements} compte TOUTES les créances du filtre, pas seulement la page. */
    public record PageEncaissementsVue(List<EncaissementVue> content, int page, int size, long totalElements) {}

    /** Solde d'un patient : montant non payé, impayés, séances EFFECTUE sans créance ouverte (montant inconnu) et créances dont la part CNAM est à régulariser. */
    public record SoldePatientVue(long totalNonPayeMillimes, int encaissementsImpayes, int seancesAEncaisser, int encaissementsARegulariser) {
        @Override public String toString() { return "SoldePatientVue"; }
    }
}
