package tn.kine.facturation.api;

import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.kine.facturation.service.RecuService;

/**
 * Reçu à imprimer (S6a T4). Contrat : openapi.yaml 0.8.0, tag encaissement. Lecture seule : ENCAISSER (KINE et SECRETAIRE). Aucune route d'écriture : un
 * reçu naît d'un paiement et ne change que de statut (annulation du paiement). Réponse {@code Cache-Control: no-store}.
 */
@RestController
@RequestMapping("/api/v1/recus")
public class RecuController {

    private final RecuService service;

    public RecuController(RecuService service) {
        this.service = service;
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('ENCAISSER')")
    public ResponseEntity<RecuDto> lire(@PathVariable UUID id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(RecuDto.de(service.lire(id)));
    }
}
