package tn.kine.commun.erreur;

import java.net.URI;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import tn.kine.commun.erreur.Exceptions.ErreurChamp;

/** Fabrique de problem+json (RFC 7807) au format ADR-008 : type, title, status, code, errors[]. */
public final class Problemes {

    private Problemes() {}

    public static ProblemDetail creer(HttpStatus statut, String code) {
        ProblemDetail p = ProblemDetail.forStatus(statut);
        p.setType(URI.create("urn:kine:erreur:" + code));
        p.setTitle(statut.getReasonPhrase());
        p.setProperty("code", code);
        return p;
    }

    public static ProblemDetail validation(List<ErreurChamp> erreurs) {
        ProblemDetail p = creer(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR");
        p.setProperty("errors", erreurs.stream()
                .map(e -> Map.of("field", e.field(), "code", e.code(), "params", e.params()))
                .toList());
        return p;
    }
}
