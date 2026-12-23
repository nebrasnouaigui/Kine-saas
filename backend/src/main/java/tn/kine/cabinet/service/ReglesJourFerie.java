package tn.kine.cabinet.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;

/** Règles de validation d'un jour férié du cabinet (S3b), pures : libellé rogné de 1 à 80 caractères, jour entre 2000 et 2100, période de lecture bornée. */
public final class ReglesJourFerie {

    public static final int LIBELLE_MAX = 80;
    public static final LocalDate JOUR_MIN = LocalDate.of(2000, 1, 1);
    public static final LocalDate JOUR_MAX = LocalDate.of(2100, 12, 31);
    public static final int PERIODE_MAX_JOURS = 366;

    private ReglesJourFerie() {}

    /** Rogne puis valide : nul ou vide = REQUIRED ; plus de 80 CARACTÈRES (points de code, comme VARCHAR(80)) = INVALID_LENGTH. */
    public static String normaliserLibelle(String libelle) {
        String rogne = libelle == null ? "" : libelle.strip();
        if (rogne.isEmpty()) throw new ValidationMetier("libelle", "REQUIRED");
        if (rogne.codePointCount(0, rogne.length()) > LIBELLE_MAX) throw new ValidationMetier("libelle", "INVALID_LENGTH");
        return rogne;
    }

    public static LocalDate verifierJour(LocalDate jour) {
        if (jour == null) throw new ValidationMetier("jour", "REQUIRED");
        if (jour.isBefore(JOUR_MIN) || jour.isAfter(JOUR_MAX)) throw new ValidationMetier("jour", "OUT_OF_RANGE");
        return jour;
    }

    /** {@code from <= to} et écart d'au plus 366 jours, sinon OUT_OF_RANGE sur {@code to}. */
    public static void verifierPeriode(LocalDate from, LocalDate to) {
        if (from == null) throw new ValidationMetier("from", "REQUIRED");
        if (to == null) throw new ValidationMetier("to", "REQUIRED");
        if (to.isBefore(from) || ChronoUnit.DAYS.between(from, to) > PERIODE_MAX_JOURS) throw new ValidationMetier("to", "OUT_OF_RANGE");
    }
}
