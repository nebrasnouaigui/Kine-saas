package tn.kine.priseencharge.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.kine.commun.api.PatientRefDto;
import tn.kine.commun.api.PraticienResumeDto;
import tn.kine.priseencharge.domain.AvertissementPec;
import tn.kine.priseencharge.domain.DecisionAccord;
import tn.kine.priseencharge.domain.QualitePec;
import tn.kine.priseencharge.domain.StatutAccord;
import tn.kine.priseencharge.domain.StatutCycle;
import tn.kine.priseencharge.service.Compteurs;
import tn.kine.priseencharge.service.DonneesPec;
import tn.kine.priseencharge.service.PecService;
import tn.kine.priseencharge.service.VuesPec.PagePec;
import tn.kine.priseencharge.service.VuesPec.PatientRefVue;
import tn.kine.priseencharge.service.VuesPec.PecResumeVue;
import tn.kine.priseencharge.service.VuesPec.PecVue;
import tn.kine.priseencharge.service.VuesPec.PreSaisieVue;

/**
 * Prises en charge CNAM (S4). Contrat : openapi.yaml 0.6.0, tag pec. Chaque méthode porte sa permission (règle ArchUnit R1). Les DTO sont des
 * {@code record} : aucune entité exposée ; leur {@code toString()} ne révèle ni n° d'assuré ni nom de l'assuré. Aucune opération n'accepte
 * {@code statutCycle} en écriture (une propriété éventuelle est ignorée).
 */
@RestController
@RequestMapping("/api/v1/pec")
@Validated
public class PecController {

    private static final String R = Schema.RequiredMode.REQUIRED.name();

    @Schema(name = "PecCreation")
    public record PecCreation(
            @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID responsableId,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 10) @NotBlank @Size(max = 10) String bureauCnam,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "2000", maximum = "2100") @NotNull @Min(2000) @Max(2100) Integer annee,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1") @NotNull @Min(1) Integer numeroOrdre,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) QualitePec qualite,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 20) @Size(max = 20) String affiliationRacine,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 10) @Size(max = 10) String affiliationCle,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 200) @Size(max = 200) String nomAssure,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0", maximum = "200") @NotNull @Min(0) @Max(200) Integer nbPrescrites,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, minimum = "1") @Min(1) Long tarifCnamMillimes,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, minimum = "1", maximum = "7") @Min(1) @Max(7) Integer frequenceParSemaine,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 60) @Size(max = 60) String referenceOrdonnance,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull UUID patientId) {
        DonneesPec donnees() {
            return new DonneesPec(patientId, responsableId, bureauCnam, annee, numeroOrdre, qualite, affiliationRacine, affiliationCle, nomAssure,
                    nbPrescrites, tarifCnamMillimes, frequenceParSemaine, referenceOrdonnance);
        }

        @Override public String toString() { return "PecCreation[***]"; }
    }

    /**
     * Remplacement complet (contrat 0.6.0) : {@code bureauCnam}, {@code annee}, {@code numeroOrdre}, {@code nbPrescrites} sont obligatoires comme à la
     * création ; {@code null} (ou une chaîne vide pour un texte) EFFACE un champ facultatif. Seul {@code responsableId} absent ou nul = inchangé.
     */
    @Schema(name = "PecModification")
    public record PecModification(
            @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID responsableId,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 10) @NotBlank @Size(max = 10) String bureauCnam,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "2000", maximum = "2100") @NotNull @Min(2000) @Max(2100) Integer annee,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1") @NotNull @Min(1) Integer numeroOrdre,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) QualitePec qualite,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 20) @Size(max = 20) String affiliationRacine,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 10) @Size(max = 10) String affiliationCle,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 200) @Size(max = 200) String nomAssure,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0", maximum = "200") @NotNull @Min(0) @Max(200) Integer nbPrescrites,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, minimum = "1") @Min(1) Long tarifCnamMillimes,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, minimum = "1", maximum = "7") @Min(1) @Max(7) Integer frequenceParSemaine,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 60) @Size(max = 60) String referenceOrdonnance,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Long version) {
        DonneesPec donnees() {
            return new DonneesPec(null, responsableId, bureauCnam, annee, numeroOrdre, qualite, affiliationRacine, affiliationCle, nomAssure,
                    nbPrescrites, tarifCnamMillimes, frequenceParSemaine, referenceOrdonnance);
        }

        @Override public String toString() { return "PecModification[***]"; }
    }

    @Schema(name = "AccordRequest")
    public record AccordRequest(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull DecisionAccord decision,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, minimum = "1", maximum = "200") @Min(1) @Max(200) Integer nbAutorisees,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Long version) {}

    @Schema(name = "VersionRequest")
    public record VersionRequest(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Long version) {}

    @Schema(name = "RattacherSerie")
    public record RattacherSerie(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull UUID serieId,
            @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, defaultValue = "false") Boolean confirmerHorsAccord) {}

    @Schema(name = "Compteurs")
    public record CompteursDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int prescrites,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int autorisees,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int faites,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int horsAccord,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int planifiees,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) Integer restantes,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) Integer aPlanifier,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int depassement,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean alerte) {
        static CompteursDto de(Compteurs c) {
            return new CompteursDto(c.prescrites(), c.autorisees(), c.faites(), c.horsAccord(), c.planifiees(), c.restantes(), c.aPlanifier(),
                    c.depassement(), c.alerte());
        }
    }

    @Schema(name = "PecResume")
    public record PecResumeDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID patientId,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String code,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String bureauCnam,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String bureauCnamNom,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) StatutAccord statutAccord,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) StatutCycle statutCycle,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) CompteursDto compteurs) {
        static PecResumeDto de(PecResumeVue v) {
            return new PecResumeDto(v.id(), v.patientId(), v.code(), v.bureauCnam(), v.bureauCnamNom(), v.statutAccord(), v.statutCycle(), CompteursDto.de(v.compteurs()));
        }

        @Override public String toString() { return "PecResumeDto[" + id + "]"; }
    }

    @Schema(name = "PagePecResume")
    public record PagePecResume(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<PecResumeDto> content,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int page,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int size,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalElements) {}

    @Schema(name = "Pec")
    public record PecDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long version,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) PatientRefDto patient,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) PraticienResumeDto responsable,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String bureauCnam,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String bureauCnamNom,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int annee,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int numeroOrdre,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String code,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) QualitePec qualite,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String affiliationRacine,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String affiliationCle,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String nomAssure,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int nbPrescrites,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int nbAutorisees,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) StatutAccord statutAccord,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) StatutCycle statutCycle,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) Long tarifCnamMillimes,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) Short frequenceParSemaine,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String referenceOrdonnance,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) CompteursDto compteurs,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) LocalDate premiereSeance,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) LocalDate derniereSeance,
            @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) List<String> champsManquantsPourConfirmer,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<AvertissementPec> avertissements,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant createdAt) {
        static PecDto de(PecVue v) {
            return new PecDto(v.id(), v.version(), ref(v.patient()), versPraticienDto(v.responsable()), v.bureauCnam(), v.bureauCnamNom(), v.annee(),
                    v.numeroOrdre(), v.code(), v.qualite(), v.affiliationRacine(), v.affiliationCle(), v.nomAssure(), v.nbPrescrites(), v.nbAutorisees(),
                    v.statutAccord(), v.statutCycle(), v.tarifCnamMillimes(), v.frequenceParSemaine(), v.referenceOrdonnance(), CompteursDto.de(v.compteurs()),
                    v.premiereSeance(), v.derniereSeance(), v.champsManquantsPourConfirmer(), v.avertissements(), v.createdAt());
        }

        @Override public String toString() { return "PecDto[" + id + "]"; }
    }

    @Schema(name = "PecPreSaisie")
    public record PecPreSaisieDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) PatientRefDto patient,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) tn.kine.patient.TypeAssure typeAssure,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) QualitePec qualiteSuggeree,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String affiliationRacine,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String affiliationCle,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) PraticienResumeDto responsableParDefaut) {
        static PecPreSaisieDto de(PreSaisieVue v) {
            return new PecPreSaisieDto(ref(v.patient()), v.typeAssure(), v.qualiteSuggeree(), v.affiliationRacine(), v.affiliationCle(),
                    versPraticienDto(v.responsableParDefaut()));
        }

        @Override public String toString() { return "PecPreSaisieDto[***]"; }
    }

    private static PraticienResumeDto versPraticienDto(tn.kine.utilisateur.service.PraticienResume p) {
        return p == null ? null : new PraticienResumeDto(p.id(), p.nom(), p.prenom());
    }

    private static PatientRefDto ref(PatientRefVue p) {
        return new PatientRefDto(p.id(), p.nom(), p.prenom(), p.consentementRecueilli());
    }

    private final PecService service;

    public PecController(PecService service) {
        this.service = service;
    }

    @GetMapping("/pre-saisie")
    @PreAuthorize("hasAuthority('PRISE_EN_CHARGE_LIRE')")
    public PecPreSaisieDto preSaisie(@RequestParam UUID patientId) {
        return PecPreSaisieDto.de(service.preSaisie(patientId));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PRISE_EN_CHARGE_LIRE')")
    public PagePecResume lister(@RequestParam(required = false) UUID patientId, @RequestParam(required = false) StatutCycle statutCycle,
                                @RequestParam(defaultValue = "0") @Min(0) @Max(10000) int page,
                                @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        PagePec r = service.lister(patientId, statutCycle, page, size);
        return new PagePecResume(r.content().stream().map(PecResumeDto::de).toList(), r.page(), r.size(), r.totalElements());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PRISE_EN_CHARGE_ECRIRE')")
    public PecDto creer(@Valid @RequestBody PecCreation corps) {
        return PecDto.de(service.creer(corps.donnees()));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('PRISE_EN_CHARGE_LIRE')")
    public PecDto lire(@PathVariable UUID id) {
        return PecDto.de(service.lire(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('PRISE_EN_CHARGE_ECRIRE')")
    public PecDto modifier(@PathVariable UUID id, @Valid @RequestBody PecModification corps) {
        return PecDto.de(service.modifier(id, corps.donnees(), corps.version()));
    }

    @PostMapping("/{id}/accord")
    @PreAuthorize("hasAuthority('PRISE_EN_CHARGE_ECRIRE')")
    public PecDto accord(@PathVariable UUID id, @Valid @RequestBody AccordRequest corps) {
        return PecDto.de(service.enregistrerAccord(id, corps.decision(), corps.nbAutorisees(), corps.version()));
    }

    @PostMapping("/{id}/confirmation")
    @PreAuthorize("hasAuthority('PRISE_EN_CHARGE_ECRIRE')")
    public PecDto confirmer(@PathVariable UUID id, @Valid @RequestBody VersionRequest corps) {
        return PecDto.de(service.confirmer(id, corps.version()));
    }

    @PostMapping("/{id}/reouverture")
    @PreAuthorize("hasAuthority('PRISE_EN_CHARGE_ECRIRE')")
    public PecDto rouvrir(@PathVariable UUID id, @Valid @RequestBody VersionRequest corps) {
        return PecDto.de(service.rouvrir(id, corps.version()));
    }

    @PostMapping("/{id}/rattachements")
    @PreAuthorize("hasAuthority('PRISE_EN_CHARGE_ECRIRE') and hasAuthority('AGENDA_ECRIRE')")
    public PecDto rattacher(@PathVariable UUID id, @Valid @RequestBody RattacherSerie corps) {
        return PecDto.de(service.rattacherSerie(id, corps.serieId(), Boolean.TRUE.equals(corps.confirmerHorsAccord())));
    }
}
