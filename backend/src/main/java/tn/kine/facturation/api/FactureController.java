package tn.kine.facturation.api;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.kine.facturation.domain.MotifAvoir;
import tn.kine.facturation.service.FactureService;

/**
 * Factures et avoirs (S6a T3). Contrat : openapi.yaml 0.8.0, tag encaissement. Lire et imprimer : ENCAISSER (KINE et SECRETAIRE) ; émettre un avoir :
 * ENCAISSEMENT_ANNULER (KINE seulement). Aucune route PUT ni DELETE : un document émis ne change jamais et ne se supprime jamais. Réponses
 * {@code Cache-Control: no-store}.
 */
@RestController
@RequestMapping("/api/v1/factures")
public class FactureController {

    @Schema(name = "AvoirRequest")
    public record AvoirRequest(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull MotifAvoir motif) {}

    private final FactureService service;

    public FactureController(FactureService service) {
        this.service = service;
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('ENCAISSER')")
    public ResponseEntity<FactureDto> lire(@PathVariable UUID id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(FactureDto.de(service.lire(id)));
    }

    @PostMapping("/{id}/avoir")
    @PreAuthorize("hasAuthority('ENCAISSEMENT_ANNULER')")
    @ApiResponse(responseCode = "201", description = "L'avoir émis", content = @Content(schema = @Schema(implementation = FactureDto.class)))
    public ResponseEntity<FactureDto> avoir(@PathVariable UUID id, @Valid @RequestBody AvoirRequest corps) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(FactureDto.de(service.avoir(id, corps.motif())));
    }
}
