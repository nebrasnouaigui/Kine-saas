package tn.kine.rendezvous.service;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import tn.kine.rendezvous.domain.StatutRendezVous;

/**
 * Fonction pure : occurrences x rendez-vous existants => occurrences marquées. MÊME sémantique que la contrainte
 * {@code ex_rendez_vous_creneau} (ADR-022) : par praticien, statuts PLANIFIE et EFFECTUE seulement, intervalles semi-ouverts
 * [debut, fin) ; {@code a.debut < b.fin ET b.debut < a.fin}.
 */
public final class DetecteurConflits {

    /** Vue minimale d'un rendez-vous existant (aucune donnée de patient). */
    public record RdvExistant(UUID praticienId, Instant debut, Instant fin, StatutRendezVous statut) {}

    private DetecteurConflits() {}

    public static boolean seChevauchent(Instant debutA, Instant finA, Instant debutB, Instant finB) {
        return debutA.isBefore(finB) && debutB.isBefore(finA);
    }

    public static List<Occurrence> marquer(UUID praticienId, List<Occurrence> occurrences, Collection<RdvExistant> existants) {
        List<RdvExistant> pertinents = existants.stream()
                .filter(e -> e.praticienId().equals(praticienId) && e.statut().occupeLeCreneau()).toList();
        return occurrences.stream()
                .map(o -> o.avecConflit(pertinents.stream().anyMatch(e -> seChevauchent(o.debut(), o.fin(), e.debut(), e.fin()))))
                .toList();
    }

    public static int compter(List<Occurrence> occurrences) {
        return (int) occurrences.stream().filter(Occurrence::conflit).count();
    }
}
