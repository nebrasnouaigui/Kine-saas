package tn.kine.rendezvous.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/**
 * Paramètres d'une série demandée. {@code praticienId} et {@code dureeMinutes} sont facultatifs (praticien résolu par
 * {@code PraticienResolver} ; durée par défaut du cabinet). {@code pecId} (S4) est facultatif : PEC du même patient qui reçoit la série et
 * tous ses rendez-vous ; ignoré par la simulation. {@code sauterJoursFeries} (S3b, défaut vrai) : les jours fériés du cabinet sont sautés. L'heure est LOCALE au cabinet.
 */
public record DemandeSerie(UUID patientId, UUID praticienId, int nombre, List<DayOfWeek> jours, LocalTime heureDebut, Integer dureeMinutes,
                           LocalDate dateDebut, UUID pecId, boolean sauterJoursFeries) {

    public DemandeSerie(UUID patientId, UUID praticienId, int nombre, List<DayOfWeek> jours, LocalTime heureDebut, Integer dureeMinutes,
                        LocalDate dateDebut, UUID pecId) {
        this(patientId, praticienId, nombre, jours, heureDebut, dureeMinutes, dateDebut, pecId, true);
    }

    public DemandeSerie(UUID patientId, UUID praticienId, int nombre, List<DayOfWeek> jours, LocalTime heureDebut, Integer dureeMinutes,
                        LocalDate dateDebut) {
        this(patientId, praticienId, nombre, jours, heureDebut, dureeMinutes, dateDebut, null, true);
    }

    @Override public String toString() { return "DemandeSerie[patient " + patientId + "]"; }
}
