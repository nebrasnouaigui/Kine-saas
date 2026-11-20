package tn.kine.rendezvous.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/**
 * Paramètres d'une série demandée. {@code praticienId} et {@code dureeMinutes} sont facultatifs (praticien résolu par
 * {@code PraticienResolver} ; durée par défaut du cabinet). L'heure est LOCALE au cabinet.
 */
public record DemandeSerie(UUID patientId, UUID praticienId, int nombre, List<DayOfWeek> jours, LocalTime heureDebut, Integer dureeMinutes,
                           LocalDate dateDebut) {
    @Override public String toString() { return "DemandeSerie[patient " + patientId + "]"; }
}
