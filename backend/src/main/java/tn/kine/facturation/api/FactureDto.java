package tn.kine.facturation.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.UUID;
import tn.kine.facturation.domain.MotifAvoir;
import tn.kine.facturation.domain.StatutFacture;
import tn.kine.facturation.domain.TypeFacture;
import tn.kine.facturation.service.VuesFacturation.FactureVue;

/**
 * Facture OU avoir à imprimer : INSTANTANÉ figé à l'émission (taux de TVA, montants, nom du client, identification de l'émetteur). Un avoir porte les
 * montants de la facture d'origine en NÉGATIF. {@code essai} vrai : document d'essai, sans valeur (le front affiche le filigrane). Ni téléphone, ni date de
 * naissance, ni adresse du patient. {@code toString()} ne révèle ni client, ni émetteur, ni montant.
 */
@Schema(name = "Facture")
public record FactureDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) TypeFacture type,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean essai,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int annee,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int numero,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "E-0001/2026", description = "0001/2026 ; essai E-0001/2026") String numeroAffiche,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) StatutFacture statut,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Jour du cabinet ; l'année du numéro en est l'année") LocalDate dateEmission,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Jour local de la séance") LocalDate datePrestation,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID encaissementId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID patientId,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, description = "Renseigné pour un avoir") UUID factureOrigineId,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, description = "Renseigné pour un avoir") MotifAvoir motifAvoir,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Taux de TVA mémorisé à l'émission (points de base)") int tauxTvaBp,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Négatif pour un avoir") long totalTtcMillimes,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalHtMillimes,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalTvaMillimes,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Nom et prénom du patient à l'émission (copie ; document légal)") String clientNom,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String emetteurNom,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String emetteurIdentifiantFiscal,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String emetteurAdresse) {

    public static FactureDto de(FactureVue v) {
        return new FactureDto(v.id(), v.type(), v.essai(), v.annee(), v.numero(), v.numeroAffiche(), v.statut(), v.dateEmission(), v.datePrestation(),
                v.encaissementId(), v.patientId(), v.factureOrigineId(), v.motifAvoir(), v.tauxTvaBp(), v.totalTtcMillimes(), v.totalHtMillimes(),
                v.totalTvaMillimes(), v.clientNom(), v.emetteurNom(), v.emetteurIdentifiantFiscal(), v.emetteurAdresse());
    }

    @Override public String toString() { return "FactureDto[" + id + "]"; }
}
