package tn.kine.rendezvous.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import tn.kine.patient.ChampManquant;
import tn.kine.rendezvous.SurConflit;
import tn.kine.rendezvous.domain.StatutRendezVous;
import tn.kine.rendezvous.service.DemandeSerie;
import tn.kine.rendezvous.service.ModificationRendezVous;
import tn.kine.rendezvous.service.Occurrence;
import tn.kine.rendezvous.service.RendezVousVue;
import tn.kine.rendezvous.service.SerieCreeeVue;
import tn.kine.rendezvous.service.SimulationVue;
import tn.kine.utilisateur.service.PraticienResume;

/**
 * DTO de l'agenda (S3), en {@code record} : aucune entité n'est exposée. Contrat : openapi.yaml v0.5 (tag agenda). Les propriétés de S4
 * ({@code pecId}, {@code pec}, {@code horsAccord}, {@code confirmerHorsAccord}) n'existent pas encore ici. Les {@code toString()} ne
 * révèlent aucun nom de patient.
 */
public final class AgendaDtos {

    private AgendaDtos() {}

    @Schema(name = "SerieRequest")
    public record SerieRequest(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull UUID patientId,
            @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, description = "Utilisateur KINE actif du cabinet ; absent = résolu côté serveur (ADR-020)") UUID praticienId,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1", maximum = "30") @NotNull @Min(1) @Max(30) Integer nombre,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotEmpty List<DayOfWeek> joursSemaine,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string", example = "09:00", description = "Heure locale du cabinet") @NotNull LocalTime heureDebut,
            @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, minimum = "5", maximum = "480", description = "Absente : durée par défaut du cabinet") Integer dureeMinutes,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull LocalDate dateDebut) {
        DemandeSerie demande() {
            return new DemandeSerie(patientId, praticienId, nombre, joursSemaine, heureDebut, dureeMinutes, dateDebut);
        }

        @Override public String toString() { return "SerieRequest[patient " + patientId + "]"; }
    }

    /** Corps de POST /series : une SerieRequest plus {@code surConflit} (REFUSER par défaut). */
    @Schema(name = "CreerSerie")
    public record CreerSerie(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull UUID patientId,
            @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID praticienId,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1", maximum = "30") @NotNull @Min(1) @Max(30) Integer nombre,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotEmpty List<DayOfWeek> joursSemaine,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string", example = "09:00") @NotNull LocalTime heureDebut,
            @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, minimum = "5", maximum = "480") Integer dureeMinutes,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull LocalDate dateDebut,
            @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, defaultValue = "REFUSER") SurConflit surConflit) {
        DemandeSerie demande() {
            return new DemandeSerie(patientId, praticienId, nombre, joursSemaine, heureDebut, dureeMinutes, dateDebut);
        }

        SurConflit conflit() {
            return surConflit == null ? SurConflit.REFUSER : surConflit;
        }

        @Override public String toString() { return "CreerSerie[patient " + patientId + "]"; }
    }

    @Schema(name = "PraticienResume")
    public record PraticienResumeDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String nom,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String prenom) {
        static PraticienResumeDto de(PraticienResume p) {
            return p == null ? null : new PraticienResumeDto(p.id(), p.nom(), p.prenom());
        }

        @Override public String toString() { return "PraticienResumeDto[" + id + "]"; }
    }

    /** Même schéma que celui de la fiche patient (module patient) : un résumé, jamais de pièce ni d'affiliation. */
    @Schema(name = "PatientResume")
    public record PatientResumeDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String nom,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String prenom,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String telephone,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) LocalDate dateNaissance,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean consentementRecueilli,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<ChampManquant> champsManquants) {
        public static PatientResumeDto de(tn.kine.patient.service.PatientResume r) {
            return new PatientResumeDto(r.id(), r.nom(), r.prenom(), r.telephone(), r.dateNaissance(), r.consentementRecueilli(), r.champsManquants());
        }

        @Override public String toString() { return "PatientResumeDto[" + id + "]"; }
    }

    @Schema(name = "Occurrence")
    public record OccurrenceDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant debut,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant fin,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean conflit) {
        static OccurrenceDto de(Occurrence o) {
            return new OccurrenceDto(o.debut(), o.fin(), o.conflit());
        }
    }

    @Schema(name = "RendezVous")
    public record RendezVousDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID serieId,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) PatientResumeDto patient,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) PraticienResumeDto praticien,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant debut,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant fin,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Dérivée de fin moins début (jamais stockée)") int dureeMinutes,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) StatutRendezVous statut,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long version) {
        public static RendezVousDto de(RendezVousVue v) {
            return new RendezVousDto(v.id(), v.serieId(), PatientResumeDto.de(v.patient()), PraticienResumeDto.de(v.praticien()), v.debut(), v.fin(),
                    v.dureeMinutes(), v.statut(), v.version());
        }

        @Override public String toString() { return "RendezVousDto[" + id + "]"; }
    }

    @Schema(name = "SimulationSerie")
    public record SimulationSerieDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) PraticienResumeDto praticien,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Durée résolue qui serait appliquée") int dureeMinutes,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<OccurrenceDto> occurrences,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int nombreConflits) {
        static SimulationSerieDto de(SimulationVue v) {
            return new SimulationSerieDto(PraticienResumeDto.de(v.praticien()), v.dureeMinutes(),
                    v.occurrences().stream().map(OccurrenceDto::de).toList(), v.nombreConflits());
        }
    }

    @Schema(name = "SerieCreee")
    public record SerieCreeeDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID serieId,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int dureeMinutes,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<RendezVousDto> rendezVous,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<OccurrenceDto> datesSautees) {
        static SerieCreeeDto de(SerieCreeeVue v) {
            return new SerieCreeeDto(v.serieId(), v.dureeMinutes(), v.rendezVous().stream().map(RendezVousDto::de).toList(),
                    v.datesSautees().stream().map(OccurrenceDto::de).toList());
        }
    }

    @Schema(name = "ModifierRendezVous", description = "Au moins un champ parmi debut, dureeMinutes, praticienId.")
    public record ModifierRendezVous(
            @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) Instant debut,
            @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, minimum = "5", maximum = "480", description = "Durée de CE rendez-vous seulement") Integer dureeMinutes,
            @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID praticienId,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Long version) {
        ModificationRendezVous modification() {
            return new ModificationRendezVous(debut, dureeMinutes, praticienId, version);
        }
    }

    @Schema(name = "ChangerStatut")
    public record ChangerStatut(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull StatutRendezVous statut,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Long version) {}
}
