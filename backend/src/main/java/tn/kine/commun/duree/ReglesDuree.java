package tn.kine.commun.duree;

import tn.kine.commun.erreur.Exceptions.ValidationMetier;

/**
 * Règle unique de durée d'une séance (ADR-022) : bornes de 5 à 480 minutes, résolution « requête puis défaut du cabinet ». Placée dans
 * {@code commun} (et non dans le module rendez-vous) parce que le module cabinet l'applique aussi à la durée par défaut, sans
 * dépendre du module rendez-vous (qui dépend déjà de lui). Un changement de borne = une constante ici, un test, et rien d'autre
 * (les CHECK de la base sont volontairement larges et identiques).
 */
public final class ReglesDuree {

    public static final int MIN_MINUTES = 5;
    public static final int MAX_MINUTES = 480;
    public static final String CHAMP_PAR_DEFAUT = "dureeMinutes";

    private ReglesDuree() {}

    public static boolean valide(int minutes) {
        return minutes >= MIN_MINUTES && minutes <= MAX_MINUTES;
    }

    /** @return la durée si elle est dans les bornes ; sinon {@link ValidationMetier} (champ donné, code OUT_OF_RANGE) */
    public static int verifier(int minutes, String champ) {
        if (!valide(minutes)) throw new ValidationMetier(champ, "OUT_OF_RANGE");
        return minutes;
    }

    /** Durée demandée si elle est fournie (et valide), sinon durée par défaut du cabinet. */
    public static int resoudre(Integer demandee, int defautCabinet) {
        return demandee == null ? defautCabinet : verifier(demandee, CHAMP_PAR_DEFAUT);
    }
}
