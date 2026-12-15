package tn.kine.rendezvous.service;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;

/**
 * Dates RELATIVES des séries de démonstration (plan S3 section 4) : calcule la date de début d'une série pour qu'EXACTEMENT {@code passees}
 * de ses séances soient avant {@code maintenant} et les autres à venir (une séance exactement à l'instant présent est à venir). Ainsi les
 * compteurs de S4 et de S6a sont identiques quel que soit le jour du lancement. Fonction pure, indépendante du fuseau de la JVM.
 */
final class DemoCalendrier {

    private static final int GARDE_JOURS = 400; // bornes de boucle : une semaine suffit, aucune boucle infinie possible

    private DemoCalendrier() {}

    static LocalDate dateDebut(Instant maintenant, ZoneId fuseau, Collection<DayOfWeek> jours, LocalTime heure, int passees) {
        if (jours == null || jours.isEmpty()) throw new IllegalArgumentException("aucun jour");
        if (passees < 0) throw new IllegalArgumentException("passees < 0");
        Set<DayOfWeek> jour = EnumSet.copyOf(jours);
        LocalDate aujourdhui = maintenant.atZone(fuseau).toLocalDate();
        if (passees == 0) {
            for (int i = 0; i < GARDE_JOURS; i++) {
                LocalDate d = aujourdhui.plusDays(i);
                if (jour.contains(d.getDayOfWeek()) && !instant(d, heure, fuseau).isBefore(maintenant)) return d;
            }
        } else {
            int trouvees = 0;
            for (int i = 0; i < GARDE_JOURS * passees; i++) {
                LocalDate d = aujourdhui.minusDays(i);
                if (jour.contains(d.getDayOfWeek()) && instant(d, heure, fuseau).isBefore(maintenant) && ++trouvees == passees) return d;
            }
        }
        throw new IllegalStateException("date de début introuvable");
    }

    private static Instant instant(LocalDate jour, LocalTime heure, ZoneId fuseau) {
        return jour.atTime(heure).atZone(fuseau).toInstant();
    }
}
