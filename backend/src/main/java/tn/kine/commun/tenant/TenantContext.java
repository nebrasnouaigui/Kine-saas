package tn.kine.commun.tenant;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import tn.kine.commun.securite.UtilisateurCourant;

/** Cabinet courant : celui du principal authentifié, ou une sentinelle qui ne correspond à rien (échec fermé). */
public final class TenantContext {

    public static final UUID AUCUN = new UUID(0L, 0L);

    private static final ThreadLocal<UUID> FORCE = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> EN_COURS = new ThreadLocal<>();

    private TenantContext() {}

    public static UUID courant() {
        UUID force = FORCE.get();
        if (force != null) return force;
        return utilisateurCourant().map(UtilisateurCourant::cabinetId).orElse(AUCUN);
    }

    public static Optional<UtilisateurCourant> utilisateurCourant() {
        // Garde de réentrance : le chargement différé du contexte de sécurité lit la session JDBC dans une transaction JPA,
        // qui rappelle le resolver de tenant. Sans garde : récursion infinie (constatée par les tests).
        if (Boolean.TRUE.equals(EN_COURS.get())) return Optional.empty();
        EN_COURS.set(Boolean.TRUE);
        try {
            Authentication a = SecurityContextHolder.getContext().getAuthentication();
            if (a != null && a.isAuthenticated() && a.getPrincipal() instanceof UtilisateurCourant u) {
                return Optional.of(u);
            }
            return Optional.empty();
        } finally {
            EN_COURS.remove();
        }
    }

    /** Pour les tâches hors requête (chargement démo, purge) : fixe le tenant explicitement (ADR-002). */
    public static <T> T executerPour(UUID cabinetId, Supplier<T> action) {
        UUID avant = FORCE.get();
        FORCE.set(cabinetId);
        try {
            return action.get();
        } finally {
            if (avant == null) FORCE.remove(); else FORCE.set(avant);
        }
    }
}
