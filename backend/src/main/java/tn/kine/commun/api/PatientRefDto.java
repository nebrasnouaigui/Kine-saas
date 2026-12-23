package tn.kine.commun.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/**
 * Référence MINIMALE d'un patient dans l'agenda et dans les PEC (D-26, minimisation) : ni téléphone, ni date de naissance, ni champs manquants.
 * Un patient archivé ou indisponible garde nom et prénom VIDES. Partagé par les contrôleurs de {@code rendezvous} et de {@code priseencharge}.
 */
@Schema(name = "PatientRef")
public record PatientRefDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String nom,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String prenom,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean consentementRecueilli) {
    @Override public String toString() { return "PatientRefDto[" + id + "]"; }
}
