package tn.kine.utilisateur.service;

import java.util.Optional;

/** Politique ADR-004 : 12 caractères minimum, différent de l'e-mail. */
public final class PolitiqueMotDePasse {

    public static final int LONGUEUR_MIN = 12;

    private PolitiqueMotDePasse() {}

    /** @return le code d'erreur de champ, ou vide si le mot de passe est conforme. */
    public static Optional<String> verifier(String motDePasse, String email) {
        if (motDePasse == null || motDePasse.length() < LONGUEUR_MIN) {
            return Optional.of("TROP_COURT");
        }
        if (email != null && motDePasse.equalsIgnoreCase(email.trim())) {
            return Optional.of("EGAL_EMAIL");
        }
        return Optional.empty();
    }
}
