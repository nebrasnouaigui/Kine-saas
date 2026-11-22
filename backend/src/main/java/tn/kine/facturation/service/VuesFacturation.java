package tn.kine.facturation.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import tn.kine.facturation.domain.ModePaiement;
import tn.kine.facturation.domain.MotifAvoir;
import tn.kine.facturation.domain.StatutEncaissement;
import tn.kine.facturation.domain.StatutFacture;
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

    /** Une ligne de paiement ou d'annulation (tranche T4 : la liste est vide tant que les paiements ne sont pas livrés). */
    public record PaiementVue(UUID id, String type, long montantMillimes, ModePaiement mode, LocalDate datePaiement, UUID annulePaiementId, UUID recuId,
                              Instant createdAt) {}

    /** Référence d'une facture ou d'un avoir (null tant qu'aucune facture active n'existe pour l'encaissement). */
    public record FactureRefVue(UUID id, String numeroAffiche, String statut, String type, boolean essai) {}

    public record EncaissementVue(UUID id, long version, UUID rendezVousId, PatientNomVue patient, UUID pecId, boolean horsAccord, Instant debutSeance,
                                  long tarifTotalMillimes, long partCnamMillimes, long resteAChargeMillimes, long totalPayeMillimes, long soldeMillimes,
                                  StatutEncaissement statut, TypeDocument typeDocument, List<PaiementVue> paiements, FactureRefVue facture,
                                  Regularisation regularisation, List<AvertissementEncaissement> avertissements) {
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
}
