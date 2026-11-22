package tn.kine.facturation.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.kine.facturation.service.SoldePatientService;
import tn.kine.facturation.service.VuesFacturation.SoldePatientVue;

/**
 * Solde d'un patient (S6a T7). Contrat : openapi.yaml 0.8.0, tag encaissement. Lecture seule : ENCAISSER. Le module {@code patient} ne dépend pas de la
 * facturation : la route vit ici, sous le préfixe des patients. Réponse {@code Cache-Control: no-store}. Aucune donnée du patient : quatre compteurs.
 */
@RestController
@RequestMapping("/api/v1/patients")
public class SoldeController {

    @Schema(name = "SoldePatient")
    public record SoldePatientDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalNonPayeMillimes,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int encaissementsImpayes,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Séances EFFECTUE sans encaissement ouvert (montant inconnu)") int seancesAEncaisser,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Encaissements dont la part CNAM est à régulariser (la PEC de la séance a changé)") int encaissementsARegulariser) {
        static SoldePatientDto de(SoldePatientVue v) {
            return new SoldePatientDto(v.totalNonPayeMillimes(), v.encaissementsImpayes(), v.seancesAEncaisser(), v.encaissementsARegulariser());
        }

        @Override public String toString() { return "SoldePatientDto"; }
    }

    private final SoldePatientService service;

    public SoldeController(SoldePatientService service) {
        this.service = service;
    }

    @GetMapping("/{id}/solde")
    @PreAuthorize("hasAuthority('ENCAISSER')")
    public ResponseEntity<SoldePatientDto> solde(@PathVariable UUID id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(SoldePatientDto.de(service.lire(id)));
    }
}
