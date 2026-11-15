package tn.kine.utilisateur.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.kine.utilisateur.domain.Role;
import tn.kine.utilisateur.service.UtilisateurInfo;
import tn.kine.utilisateur.service.UtilisateurPrincipal;
import tn.kine.utilisateur.service.UtilisateurService;

@RestController
@RequestMapping("/api/v1/utilisateurs")
@PreAuthorize("hasAuthority('UTILISATEUR_GERER')")
public class UtilisateurController {

    public enum RoleCreable { SECRETAIRE }

    public record CreerUtilisateur(@NotBlank @Email @Size(max = 254) String email,
                                   @NotBlank @Size(max = 100) String nom,
                                   @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) @Size(max = 100) String prenom,
                                   RoleCreable role,
                                   @NotBlank @Size(min = 12) String motDePasseTemporaire) {
        @Override public String toString() { return "CreerUtilisateur[***]"; }
    }

    public record ModifierUtilisateur(@Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) Boolean actif,
                                     @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) Boolean deverrouiller) {}

    @Schema(name = "Utilisateur")
    public record UtilisateurDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id, @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String email, @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String nom, @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String prenom, @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Role role,
                                 @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean actif, @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) Instant verrouilleJusqua, @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) Instant derniereConnexion) {
        @Override public String toString() { return "UtilisateurDto[" + id + "]"; }

        static UtilisateurDto de(UtilisateurInfo u) {
            return new UtilisateurDto(u.id(), u.email(), u.nom(), u.prenom(), u.role(), u.actif(), u.verrouilleJusqua(),
                    u.derniereConnexion());
        }
    }

    private final UtilisateurService service;

    public UtilisateurController(UtilisateurService service) {
        this.service = service;
    }

    @GetMapping
    public List<UtilisateurDto> lister(@AuthenticationPrincipal UtilisateurPrincipal p) {
        return service.lister(p.cabinetId()).stream().map(UtilisateurDto::de).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UtilisateurDto creer(@AuthenticationPrincipal UtilisateurPrincipal p, @Valid @RequestBody CreerUtilisateur corps) {
        return UtilisateurDto.de(service.creerSecretaire(p, corps.email(), corps.nom(), corps.prenom(), corps.motDePasseTemporaire()));
    }

    @PatchMapping("/{id}")
    public UtilisateurDto modifier(@AuthenticationPrincipal UtilisateurPrincipal p, @PathVariable UUID id,
                                   @RequestBody ModifierUtilisateur corps) {
        return UtilisateurDto.de(service.modifier(p, id, corps.actif(), corps.deverrouiller()));
    }
}
