package tn.kine.facturation.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;
import tn.kine.facturation.service.VuesFacturePec.MemoireVue;

/**
 * Mémoire de séances d'une PEC (S6b T1, contrat 0.9.0) : minimisation (D-26), ni téléphone, ni date de naissance, ni affiliation, ni nom d'assuré.
 * {@code toString()} ne révèle rien.
 */
@Schema(name = "MemoireSeances")
public record MemoireSeancesDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) PatientNomDto patient,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "13/2026/0001") String pecCode,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String praticienNom,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String cabinetNom,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Jour du cabinet à la demande") LocalDate dateEdition,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<LocalDate> seances,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int nbSeances,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) LocalDate premiereSeance,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) LocalDate derniereSeance,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, description = "Fréquence PRESCRITE de la PEC (1 à 7)") Integer frequenceParSemaine,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Séances EFFECTUE hors accord non listées (information d'écran)") int nbHorsAccordNonInclues) {

    public static MemoireSeancesDto de(MemoireVue v) {
        return new MemoireSeancesDto(PatientNomDto.de(v.patient()), v.pecCode(), v.praticienNom(), v.cabinetNom(), v.dateEdition(), v.seances(), v.nbSeances(),
                v.premiereSeance(), v.derniereSeance(), v.frequenceParSemaine(), v.nbHorsAccordNonInclues());
    }

    @Override public String toString() { return "MemoireSeancesDto[" + nbSeances + "]"; }
}
