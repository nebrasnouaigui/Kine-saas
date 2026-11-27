package tn.kine.premierspas;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.kine.commun.securite.UtilisateurCourant;

/**
 * Premiers pas de l'utilisateur connecté (S-UI-4a). Contrat : openapi.yaml 0.11.0, tag moi. L'identité (utilisateur ET cabinet) vient TOUJOURS de la session :
 * aucun identifiant dans l'URL ni dans le corps. Tout utilisateur authentifié lit sa propre checklist ; les étapes dépendent de ses droits. Seulement des
 * booléens : aucune donnée de santé.
 */
@RestController
@RequestMapping("/api/v1/moi/premiers-pas")
public class PremiersPasController {

    @Schema(name = "EtapePremiersPas")
    public record EtapeDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "PREMIER_PATIENT",
                    allowableValues = {"TARIF_DUREE", "PREMIER_PATIENT", "PREMIERE_PLANIFICATION", "PREMIERE_PEC", "PREMIER_ENCAISSEMENT"}) String code,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean fait,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "PATIENT_ECRIRE", description = "Permission nécessaire pour faire l'étape") String droitRequis,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.REQUIRED, example = "/patients/nouveau",
                    description = "Route de l'interface ; NUL quand le demandeur n'a pas le droit requis (étape bloquée : afficher « Demandez au kiné... », aucun lien)") String lienFront) {}

    @Schema(name = "PremiersPas")
    public record PremiersPasDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<EtapeDto> etapes,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") int faites,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") int total,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Vrai si l'utilisateur a masqué la checklist, ou si les étapes sont toutes faites et la visite de fin déjà affichée") boolean masquee) {}

    @Schema(name = "MasquagePremiersPas")
    public record MasquageDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Boolean masquee) {}

    private final PremiersPasService service;

    public PremiersPasController(PremiersPasService service) {
        this.service = service;
    }

    private static Set<String> droits(Authentication a) {
        return a.getAuthorities().stream().map(GrantedAuthority::getAuthority).collect(Collectors.toUnmodifiableSet());
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public PremiersPasDto lire(@AuthenticationPrincipal UtilisateurCourant utilisateur, Authentication authentification) {
        PremiersPasService.Vue v = service.lire(utilisateur.cabinetId(), utilisateur.utilisateurId(), droits(authentification));
        return new PremiersPasDto(v.etapes().stream().map(e -> new EtapeDto(e.code(), e.fait(), e.droitRequis(), e.lienFront())).toList(),
                v.faites(), v.total(), v.masquee());
    }

    @PutMapping("/masquage")
    @PreAuthorize("isAuthenticated()")
    public MasquageDto masquer(@AuthenticationPrincipal UtilisateurCourant utilisateur, @Valid @RequestBody MasquageDto corps) {
        service.masquer(utilisateur.cabinetId(), utilisateur.utilisateurId(), corps.masquee());
        return new MasquageDto(corps.masquee());
    }
}
