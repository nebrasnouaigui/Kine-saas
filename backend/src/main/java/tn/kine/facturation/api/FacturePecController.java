package tn.kine.facturation.api;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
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
import tn.kine.facturation.api.FactureController.AvoirRequest;
import tn.kine.facturation.api.FacturePecDto.GenererFacturePecRequest;
import tn.kine.facturation.service.FacturePecService;
import tn.kine.facturation.service.MemoireSeancesService;
import tn.kine.facturation.service.VuesFacturePec.ResultatGenerationPec;

/**
 * Facture CNAM d'une PEC et mémoire de séances (S6b). Contrat : openapi.yaml 0.9.0, tag facturation-pec. Le mémoire (MEMOIRE_SEANCES_LIRE), l'aperçu de facturation,
 * la génération idempotente (201, ou 200 si la facture existe déjà) et la lecture d'une facture CNAM (FACTURE_PEC_GERER). Chaque méthode porte sa permission
 * NOMMÉE (jamais un rôle) : ouvrir ces routes à un autre rôle est une ligne de {@code Permissions}. Aucune route PUT ni DELETE : un document émis ne change jamais
 * et ne se supprime jamais. Réponses {@code Cache-Control: no-store}.
 */
@RestController
@RequestMapping("/api/v1")
public class FacturePecController {

    private final MemoireSeancesService memoire;
    private final FacturePecService factures;

    public FacturePecController(MemoireSeancesService memoire, FacturePecService factures) {
        this.memoire = memoire;
        this.factures = factures;
    }

    @GetMapping("/pec/{id}/memoire-seances")
    @PreAuthorize("hasAuthority('MEMOIRE_SEANCES_LIRE')")
    public ResponseEntity<MemoireSeancesDto> memoire(@PathVariable UUID id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(MemoireSeancesDto.de(memoire.lire(id)));
    }

    @GetMapping("/pec/{id}/facturation")
    @PreAuthorize("hasAuthority('FACTURE_PEC_GERER')")
    public ResponseEntity<FacturationPecDto> facturation(@PathVariable UUID id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(FacturationPecDto.de(factures.apercu(id)));
    }

    @PostMapping("/pec/{id}/facture")
    @PreAuthorize("hasAuthority('FACTURE_PEC_GERER')")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Générée", content = @Content(schema = @Schema(implementation = FacturePecDto.class))),
            @ApiResponse(responseCode = "200", description = "Déjà générée (aucun numéro consommé)", content = @Content(schema = @Schema(implementation = FacturePecDto.class)))})
    public ResponseEntity<FacturePecDto> generer(@PathVariable UUID id, @Valid @RequestBody GenererFacturePecRequest corps) {
        ResultatGenerationPec r = factures.generer(id, corps.nbSeances(), corps.totalTtcMillimes());
        return ResponseEntity.status(r.cree() ? HttpStatus.CREATED : HttpStatus.OK).cacheControl(CacheControl.noStore()).body(FacturePecDto.de(r.facture()));
    }

    /** L'avoir d'une facture CNAM exige DEUX permissions : annuler (ENCAISSEMENT_ANNULER) ET gérer les documents CNAM (FACTURE_PEC_GERER). */
    @PostMapping("/factures-pec/{id}/avoir")
    @PreAuthorize("hasAuthority('ENCAISSEMENT_ANNULER') and hasAuthority('FACTURE_PEC_GERER')")
    @ApiResponse(responseCode = "201", description = "L'avoir émis", content = @Content(schema = @Schema(implementation = FacturePecDto.class)))
    public ResponseEntity<FacturePecDto> avoir(@PathVariable UUID id, @Valid @RequestBody AvoirRequest corps) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(FacturePecDto.de(factures.avoir(id, corps.motif())));
    }

    @GetMapping("/factures-pec/{id}")
    @PreAuthorize("hasAuthority('FACTURE_PEC_GERER')")
    public ResponseEntity<FacturePecDto> lire(@PathVariable UUID id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(FacturePecDto.de(factures.lire(id)));
    }
}
