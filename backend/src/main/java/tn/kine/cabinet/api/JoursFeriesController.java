package tn.kine.cabinet.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.kine.cabinet.service.JourFerieVue;
import tn.kine.cabinet.service.JoursFeriesService;

/**
 * Jours fériés du cabinet (S3b). Contrat : openapi.yaml v0.7, tag cabinet. Le cabinet est TOUJOURS celui de la session. Lecture AGENDA_LIRE,
 * écriture CABINET_PARAMETRER (règle ArchUnit R1 : permission sur chaque méthode). Pas de PUT ni de PATCH : corriger = supprimer et recréer.
 */
@RestController
@RequestMapping("/api/v1/cabinet/jours-feries")
public class JoursFeriesController {

    @Schema(name = "JourFerie")
    public record JourFerieLecture(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-12-16") LocalDate jour,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 80) String libelle) {
        static JourFerieLecture de(JourFerieVue v) {
            return new JourFerieLecture(v.id(), v.jour(), v.libelle());
        }
    }

    @Schema(name = "JourFerieEcriture")
    public record JourFerieEcriture(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-12-16", description = "Entre 2000-01-01 et 2100-12-31") @NotNull LocalDate jour,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 80, description = "Rogné par le serveur") @NotBlank String libelle) {}

    private final JoursFeriesService service;

    public JoursFeriesController(JoursFeriesService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('AGENDA_LIRE')")
    public ResponseEntity<List<JourFerieLecture>> lister(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.lister(from, to).stream().map(JourFerieLecture::de).toList());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CABINET_PARAMETRER')")
    public JourFerieLecture creer(@Valid @RequestBody JourFerieEcriture corps) {
        return JourFerieLecture.de(service.creer(corps.jour(), corps.libelle()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('CABINET_PARAMETRER')")
    public void supprimer(@PathVariable UUID id) {
        service.supprimer(id);
    }
}
