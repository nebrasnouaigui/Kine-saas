package tn.kine.commun.erreur;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import tn.kine.commun.erreur.Exceptions.Conflit;
import tn.kine.commun.erreur.Exceptions.ConflitAvecDetails;
import tn.kine.commun.erreur.Exceptions.ErreurChamp;
import tn.kine.commun.erreur.Exceptions.IdentifiantsInvalides;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;

/** Toutes les erreurs en application/problem+json avec un {@code code} stable ; jamais de texte traduit ni de détail interne. */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

    private static ResponseEntity<Object> reponse(ProblemDetail p) {
        return ResponseEntity.status(p.getStatus()).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(p);
    }

    static String codeContrainte(String annotation) {
        return switch (annotation) {
            case "NotNull", "NotBlank", "NotEmpty" -> "REQUIRED";
            case "Size", "Length" -> "INVALID_LENGTH";
            case "Email", "Pattern" -> "INVALID_FORMAT";
            case "Min", "Max", "Positive", "PositiveOrZero" -> "OUT_OF_RANGE";
            default -> "INVALID";
        };
    }

    private static String simple(String code) {
        int i = code.lastIndexOf('.');
        return i < 0 ? code : code.substring(i + 1);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex, HttpHeaders headers,
                                                                  HttpStatusCode status, WebRequest request) {
        List<ErreurChamp> erreurs = new ArrayList<>();
        ex.getBindingResult().getFieldErrors().forEach(fe ->
                erreurs.add(new ErreurChamp(fe.getField(), codeContrainte(fe.getCode() == null ? "" : fe.getCode()))));
        return reponse(Problemes.validation(erreurs));
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex, HttpHeaders headers,
                                                                            HttpStatusCode status, WebRequest request) {
        List<ErreurChamp> erreurs = new ArrayList<>();
        ex.getParameterValidationResults().forEach(r -> {
            String nom = r.getMethodParameter().getParameterName() == null ? "parametre" : r.getMethodParameter().getParameterName();
            r.getResolvableErrors().forEach(e -> {
                String[] codes = e.getCodes();
                String code = codes == null || codes.length == 0 ? "" : simple(codes[0]);
                erreurs.add(new ErreurChamp(nom, codeContrainte(code)));
            });
        });
        return reponse(Problemes.validation(erreurs));
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex, HttpHeaders headers,
                                                                  HttpStatusCode status, WebRequest request) {
        return reponse(Problemes.validation(List.of(new ErreurChamp("corps", "INVALID_FORMAT"))));
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestParameter(MissingServletRequestParameterException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return reponse(Problemes.validation(List.of(new ErreurChamp(ex.getParameterName(), "REQUIRED"))));
    }

    @Override
    protected ResponseEntity<Object> handleHttpRequestMethodNotSupported(HttpRequestMethodNotSupportedException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return reponse(Problemes.creer(HttpStatus.METHOD_NOT_ALLOWED, "METHODE_NON_SUPPORTEE"));
    }

    @Override
    protected ResponseEntity<Object> handleHttpMediaTypeNotSupported(HttpMediaTypeNotSupportedException ex, HttpHeaders headers,
                                                                     HttpStatusCode status, WebRequest request) {
        return reponse(Problemes.creer(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "TYPE_NON_SUPPORTE"));
    }

    @Override
    protected ResponseEntity<Object> handleNoResourceFoundException(NoResourceFoundException ex, HttpHeaders headers,
                                                                    HttpStatusCode status, WebRequest request) {
        return reponse(Problemes.creer(HttpStatus.NOT_FOUND, "RESSOURCE_INTROUVABLE"));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<Object> typeInvalide(MethodArgumentTypeMismatchException ex) {
        return reponse(Problemes.validation(List.of(new ErreurChamp(ex.getName(), "INVALID_FORMAT"))));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ResponseEntity<Object> contraintes(ConstraintViolationException ex) {
        List<ErreurChamp> erreurs = new ArrayList<>();
        for (ConstraintViolation<?> v : ex.getConstraintViolations()) {
            String chemin = v.getPropertyPath().toString();
            String champ = chemin.contains(".") ? chemin.substring(chemin.lastIndexOf('.') + 1) : chemin;
            erreurs.add(new ErreurChamp(champ, codeContrainte(v.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName())));
        }
        return reponse(Problemes.validation(erreurs));
    }

    @ExceptionHandler(ValidationMetier.class)
    ResponseEntity<Object> validationMetier(ValidationMetier ex) {
        return reponse(Problemes.validation(ex.erreurs()));
    }

    @ExceptionHandler(RessourceIntrouvable.class)
    ResponseEntity<Object> introuvable() {
        return reponse(Problemes.creer(HttpStatus.NOT_FOUND, "RESSOURCE_INTROUVABLE"));
    }

    @ExceptionHandler(Conflit.class)
    ResponseEntity<Object> conflit(Conflit ex) {
        ProblemDetail p = Problemes.creer(HttpStatus.CONFLICT, ex.code());
        if (ex instanceof ConflitAvecDetails d) {
            d.extensions().forEach(p::setProperty);
        }
        return reponse(p);
    }

    /** Unicité violée (SQLSTATE 23505) : 409, sans le message SQL (il peut contenir la valeur). Autre intégrité : erreur interne. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Object> integrite(DataIntegrityViolationException ex) {
        for (Throwable t = ex; t != null; t = t.getCause() == t ? null : t.getCause()) {
            if (t instanceof SQLException s && "23505".equals(s.getSQLState())) {
                return reponse(Problemes.creer(HttpStatus.CONFLICT, "CONFLIT_UNICITE"));
            }
        }
        LOG.error("Violation d'intégrité : {}", ex.getClass().getName());
        return reponse(Problemes.creer(HttpStatus.INTERNAL_SERVER_ERROR, "ERREUR_INTERNE"));
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ResponseEntity<Object> versionConflit() {
        return reponse(Problemes.creer(HttpStatus.CONFLICT, "VERSION_CONFLICT"));
    }

    @ExceptionHandler(IdentifiantsInvalides.class)
    ResponseEntity<Object> identifiantsInvalides() {
        return reponse(Problemes.creer(HttpStatus.UNAUTHORIZED, "IDENTIFIANTS_INVALIDES"));
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<Object> accesRefuse() {
        return reponse(Problemes.creer(HttpStatus.FORBIDDEN, "ACCES_REFUSE"));
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<Object> nonAuthentifie() {
        return reponse(Problemes.creer(HttpStatus.UNAUTHORIZED, "NON_AUTHENTIFIE"));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> inattendue(Exception ex) {
        // Le message peut contenir des données : on ne journalise que le type de l'exception.
        LOG.error("Erreur inattendue : {}", ex.getClass().getName());
        return reponse(Problemes.creer(HttpStatus.INTERNAL_SERVER_ERROR, "ERREUR_INTERNE"));
    }
}
