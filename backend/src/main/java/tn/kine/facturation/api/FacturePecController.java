package tn.kine.facturation.api;

import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.kine.facturation.service.FacturePecService;
import tn.kine.facturation.service.MemoireSeancesService;

/**
 * Facture CNAM d'une PEC et mémoire de séances (S6b). Contrat : openapi.yaml 0.9.0, tag facturation-pec. Lot 1 : le mémoire (MEMOIRE_SEANCES_LIRE) et l'aperçu de
 * facturation (FACTURE_PEC_GERER), en lecture seule. Chaque méthode porte sa permission NOMMÉE (jamais un rôle) : ouvrir ces routes à un autre rôle est une ligne de
 * {@code Permissions}. Aucune route PUT ni DELETE. Réponses {@code Cache-Control: no-store}.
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
}
