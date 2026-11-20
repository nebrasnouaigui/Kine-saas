package tn.kine.rendezvous.service;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import tn.kine.commun.duree.ReglesDuree;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;

/** Fonction pure : paramètres d'une série + fuseau du cabinet => occurrences (début, fin). Aucune dépendance au fuseau de la JVM. */
public final class GenerateurSerie {

    public static final int NOMBRE_MIN = 1;
    public static final int NOMBRE_MAX = 30;

    private GenerateurSerie() {}

    /**
     * @param dateDebut première date possible (incluse si elle tombe un des jours demandés)
     * @param jours     jours de la semaine (les doublons sont ignorés)
     * @param heure     heure LOCALE du cabinet
     */
    public static List<Occurrence> generer(LocalDate dateDebut, Collection<DayOfWeek> jours, LocalTime heure, int dureeMinutes, int nombre,
                                           ZoneId fuseau) {
        if (nombre < NOMBRE_MIN || nombre > NOMBRE_MAX) throw new ValidationMetier("nombre", "OUT_OF_RANGE");
        if (jours == null || jours.isEmpty()) throw new ValidationMetier("joursSemaine", "REQUIRED");
        ReglesDuree.verifier(dureeMinutes, ReglesDuree.CHAMP_PAR_DEFAUT);
        Set<DayOfWeek> distincts = EnumSet.copyOf(jours);
        Duration duree = Duration.ofMinutes(dureeMinutes);
        List<Occurrence> resultat = new ArrayList<>(nombre);
        for (LocalDate jour = dateDebut; resultat.size() < nombre; jour = jour.plusDays(1)) {
            if (!distincts.contains(jour.getDayOfWeek())) continue;
            Instant debut = jour.atTime(heure).atZone(fuseau).toInstant();
            resultat.add(Occurrence.libre(debut, debut.plus(duree)));
        }
        return resultat;
    }
}
