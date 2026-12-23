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
        // Une valeur hors énumération ou d'un type inattendu désigne le CHAMP fautif (jamais la valeur reçue) ; sinon le corps entier.
        String champ = "corps";
        if (ex.getCause() instanceof com.fasterxml.jackson.databind.exc.InvalidFormatException f && !f.getPath().isEmpty()
                && f.getPath().get(f.getPath().size() - 1).getFieldName() != null) {
            champ = f.getPath().get(f.getPath().size() - 1).getFieldName();
        }
        return reponse(Problemes.validation(List.of(new ErreurChamp(champ, "INVALID_FORMAT"))));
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

    /**
     * Violation d'intégrité, jamais avec le message SQL (il peut contenir une valeur) :
     * 23505 (unicité) : 409 CONFLIT_UNICITE ; 23P01 sur ex_rendez_vous_creneau (créneau déjà pris, course entre deux écritures) : 409
     * CRENEAU_OCCUPE (les services relisent les conflits quand ils le peuvent ; ici, filet sans liste) ; 23514 (CHECK) : 400
     * VALIDATION_ERROR sur le champ concerné ; autre intégrité : erreur interne.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Object> integrite(DataIntegrityViolationException ex) {
        for (Throwable t = ex; t != null; t = t.getCause() == t ? null : t.getCause()) {
            if (t instanceof SQLException s) {
                if (Contraintes.SQLSTATE_UNICITE.equals(s.getSQLState()) && Contraintes.CODE_PEC.equals(Contraintes.nom(s))) {
                    return reponse(Problemes.creer(HttpStatus.CONFLICT, "CODE_PEC_DEJA_UTILISE"));
                }
                if (Contraintes.SQLSTATE_UNICITE.equals(s.getSQLState()) && Contraintes.JOUR_FERIE_JOUR.equals(Contraintes.nom(s))) {
                    return reponse(Problemes.creer(HttpStatus.CONFLICT, "JOUR_FERIE_DEJA_EXISTANT"));
                }
                if ("23505".equals(s.getSQLState())) {
                    return reponse(Problemes.creer(HttpStatus.CONFLICT, "CONFLIT_UNICITE"));
                }
                if (Contraintes.SQLSTATE_EXCLUSION.equals(s.getSQLState()) && Contraintes.CRENEAU.equals(Contraintes.nom(s))) {
                    ProblemDetail p = Problemes.creer(HttpStatus.CONFLICT, "CRENEAU_OCCUPE");
                    p.setProperty("conflits", List.of());
                    return reponse(p);
                }
                if (Contraintes.SQLSTATE_CHECK.equals(s.getSQLState())) {
                    return reponse(Problemes.validation(List.of(champDeContrainte(Contraintes.nom(s)))));
                }
            }
        }
        LOG.error("Violation d'intégrité : {}", ex.getClass().getName());
        return reponse(Problemes.creer(HttpStatus.INTERNAL_SERVER_ERROR, "ERREUR_INTERNE"));
    }

    /** Champ du contrat qui correspond à un CHECK de la base (filet : les services valident avant d'écrire). */
    static ErreurChamp champDeContrainte(String contrainte) {
        if (contrainte == null) return new ErreurChamp("corps", "INVALID");
        return switch (contrainte) {
            case "ck_cabinet_duree_defaut" -> new ErreurChamp("dureeSeanceDefautMinutes", "OUT_OF_RANGE");
            case "ck_serie_duree", "ck_rdv_fin_apres_debut" -> new ErreurChamp("dureeMinutes", "OUT_OF_RANGE");
            case "ck_serie_nombre" -> new ErreurChamp("nombre", "OUT_OF_RANGE");
            case "ck_pec_bureau" -> new ErreurChamp("bureauCnam", "REQUIRED");
            case "ck_pec_annee" -> new ErreurChamp("annee", "OUT_OF_RANGE");
            case "ck_pec_numero" -> new ErreurChamp("numeroOrdre", "OUT_OF_RANGE");
            case "ck_pec_prescrites" -> new ErreurChamp("nbPrescrites", "OUT_OF_RANGE");
            case "ck_pec_autorisees" -> new ErreurChamp("nbAutorisees", "OUT_OF_RANGE");
            case "ck_pec_tarif" -> new ErreurChamp("tarifCnamMillimes", "OUT_OF_RANGE");
            case "ck_pec_frequence" -> new ErreurChamp("frequenceParSemaine", "OUT_OF_RANGE");
            case "ck_pec_qualite" -> new ErreurChamp("qualite", "INVALID_FORMAT");
            case "ck_cabinet_tva" -> new ErreurChamp("tauxTvaBp", "OUT_OF_RANGE");
            case "ck_cabinet_tarif" -> new ErreurChamp("tarifSeanceDefautMillimes", "OUT_OF_RANGE");
            case "ck_declaration_bureau" -> new ErreurChamp("bureauCnam", "REQUIRED");
            case "ck_cabinet_seuil_declaration" -> new ErreurChamp("seuilAlerteDeclarationJours", "OUT_OF_RANGE");
            case "ck_jour_ferie_jour" -> new ErreurChamp("jour", "OUT_OF_RANGE");
            case "ck_jour_ferie_libelle" -> new ErreurChamp("libelle", "REQUIRED");
            default -> new ErreurChamp("corps", "INVALID");
        };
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
