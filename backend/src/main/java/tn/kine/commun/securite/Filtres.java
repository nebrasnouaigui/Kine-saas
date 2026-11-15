package tn.kine.commun.securite;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import tn.kine.commun.erreur.Problemes;
import tn.kine.commun.tenant.TenantContext;

/**
 * Filtres de sécurité. Volontairement non déclarés comme beans : ils ne doivent exister que dans la chaîne Spring Security
 * (un bean Filter serait enregistré une seconde fois dans le conteneur de servlets).
 */
final class Filtres {
    private Filtres() {}

    /** Durée absolue de session (ADR-004 : 12 h), en plus de l'expiration sur inactivité gérée par Spring Session. */
    static final class SessionAbsolue extends OncePerRequestFilter {
        private final Clock clock;
        private final Duration duree;

        SessionAbsolue(Clock clock, Duration duree) {
            this.clock = clock;
            this.duree = duree;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
                throws ServletException, IOException {
            HttpSession session = req.getSession(false);
            if (session != null) {
                long creation = session.getCreationTime();
                if (clock.instant().toEpochMilli() - creation > duree.toMillis()) {
                    session.invalidate();
                    SecurityContextHolder.clearContext();
                }
            }
            chain.doFilter(req, res);
        }
    }

    /** request_id, MDC (cabinet_id, utilisateur_id : identifiants techniques, jamais de PII). */
    static final class Contexte extends OncePerRequestFilter {
        @Override
        protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
                throws ServletException, IOException {
            String requestId = UUID.randomUUID().toString();
            req.setAttribute(ContexteRequete.ATTRIBUT_REQUEST_ID, requestId);
            res.setHeader("X-Request-Id", requestId);
            MDC.put("request_id", requestId);
            TenantContext.utilisateurCourant().ifPresent(u -> {
                MDC.put("cabinet_id", u.cabinetId().toString());
                MDC.put("utilisateur_id", u.utilisateurId().toString());
            });
            try {
                chain.doFilter(req, res);
            } finally {
                MDC.remove("request_id");
                MDC.remove("cabinet_id");
                MDC.remove("utilisateur_id");
            }
        }
    }

    /** Tant que le mot de passe temporaire n'est pas changé, seules quelques routes sont accessibles. */
    static final class MotDePasseAChanger extends OncePerRequestFilter {
        private static final Set<String> AUTORISES = Set.of(
                "/api/v1/auth/me", "/api/v1/auth/mot-de-passe", "/api/v1/auth/logout", "/api/v1/auth/login", "/api/v1/config");
        private final ObjectMapper mapper;

        MotDePasseAChanger(ObjectMapper mapper) {
            this.mapper = mapper;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
                throws ServletException, IOException {
            boolean doitChanger = TenantContext.utilisateurCourant().map(UtilisateurCourant::doitChangerMotDePasse).orElse(false);
            if (doitChanger && !AUTORISES.contains(req.getRequestURI())) {
                res.setStatus(HttpStatus.FORBIDDEN.value());
                res.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
                mapper.writeValue(res.getOutputStream(), Problemes.creer(HttpStatus.FORBIDDEN, "MOT_DE_PASSE_A_CHANGER"));
                return;
            }
            chain.doFilter(req, res);
        }
    }

    /** Force la génération du cookie XSRF-TOKEN (le jeton CSRF est différé depuis Spring Security 6). */
    static final class CookieCsrf extends OncePerRequestFilter {
        @Override
        protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
                throws ServletException, IOException {
            Object jeton = req.getAttribute(org.springframework.security.web.csrf.CsrfToken.class.getName());
            if (jeton instanceof org.springframework.security.web.csrf.CsrfToken t) {
                t.getToken();
            }
            chain.doFilter(req, res);
        }
    }
}
