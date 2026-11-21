package tn.kine.referentiel.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.kine.referentiel.service.CentreCnamService;
import tn.kine.referentiel.service.CentreCnamVue;

/** Référentiels globaux en lecture seule (ADR-026). Contrat : openapi.yaml 0.6.0, tag referentiels. Non audité. */
@RestController
@RequestMapping("/api/v1/referentiels")
public class ReferentielController {

    @Schema(name = "CentreCnam")
    public record CentreCnamLecture(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String code,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String nom,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String codePostal,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean actif) {
        static CentreCnamLecture de(CentreCnamVue v) {
            return new CentreCnamLecture(v.code(), v.nom(), v.codePostal(), v.actif());
        }
    }

    private final CentreCnamService service;

    public ReferentielController(CentreCnamService service) {
        this.service = service;
    }

    @GetMapping("/centres-cnam")
    @PreAuthorize("hasAuthority('PRISE_EN_CHARGE_LIRE')")
    public ResponseEntity<List<CentreCnamLecture>> centresCnam() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.lister().stream().map(CentreCnamLecture::de).toList());
    }
}
