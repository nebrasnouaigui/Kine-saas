package tn.kine.patient.service;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import tn.kine.patient.ChampManquant;

/**
 * Résumé d'un patient, vue publique du module (ADR-001 : aucune entité exposée) : jamais de pièce ni d'affiliation.
 * Sérialisé tel quel dans le 409 DOUBLON_PATIENT ({@code patientsExistants}). {@code toString()} ne révèle rien.
 */
public record PatientResume(UUID id, String nom, String prenom, String telephone, LocalDate dateNaissance,
                            boolean consentementRecueilli, List<ChampManquant> champsManquants) {
    @Override public String toString() { return "PatientResume[" + id + "]"; }
}
