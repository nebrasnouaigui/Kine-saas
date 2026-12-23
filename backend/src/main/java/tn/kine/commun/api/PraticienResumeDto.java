package tn.kine.commun.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/** Résumé public d un praticien (schéma PraticienResume), partagé par les contrôleurs de rendezvous et de priseencharge : jamais d e-mail ni de haché. */
@Schema(name = "PraticienResume")
public record PraticienResumeDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String nom,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String prenom) {
    @Override public String toString() { return "PraticienResumeDto[" + id + "]"; }
}
