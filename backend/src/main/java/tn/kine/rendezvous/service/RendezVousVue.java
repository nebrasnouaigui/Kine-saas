package tn.kine.rendezvous.service;

import java.time.Instant;
import java.util.UUID;
import tn.kine.patient.service.PatientResume;
import tn.kine.rendezvous.domain.StatutRendezVous;
import tn.kine.utilisateur.service.PraticienResume;

/**
 * Vue publique d'un rendez-vous (aucune entité exposée, ADR-001). {@code dureeMinutes} est DÉRIVÉE de {@code fin - debut}. {@code pec} est
 * nul pour un rendez-vous sans PEC. {@code encaissement} est nul sans créance ouverte (D-120). Le patient porte nom et prénom : {@code toString()} ne révèle rien.
 */
public record RendezVousVue(UUID id, UUID serieId, PatientResume patient, PraticienResume praticien, Instant debut, Instant fin,
                            int dureeMinutes, StatutRendezVous statut, ResumePec pec, boolean horsAccord, long version,
                            EncaissementResume encaissement) {
    @Override public String toString() { return "RendezVousVue[" + id + "]"; }
}
