package tn.kine.utilisateur.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.commun.erreur.Exceptions.IdentifiantsInvalides;
import tn.kine.utilisateur.domain.Role;
import tn.kine.utilisateur.service.AuthService;
import tn.kine.utilisateur.service.AuthService.ResultatConnexion;
import tn.kine.utilisateur.service.UtilisateurPrincipal;
import tn.kine.utilisateur.service.UtilisateurService;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    public record LoginRequest(@NotBlank String email, @NotBlank String motDePasse) {
        /** Jamais de mot de passe ni d'e-mail dans les logs (Spring MVC journalise le corps lu en DEBUG). */
        @Override public String toString() { return "LoginRequest[***]"; }
    }

    public record ChangerMotDePasse(@NotBlank String ancien, @NotBlank @Size(min = 12) String nouveau) {
        @Override public String toString() { return "ChangerMotDePasse[***]"; }
    }

    @Schema(name = "Moi")
    public record Moi(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id, @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String email, @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String nom, @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String prenom, @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Role role, @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID cabinetId,
                      @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String cabinetNom, @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<String> permissions, @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean doitChangerMotDePasse) {
        @Override public String toString() { return "Moi[" + id + "]"; }
    }

    private final AuthService auth;
    private final UtilisateurService utilisateurs;
    private final CabinetService cabinets;
    private final SecurityContextRepository contextRepo;

    public AuthController(AuthService auth, UtilisateurService utilisateurs, CabinetService cabinets,
                          SecurityContextRepository contextRepo) {
        this.auth = auth;
        this.utilisateurs = utilisateurs;
        this.cabinets = cabinets;
        this.contextRepo = contextRepo;
    }

    @PostMapping("/login")
    public Moi login(@Valid @RequestBody LoginRequest corps, HttpServletRequest req, HttpServletResponse res) {
        ResultatConnexion r = auth.connecter(corps.email(), corps.motDePasse());
        if (!(r instanceof ResultatConnexion.Succes succes)) {
            throw new IdentifiantsInvalides();
        }
        // Anti-fixation : nouvel identifiant de session à chaque connexion.
        if (req.getSession(false) != null) {
            req.changeSessionId();
        } else {
            req.getSession(true);
        }
        UtilisateurPrincipal p = succes.principal();
        ouvrirContexte(p, req, res);
        return versMoi(p);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@AuthenticationPrincipal UtilisateurPrincipal p, HttpServletRequest req) {
        auth.deconnecter(p);
        HttpSession session = req.getSession(false);
        if (session != null) session.invalidate();
        SecurityContextHolder.clearContext();
    }

    @GetMapping("/me")
    public Moi me(@AuthenticationPrincipal UtilisateurPrincipal p) {
        return versMoi(p);
    }

    @PutMapping("/mot-de-passe")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changerMotDePasse(@AuthenticationPrincipal UtilisateurPrincipal p, @Valid @RequestBody ChangerMotDePasse corps,
                                  HttpServletRequest req, HttpServletResponse res) {
        utilisateurs.changerMotDePasse(p, corps.ancien(), corps.nouveau());
        ouvrirContexte(p.motDePasseChange(), req, res); // le drapeau doitChangerMotDePasse tombe dans la session courante
    }

    private void ouvrirContexte(UtilisateurPrincipal p, HttpServletRequest req, HttpServletResponse res) {
        SecurityContext ctx = SecurityContextHolder.createEmptyContext();
        ctx.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(p, null, p.getAuthorities()));
        SecurityContextHolder.setContext(ctx);
        contextRepo.saveContext(ctx, req, res);
    }

    private Moi versMoi(UtilisateurPrincipal p) {
        String cabinetNom = cabinets.trouver(p.cabinetId()).map(c -> c.nom()).orElse(null);
        return new Moi(p.utilisateurId(), p.email(), p.nom(), p.prenom(), p.role(), p.cabinetId(), cabinetNom,
                p.permissions().stream().map(Enum::name).sorted().toList(), p.doitChangerMotDePasse());
    }
}
