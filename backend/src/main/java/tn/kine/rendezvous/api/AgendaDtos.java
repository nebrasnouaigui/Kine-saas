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
import tn.kine.commun.api.PatientRefDto;
import tn.kine.commun.api.PraticienResumeDto;
import tn.kine.rendezvous.SurConflit;
import tn.kine.rendezvous.domain.StatutRendezVous;
import tn.kine.rendezvous.service.DemandeSerie;
import tn.kine.rendezvous.service.EncaissementResume;
import tn.kine.rendezvous.service.JourFerieSaute;
import tn.kine.rendezvous.service.ModificationRendezVous;
import tn.kine.rendezvous.service.Occurrence;
import tn.kine.rendezvous.service.ResumePec;
import tn.kine.rendezvous.service.SerieResumeVue;
import tn.kine.rendezvous.service.RendezVousVue;
import tn.kine.rendezvous.service.SerieCreeeVue;
import tn.kine.rendezvous.service.SimulationVue;

/**
 * DTO de l'agenda (S3), en {@code record} : aucune entité n'est exposée. Contrat : openapi.yaml v0.5 (tag agenda). S4 : {@code pecId}, {@code pec}, {@code horsAccord},
 * {@code confirmerHorsAccord}, {@code PatientRef} (D-26). Les {@code toString()} ne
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
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull LocalDate dateDebut,
            @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, description = "PEC du même patient (facultatif) ; ignorée par la simulation") UUID pecId,
            @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, defaultValue = "true", description = "Faux = les jours fériés du cabinet sont ignorés pour cette série ; un rendez-vous isolé est une série de 1. Absent = vrai.") Boolean sauterJoursFeries) {
        DemandeSerie demande() {
            return new DemandeSerie(patientId, praticienId, nombre, joursSemaine, heureDebut, dureeMinutes, dateDebut, pecId, sauterJoursFeries == null || sauterJoursFeries);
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
            @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID pecId,
            @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, defaultValue = "true", description = "Faux = les jours fériés du cabinet sont ignorés pour cette série. Absent = vrai.") Boolean sauterJoursFeries,
            @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, defaultValue = "REFUSER") SurConflit surConflit) {
        DemandeSerie demande() {
            return new DemandeSerie(patientId, praticienId, nombre, joursSemaine, heureDebut, dureeMinutes, dateDebut, pecId, sauterJoursFeries == null || sauterJoursFeries);
        }

        SurConflit conflit() {
            return surConflit == null ? SurConflit.REFUSER : surConflit;
        }

        @Override public String toString() { return "CreerSerie[patient " + patientId + "]"; }
    }

    static PraticienResumeDto versPraticienDto(tn.kine.utilisateur.service.PraticienResume p) {
        return p == null ? null : new PraticienResumeDto(p.id(), p.nom(), p.prenom());
    }

    static PatientRefDto ref(tn.kine.patient.service.PatientResume r) {
        return new PatientRefDto(r.id(), r.nom(), r.prenom(), r.consentementRecueilli());
    }

    @Schema(name = "ResumePec")
    public record ResumePecDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String code,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String statutAccord,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) Integer restantes,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean alerte) {
        static ResumePecDto de(ResumePec r) {
            return r == null ? null : new ResumePecDto(r.id(), r.code(), r.statutAccord(), r.restantes(), r.alerte());
        }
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

    @Schema(name = "EncaissementSeance", description = "État de paiement d'une séance (D-120) : statut et solde restant, rien d'autre")
    public record EncaissementSeanceDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "AUCUN : rien encaissé ; PARTIEL : une part encaissée ; SOLDE : plus rien à encaisser") EncaissementResume.Statut statut,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Solde restant en millimes entiers, jamais négatif", example = "16500") long soldeMillimes) {
        static EncaissementSeanceDto de(EncaissementResume e) {
            return e == null ? null : new EncaissementSeanceDto(e.statut(), e.soldeMillimes());
        }
    }

    @Schema(name = "RendezVous")
    public record RendezVousDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID serieId,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) PatientRefDto patient,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) PraticienResumeDto praticien,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant debut,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant fin,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Dérivée de fin moins début (jamais stockée)") int dureeMinutes,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) StatutRendezVous statut,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) ResumePecDto pec,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Séance EFFECTUE marquée hors accord après confirmation") boolean horsAccord,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long version,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, description = "Absent sans créance ouverte (séance non effectuée ou pas encore encaissable)") EncaissementSeanceDto encaissement) {
        public static RendezVousDto de(RendezVousVue v) {
            return new RendezVousDto(v.id(), v.serieId(), ref(v.patient()), versPraticienDto(v.praticien()), v.debut(), v.fin(),
                    v.dureeMinutes(), v.statut(), ResumePecDto.de(v.pec()), v.horsAccord(), v.version(), EncaissementSeanceDto.de(v.encaissement()));
        }

        @Override public String toString() { return "RendezVousDto[" + id + "]"; }
    }

    @Schema(name = "JourFerieSaute")
    public record JourFerieSauteDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-12-09") LocalDate jour,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String libelle) {
        static JourFerieSauteDto de(JourFerieSaute j) {
            return new JourFerieSauteDto(j.jour(), j.libelle());
        }
    }

    @Schema(name = "SimulationSerie")
    public record SimulationSerieDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) PraticienResumeDto praticien,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Durée résolue qui serait appliquée") int dureeMinutes,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<OccurrenceDto> occurrences,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int nombreConflits,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Jours fériés du cabinet sautés (vide si aucun) ; jamais comptés comme conflits") List<JourFerieSauteDto> joursFeriesSautes) {
        static SimulationSerieDto de(SimulationVue v) {
            return new SimulationSerieDto(versPraticienDto(v.praticien()), v.dureeMinutes(),
                    v.occurrences().stream().map(OccurrenceDto::de).toList(), v.nombreConflits(),
                    v.joursFeriesSautes().stream().map(JourFerieSauteDto::de).toList());
        }
    }

    @Schema(name = "SerieCreee")
    public record SerieCreeeDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID serieId,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int dureeMinutes,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<RendezVousDto> rendezVous,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Conflits sautés seulement (SAUTER)") List<OccurrenceDto> datesSautees,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Jours fériés du cabinet sautés (vide si aucun)") List<JourFerieSauteDto> joursFeriesSautes) {
        static SerieCreeeDto de(SerieCreeeVue v) {
            return new SerieCreeeDto(v.serieId(), v.dureeMinutes(), v.rendezVous().stream().map(RendezVousDto::de).toList(),
                    v.datesSautees().stream().map(OccurrenceDto::de).toList(), v.joursFeriesSautes().stream().map(JourFerieSauteDto::de).toList());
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
            @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, defaultValue = "false") Boolean confirmerHorsAccord,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Long version) {
        public boolean confirmer() {
            return Boolean.TRUE.equals(confirmerHorsAccord);
        }
    }

    @Schema(name = "RattacherRendezVous")
    public record RattacherRendezVous(
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, description = "Nul = détacher (remet horsAccord à faux)") UUID pecId,
            @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, defaultValue = "false") Boolean confirmerHorsAccord,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Long version) {
        public boolean confirmer() {
            return Boolean.TRUE.equals(confirmerHorsAccord);
        }
    }

    @Schema(name = "SerieResume")
    public record SerieResumeDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) PraticienResumeDto praticien,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int nombre,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int dureeMinutes,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate dateDebut,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID pecId,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int nbRendezVous,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int nbEffectues,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int nbSansPec) {
        static SerieResumeDto de(SerieResumeVue v) {
            return new SerieResumeDto(v.id(), versPraticienDto(v.praticien()), v.nombre(), v.dureeMinutes(), v.dateDebut(), v.pecId(),
                    v.nbRendezVous(), v.nbEffectues(), v.nbSansPec());
        }
    }
}
