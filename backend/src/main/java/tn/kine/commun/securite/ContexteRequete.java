package tn.kine.commun.securite;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** Accès à l'IP et au request_id de la requête courante (pour l'audit), sans dépendre des modules métier. */
public final class ContexteRequete {

    public static final String ATTRIBUT_REQUEST_ID = "kine.requestId";

    private ContexteRequete() {}

    private static Optional<HttpServletRequest> requete() {
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes sra) {
            return Optional.of(sra.getRequest());
        }
        return Optional.empty();
    }

    public static String ip() {
        return requete().map(HttpServletRequest::getRemoteAddr).orElse(null);
    }

    public static String requestId() {
        return requete().map(r -> (String) r.getAttribute(ATTRIBUT_REQUEST_ID)).orElse(null);
    }
}
