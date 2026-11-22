package tn.kine.facturation.api;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.kine.commun.montant.Millimes;
import tn.kine.facturation.api.EncaissementController.EncaissementDto;
import tn.kine.facturation.api.EncaissementController.PaiementDto;
import tn.kine.facturation.domain.ModePaiement;
import tn.kine.facturation.service.PaiementService;
import tn.kine.facturation.service.VuesFacturation.PaiementEmisVue;

/**
 * Paiements et annulations (S6a T4 et T5). Contrat : openapi.yaml 0.8.0, tag encaissement. Encaisser : ENCAISSER (KINE et SECRETAIRE) ; annuler un
 * paiement : ENCAISSEMENT_ANNULER (KINE seulement). Aucune route PUT ni DELETE : un paiement ne se modifie ni ne se supprime ; une annulation est une
 * écriture inverse. Réponses {@code Cache-Control: no-store}. La date du paiement n'est JAMAIS acceptée en entrée (jour du cabinet : pas d'antidatage).
 */
@RestController
@RequestMapping("/api/v1")
public class PaiementController {

    @Schema(name = "PaiementRequest")
    public record PaiementRequest(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1", maximum = "" + Millimes.MAX_TARIF) @NotNull @Min(1) @Max(Millimes.MAX_TARIF) Long montantMillimes,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull ModePaiement mode,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Version de l'encaissement") @NotNull Long version) {
        @Override public String toString() { return "PaiementRequest[" + mode + "]"; }
    }

    @Schema(name = "PaiementEmis")
    public record PaiementEmisDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) PaiementDto paiement,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) RecuDto recu,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) FactureDto facture,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) EncaissementDto encaissement) {
        static PaiementEmisDto de(PaiementEmisVue v) {
            return new PaiementEmisDto(PaiementDto.de(v.paiement()), RecuDto.de(v.recu()), v.facture() == null ? null : FactureDto.de(v.facture()),
                    EncaissementDto.de(v.encaissement()));
        }

        @Override public String toString() { return "PaiementEmisDto[" + paiement.id() + "]"; }
    }

    private final PaiementService service;

    public PaiementController(PaiementService service) {
        this.service = service;
    }

    @PostMapping("/encaissements/{id}/paiements")
    @PreAuthorize("hasAuthority('ENCAISSER')")
    @ApiResponse(responseCode = "201", description = "Paiement créé, avec son reçu OU la facture émise (le cas échéant)", content = @Content(schema = @Schema(implementation = PaiementEmisDto.class)))
    public ResponseEntity<PaiementEmisDto> payer(@PathVariable UUID id, @Valid @RequestBody PaiementRequest corps) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(PaiementEmisDto.de(service.payer(id, corps.montantMillimes(), corps.mode(), corps.version())));
    }

    @PostMapping("/paiements/{id}/annulation")
    @PreAuthorize("hasAuthority('ENCAISSEMENT_ANNULER')")
    @ApiResponse(responseCode = "200", description = "L'écriture d'annulation, le reçu annulé et l'encaissement à jour", content = @Content(schema = @Schema(implementation = PaiementEmisDto.class)))
    public ResponseEntity<PaiementEmisDto> annuler(@PathVariable UUID id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(PaiementEmisDto.de(service.annuler(id)));
    }
}
