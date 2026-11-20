package tn.kine.cabinet.api;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.cabinet.service.ParametresCabinet;
import tn.kine.commun.tenant.TenantContext;

/**
 * Paramètres du cabinet (S3). Contrat : openapi.yaml v0.5, tag cabinet. Le cabinet est TOUJOURS celui de la session : aucun identifiant
 * de cabinet dans l'URL ni dans le corps. Les bornes de durée (5 à 480) sont appliquées par le service (une seule règle, ReglesDuree).
 */
@RestController
@RequestMapping("/api/v1/cabinet/parametres")
public class CabinetController {

    @Schema(name = "ParametresCabinet")
    public record ParametresCabinetDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String fuseau,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "5", maximum = "480") int dureeSeanceDefautMinutes) {
        static ParametresCabinetDto de(ParametresCabinet p) {
            return new ParametresCabinetDto(p.fuseau(), p.dureeSeanceDefautMinutes());
        }
    }

    @Schema(name = "ModifierParametresCabinet", description = "Champs absents ou nuls = inchangés.")
    public record ModifierParametresCabinet(
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, minimum = "5", maximum = "480") Integer dureeSeanceDefautMinutes) {}

    private final CabinetService service;

    public CabinetController(CabinetService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('AGENDA_LIRE')")
    public ParametresCabinetDto lire() {
        return ParametresCabinetDto.de(service.parametres(TenantContext.courant()));
    }

    @PatchMapping
    @PreAuthorize("hasAuthority('CABINET_PARAMETRER')")
    public ParametresCabinetDto modifier(@RequestBody ModifierParametresCabinet corps) {
        return ParametresCabinetDto.de(service.modifierParametres(TenantContext.courant(), corps.dureeSeanceDefautMinutes()));
    }
}
