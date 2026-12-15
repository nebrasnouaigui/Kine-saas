package tn.kine.commun.erreur;

import java.util.List;
import java.util.Map;

/** Exceptions métier traduites en problem+json par {@link ApiExceptionHandler}. */
public final class Exceptions {
    private Exceptions() {}

    public record ErreurChamp(String field, String code, Map<String, Object> params) {
        public ErreurChamp(String field, String code) {
            this(field, code, Map.of());
        }
    }

    /** 404 : inexistante ou appartenant à un autre cabinet (on ne distingue pas, ADR-002). */
    public static class RessourceIntrouvable extends RuntimeException {
        public RessourceIntrouvable() {
            super("ressource introuvable");
        }
    }

    public static class Conflit extends RuntimeException {
        private final String code;

        public Conflit(String code) {
            super(code);
            this.code = code;
        }

        public String code() { return code; }
    }

    /** 409 avec extensions écrites à la racine du problem+json (par exemple DOUBLON_PATIENT : patientsExistants, champsEnDoublon). */
    public static class ConflitAvecDetails extends Conflit {
        private final transient Map<String, Object> extensions;

        public ConflitAvecDetails(String code, Map<String, Object> extensions) {
            super(code);
            this.extensions = Map.copyOf(extensions);
        }

        public Map<String, Object> extensions() { return extensions; }
    }

    public static class ValidationMetier extends RuntimeException {
        private final transient List<ErreurChamp> erreurs;

        public ValidationMetier(List<ErreurChamp> erreurs) {
            super("validation");
            this.erreurs = erreurs;
        }

        public ValidationMetier(String champ, String code) {
            this(List.of(new ErreurChamp(champ, code)));
        }

        public List<ErreurChamp> erreurs() { return erreurs; }
    }

    /** 401 générique : identique pour compte inconnu, mauvais mot de passe, compte verrouillé ou inactif. */
    public static class IdentifiantsInvalides extends RuntimeException {
        public IdentifiantsInvalides() {
            super("identifiants invalides");
        }
    }
}
