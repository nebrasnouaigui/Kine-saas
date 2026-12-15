package tn.kine.facturation.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import tn.kine.facturation.api.EncaissementController.FactureRefDto;
import tn.kine.facturation.service.BaseFacturation;
import tn.kine.facturation.service.RaisonNonFacturable;
import tn.kine.facturation.service.RefusFacturation;
import tn.kine.facturation.service.SignalFacturation;
import tn.kine.facturation.service.VuesFacturePec.FacturationPecVue;
import tn.kine.facturation.service.VuesFacturePec.LigneFacturePecVue;
import tn.kine.facturation.service.VuesFacturePec.SeanceNonFacturableVue;

/**
 * Aperçu de facturation d'une PEC (S6b T2, contrat 0.9.0) : rien n'est écrit. Montants en millimes ({@code long}). Minimisation : ni téléphone, ni date de
 * naissance, ni affiliation, ni nom d'assuré. {@code toString()} ne révèle rien.
 */
@Schema(name = "FacturationPec")
public record FacturationPecDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID pecId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) PatientNomDto patient,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "13/2026/0001") String pecCode,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String praticienNom,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) BaseFacturation base,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Vrai tant que le comptable n'a pas confirme : la facture generee serait un document d'essai (E-0001/2026)") boolean essai,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, description = "Tarif CNAM par séance de la PEC ; nul s'il n'est pas renseigné") Long tarifCnamMillimes,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean generable,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, description = "Renseigné quand generable est faux") RefusFacturation refus,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, description = "Facture CNAM active de la PEC (lot 2) ; nul sinon") FactureRefDto factureActive,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<LigneFacturePecDto> seancesFacturables,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<SeanceNonFacturableDto> seancesNonFacturables,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalTtcMillimes,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalHtMillimes,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalTvaMillimes,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Taux COURANT du cabinet en points de base (indicatif)") int tauxTvaBp,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int faites,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int planifiees,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, description = "Séances autorisées restantes (nul tant que l'accord est EN_ATTENTE)") Integer restantes,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<SignalFacturation> signaux) {

    @Schema(name = "LigneFacturePec")
    public record LigneFacturePecDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID rendezVousId,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Jour local du cabinet") LocalDate dateSeance,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long montantTtcMillimes) {
        static LigneFacturePecDto de(LigneFacturePecVue v) {
            return new LigneFacturePecDto(v.rendezVousId(), v.dateSeance(), v.montantTtcMillimes());
        }
    }

    @Schema(name = "SeanceNonFacturable")
    public record SeanceNonFacturableDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID rendezVousId,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Jour local du cabinet") LocalDate dateSeance,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) RaisonNonFacturable raison) {
        static SeanceNonFacturableDto de(SeanceNonFacturableVue v) {
            return new SeanceNonFacturableDto(v.rendezVousId(), v.dateSeance(), v.raison());
        }
    }

    static FacturationPecDto de(FacturationPecVue v) {
        return new FacturationPecDto(v.pecId(), PatientNomDto.de(v.patient()), v.pecCode(), v.praticienNom(), v.base(), v.essai(), v.tarifCnamMillimes(), v.generable(),
                v.refus(), FactureRefDto.de(v.factureActive()), v.seancesFacturables().stream().map(LigneFacturePecDto::de).toList(),
                v.seancesNonFacturables().stream().map(SeanceNonFacturableDto::de).toList(), v.totalTtcMillimes(), v.totalHtMillimes(), v.totalTvaMillimes(),
                v.tauxTvaBp(), v.faites(), v.planifiees(), v.restantes(), v.signaux());
    }

    @Override public String toString() { return "FacturationPecDto[" + pecId + "]"; }
}
