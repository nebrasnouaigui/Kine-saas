package tn.kine.facturation.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;
import tn.kine.facturation.service.VuesFacturation.PatientNomVue;

/**
 * Patient minimal des écrans d'encaissement et des factures (D-26, minimisation) : ni téléphone, ni date de naissance, ni adresse, ni pièce, ni
 * affiliation. Nom et prénom vides si le patient est archivé ou indisponible. {@code toString()} ne révèle pas le nom.
 */
@Schema(name = "PatientNom")
public record PatientNomDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String nom,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String prenom) {

    public static PatientNomDto de(PatientNomVue v) {
        return new PatientNomDto(v.id(), v.nom(), v.prenom());
    }

    @Override public String toString() { return "PatientNomDto[" + id + "]"; }
}
