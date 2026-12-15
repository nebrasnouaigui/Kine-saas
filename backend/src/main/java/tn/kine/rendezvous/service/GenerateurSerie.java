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
import java.util.Map;
import java.util.Set;
import tn.kine.commun.duree.ReglesDuree;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;

/** Fonction pure : paramètres d'une série + fuseau du cabinet => occurrences (début, fin). Aucune dépendance au fuseau de la JVM. */
public final class GenerateurSerie {

    public static final int NOMBRE_MIN = 1;
    public static final int NOMBRE_MAX = 30;

    private GenerateurSerie() {}

    /** Horizon de recherche (ADR-027) : au plus 400 jours après la date de début (incluse), pour qu'une série ne cherche jamais sans fin. */
    public static final int HORIZON_JOURS = 400;

    /** Résultat de la génération avec fériés : occurrences créées et fériés sautés (ceux rencontrés avant la dernière occurrence, un jour demandé). */
    public record Generation(List<Occurrence> occurrences, List<JourFerieSaute> joursFeriesSautes) {}

    /**
     * Génération sans jour férié (comportement de S3, inchangé) : délègue à {@link #genererAvecFeries} avec une carte vide.
     *
     * @param dateDebut première date possible (incluse si elle tombe un des jours demandés)
     * @param jours     jours de la semaine (les doublons sont ignorés)
     * @param heure     heure LOCALE du cabinet
     */
    public static List<Occurrence> generer(LocalDate dateDebut, Collection<DayOfWeek> jours, LocalTime heure, int dureeMinutes, int nombre,
                                           ZoneId fuseau) {
        return genererAvecFeries(dateDebut, jours, heure, dureeMinutes, nombre, fuseau, Map.of(), true).occurrences();
    }

    /**
     * Un jour demandé qui est un férié du cabinet (date LOCALE) est consigné comme sauté et ne compte pas : la série produit toujours
     * {@code nombre} occurrences et se termine plus tard (ADR-027). Avec {@code sauter} faux, les fériés sont ignorés. Si {@code nombre}
     * occurrences ne tiennent pas dans {@link #HORIZON_JOURS} jours : {@code ValidationMetier(joursSemaine, TROP_DE_JOURS_FERIES)}.
     */
    public static Generation genererAvecFeries(LocalDate dateDebut, Collection<DayOfWeek> jours, LocalTime heure, int dureeMinutes, int nombre,
                                               ZoneId fuseau, Map<LocalDate, String> joursFeries, boolean sauter) {
        if (nombre < NOMBRE_MIN || nombre > NOMBRE_MAX) throw new ValidationMetier("nombre", "OUT_OF_RANGE");
        if (jours == null || jours.isEmpty()) throw new ValidationMetier("joursSemaine", "REQUIRED");
        ReglesDuree.verifier(dureeMinutes, ReglesDuree.CHAMP_PAR_DEFAUT);
        Set<DayOfWeek> distincts = EnumSet.copyOf(jours);
        Duration duree = Duration.ofMinutes(dureeMinutes);
        List<Occurrence> resultat = new ArrayList<>(nombre);
        List<JourFerieSaute> sautes = new ArrayList<>();
        LocalDate derniere = dateDebut.plusDays(HORIZON_JOURS);
        for (LocalDate jour = dateDebut; resultat.size() < nombre && !jour.isAfter(derniere); jour = jour.plusDays(1)) {
            if (!distincts.contains(jour.getDayOfWeek())) continue;
            String ferie = sauter ? joursFeries.get(jour) : null;
            if (ferie != null) {
                sautes.add(new JourFerieSaute(jour, ferie));
                continue;
            }
            Instant debut = jour.atTime(heure).atZone(fuseau).toInstant();
            resultat.add(Occurrence.libre(debut, debut.plus(duree)));
        }
        if (resultat.size() < nombre) throw new ValidationMetier("joursSemaine", "TROP_DE_JOURS_FERIES");
        return new Generation(resultat, sautes);
    }
}
