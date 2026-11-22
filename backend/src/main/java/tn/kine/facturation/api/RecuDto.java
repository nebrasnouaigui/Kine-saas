package tn.kine.facturation.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import tn.kine.facturation.domain.ModePaiement;
import tn.kine.facturation.domain.StatutRecu;
import tn.kine.facturation.service.VuesFacturation.RecuVue;

/**
 * Reçu à imprimer : document NON FISCAL d'un patient AVEC PEC (provisoire, QO-49). Le patient est un {@code PatientNom} (ni téléphone ni date de
 * naissance). {@code toString()} ne révèle ni nom ni montant.
 */
@Schema(name = "Recu")
public record RecuDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID encaissementId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID paiementId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int annee,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int numero,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "R-0001/2026") String numeroAffiche,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) StatutRecu statut,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) PatientNomDto patient,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant debutSeance,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long montantMillimes,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ModePaiement mode,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate datePaiement,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "recu.mention",
                description = "Clé i18n de la mention « ne tient pas lieu de facture ». PROVISOIRE (QO-49)") String mentionCle) {

    public static RecuDto de(RecuVue v) {
        return v == null ? null : new RecuDto(v.id(), v.encaissementId(), v.paiementId(), v.annee(), v.numero(), v.numeroAffiche(), v.statut(), PatientNomDto.de(v.patient()), v.debutSeance(),
                v.montantMillimes(), v.mode(), v.datePaiement(), v.mentionCle());
    }

    @Override public String toString() { return "RecuDto[" + id + "]"; }
}
