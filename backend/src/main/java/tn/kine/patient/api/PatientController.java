package tn.kine.patient.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
import tn.kine.patient.ChampManquant;
import tn.kine.patient.TypeAssure;
import tn.kine.patient.TypePiece;
import tn.kine.patient.service.ConsentementVue;
import tn.kine.patient.service.DonneesPatient;
import tn.kine.patient.service.FichePatient;
import tn.kine.patient.service.PagePatients;
import tn.kine.patient.service.PatientResume;
import tn.kine.patient.service.PatientService;

/**
 * Fiche patient (S2). Contrat : openapi.yaml v0.5, tag patients. Chaque méthode porte sa permission (règle ArchUnit R1). Les DTO sont des
 * {@code record} : aucune entité n'est exposée ; leur {@code toString()} ne révèle ni pièce, ni affiliation, ni nom.
 */
@RestController
@RequestMapping("/api/v1/patients")
@Validated
public class PatientController {

    private static final String N = Schema.RequiredMode.NOT_REQUIRED.name();

    /** Les champs obligatoires (nom, prénom, téléphone) sont contrôlés par PolitiquePatient (une seule source), pas par des annotations. */
    @Schema(name = "PatientEcriture")
    public record PatientEcriture(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 100) @Size(max = 100) String nom,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 100) @Size(max = 100) String prenom,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) LocalDate dateNaissance,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 30) @Size(max = 30) String telephone,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 300) @Size(max = 300) String adresse,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) TypePiece typePiece,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, minLength = 5, maxLength = 20) String numeroPiece,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 30) @Size(max = 30) String numeroAffiliation,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) TypeAssure typeAssure,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 500) @Size(max = 500) String pathologie,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 200) @Size(max = 200) String medecinPrescripteur) {
        DonneesPatient donnees() {
            return new DonneesPatient(nom, prenom, dateNaissance, telephone, adresse, typePiece, numeroPiece, numeroAffiliation, typeAssure,
                    pathologie, medecinPrescripteur);
        }

        @Override public String toString() { return "PatientEcriture[***]"; }
    }

    @Schema(name = "PatientModification")
    public record PatientModification(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 100) @Size(max = 100) String nom,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 100) @Size(max = 100) String prenom,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) LocalDate dateNaissance,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 30) @Size(max = 30) String telephone,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 300) @Size(max = 300) String adresse,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) TypePiece typePiece,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, minLength = 5, maxLength = 20) String numeroPiece,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 30) @Size(max = 30) String numeroAffiliation,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) TypeAssure typeAssure,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 500) @Size(max = 500) String pathologie,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 200) @Size(max = 200) String medecinPrescripteur,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Long version) {
        DonneesPatient donnees() {
            return new DonneesPatient(nom, prenom, dateNaissance, telephone, adresse, typePiece, numeroPiece, numeroAffiliation, typeAssure,
                    pathologie, medecinPrescripteur);
        }

        @Override public String toString() { return "PatientModification[***]"; }
    }

    @Schema(name = "PatientResume")
    public record PatientResumeDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String nom,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String prenom,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String telephone,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) LocalDate dateNaissance,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean consentementRecueilli,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<ChampManquant> champsManquants) {
        public static PatientResumeDto de(PatientResume r) {
            return new PatientResumeDto(r.id(), r.nom(), r.prenom(), r.telephone(), r.dateNaissance(), r.consentementRecueilli(), r.champsManquants());
        }

        @Override public String toString() { return "PatientResumeDto[" + id + "]"; }
    }

    @Schema(name = "PagePatientResume")
    public record PagePatientResume(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<PatientResumeDto> content,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int page,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int size,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalElements) {}

    @Schema(name = "Consentement", nullable = true)
    public record ConsentementDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String versionTexte,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant recueilliLe,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID recueilliParId,
            @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) String recueilliParNom,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) Instant retireLe) {
        public static ConsentementDto de(ConsentementVue c) {
            return c == null ? null : new ConsentementDto(c.id(), c.versionTexte(), c.recueilliLe(), c.recueilliParId(), c.recueilliParNom(), c.retireLe());
        }

        @Override public String toString() { return "ConsentementDto[" + id + "]"; }
    }

    @Schema(name = "Patient")
    public record PatientDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String nom,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String prenom,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) LocalDate dateNaissance,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String telephone,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String adresse,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) TypePiece typePiece,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String numeroPiece,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String numeroAffiliation,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) TypeAssure typeAssure,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String pathologie,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String medecinPrescripteur,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long version,
            @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) Instant createdAt,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean consentementRecueilli,
            @Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) ConsentementDto consentement,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<ChampManquant> champsManquants) {
        public static PatientDto de(FichePatient f) {
            return new PatientDto(f.id(), f.nom(), f.prenom(), f.dateNaissance(), f.telephone(), f.adresse(), f.typePiece(), f.numeroPiece(),
                    f.numeroAffiliation(), f.typeAssure(), f.pathologie(), f.medecinPrescripteur(), f.version(), f.createdAt(),
                    f.consentementRecueilli(), ConsentementDto.de(f.consentement()), f.champsManquants());
        }

        @Override public String toString() { return "PatientDto[" + id + "]"; }
    }

    private final PatientService service;

    public PatientController(PatientService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PATIENT_LIRE')")
    public PagePatientResume rechercher(
            @RequestParam(required = false) @Size(max = 100) String q,
            @RequestParam(required = false) @Size(max = 30) String numeroPiece,
            @RequestParam(required = false) TypePiece typePiece,
            @RequestParam(required = false) @Size(max = 30) String numeroAffiliation,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        PagePatients r = service.rechercher(q, numeroPiece, typePiece, numeroAffiliation, page, size);
        return new PagePatientResume(r.content().stream().map(PatientResumeDto::de).toList(), r.page(), r.size(), r.totalElements());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PATIENT_ECRIRE')")
    public PatientDto creer(@Valid @RequestBody PatientEcriture corps, @RequestParam(defaultValue = "false") boolean confirmerDoublon) {
        return PatientDto.de(service.creer(corps.donnees(), confirmerDoublon));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('PATIENT_LIRE')")
    public PatientDto lire(@PathVariable UUID id) {
        return PatientDto.de(service.lire(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('PATIENT_ECRIRE')")
    public PatientDto modifier(@PathVariable UUID id, @Valid @RequestBody PatientModification corps,
                               @RequestParam(defaultValue = "false") boolean confirmerDoublon) {
        return PatientDto.de(service.modifier(id, corps.version(), corps.donnees(), confirmerDoublon));
    }
}
