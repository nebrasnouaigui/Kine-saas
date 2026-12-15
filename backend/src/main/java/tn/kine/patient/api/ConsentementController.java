package tn.kine.patient.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.kine.patient.api.PatientController.ConsentementDto;
import tn.kine.patient.service.ConsentementService;

/** Consentement d'un patient (S2-4). Permission CONSENTEMENT_ECRIRE (KINE et SECRETAIRE, H11). Contrat : openapi.yaml v0.5. */
@RestController
@RequestMapping("/api/v1/patients/{id}/consentements")
public class ConsentementController {

    @Schema(name = "ConsentementRequest")
    public record ConsentementRequest(@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-11-BROUILLON")
                                      @NotBlank @Size(max = 40) String versionTexte) {}

    private final ConsentementService service;

    public ConsentementController(ConsentementService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CONSENTEMENT_ECRIRE')")
    public ConsentementDto enregistrer(@PathVariable UUID id, @Valid @RequestBody ConsentementRequest corps) {
        return ConsentementDto.de(service.enregistrer(id, corps.versionTexte()));
    }

    @DeleteMapping("/courant")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('CONSENTEMENT_ECRIRE')")
    public void retirer(@PathVariable UUID id) {
        service.retirerCourant(id);
    }
}
