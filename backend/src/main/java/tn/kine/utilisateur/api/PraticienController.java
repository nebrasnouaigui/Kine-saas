package tn.kine.utilisateur.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.utilisateur.service.PraticienResume;
import tn.kine.utilisateur.service.Praticiens;

/**
 * Praticiens actifs du cabinet (utilisateurs KINE actifs) pour les sélecteurs de l'agenda (ADR-020 point 8). Permission AGENDA_LIRE : la
 * secrétaire n'a pas UTILISATEUR_GERER. Non auditée (aucune donnée patient). Aucun identifiant de cabinet dans l'URL.
 */
@RestController
@RequestMapping("/api/v1/praticiens")
public class PraticienController {

    @Schema(name = "PraticienResume")
    public record PraticienDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String nom,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String prenom) {
        static PraticienDto de(PraticienResume p) {
            return new PraticienDto(p.id(), p.nom(), p.prenom());
        }

        @Override public String toString() { return "PraticienDto[" + id + "]"; }
    }

    private final Praticiens praticiens;

    public PraticienController(Praticiens praticiens) {
        this.praticiens = praticiens;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('AGENDA_LIRE')")
    public List<PraticienDto> lister() {
        return praticiens.actifs(TenantContext.courant()).stream().map(PraticienDto::de).toList();
    }
}
