package tn.kine.facturation.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import tn.kine.facturation.api.FacturationPecDto.LigneFacturePecDto;
import tn.kine.facturation.domain.MotifAvoir;
import tn.kine.facturation.domain.StatutFacture;
import tn.kine.facturation.domain.TypeFacture;
import tn.kine.facturation.service.BaseFacturation;
import tn.kine.facturation.service.VuesFacturePec.FacturePecVue;

/**
 * Facture CNAM OU avoir à imprimer (S6b T3, contrat 0.9.0) : INSTANTANÉ figé à l'émission, comme {@code Facture}. {@code lignes} est vide pour un AVOIR ; les
 * montants sont négatifs pour un avoir. Minimisation : ni téléphone, ni date de naissance, ni adresse du patient, ni affiliation, ni nom d'assuré.
 * {@code toString()} ne révèle ni client, ni praticien, ni émetteur, ni montant.
 */
@Schema(name = "FacturePec")
public record FacturePecDto(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) TypeFacture type,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean essai,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int annee,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int numero,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "E-0001/2026") String numeroAffiche,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) StatutFacture statut,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate dateEmission,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID pecId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String pecCode,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID patientId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Nom et prénom du patient à l'émission (copie ; document légal)") String clientNom,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Praticien responsable de la PEC à l'émission") String praticienNom,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) BaseFacturation base,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int nbSeances,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate datePremiereSeance,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate dateDerniereSeance,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int tauxTvaBp,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Négatif pour un avoir") long totalTtcMillimes,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalHtMillimes,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalTvaMillimes,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<LigneFacturePecDto> lignes,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String emetteurNom,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String emetteurIdentifiantFiscal,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String emetteurAdresse,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID factureOrigineId,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String factureOrigineNumeroAffiche,
        @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) MotifAvoir motifAvoir) {

    @Schema(name = "GenererFacturePecRequest", description = "Valeurs de l'aperçu ; ignorées si la facture existe déjà. Un écart avec le calcul courant donne 409 LISTE_SEANCES_CHANGEE.")
    public record GenererFacturePecRequest(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1", maximum = "200") @NotNull @Min(1) @Max(200) Integer nbSeances,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1") @NotNull @Min(1) Long totalTtcMillimes) {
        @Override public String toString() { return "GenererFacturePecRequest"; }
    }

    public static FacturePecDto de(FacturePecVue v) {
        return new FacturePecDto(v.id(), v.type(), v.essai(), v.annee(), v.numero(), v.numeroAffiche(), v.statut(), v.dateEmission(), v.pecId(), v.pecCode(),
                v.patientId(), v.clientNom(), v.praticienNom(), v.base(), v.nbSeances(), v.datePremiereSeance(), v.dateDerniereSeance(), v.tauxTvaBp(),
                v.totalTtcMillimes(), v.totalHtMillimes(), v.totalTvaMillimes(),
                v.lignes().stream().map(l -> new LigneFacturePecDto(l.rendezVousId(), l.dateSeance(), l.montantTtcMillimes())).toList(), v.emetteurNom(),
                v.emetteurIdentifiantFiscal(), v.emetteurAdresse(), v.factureOrigineId(), v.factureOrigineNumeroAffiche(), v.motifAvoir());
    }

    @Override public String toString() { return "FacturePecDto[" + id + "]"; }
}
