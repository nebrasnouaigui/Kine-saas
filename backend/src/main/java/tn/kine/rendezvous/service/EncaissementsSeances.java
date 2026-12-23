package tn.kine.rendezvous.service;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Port défini par {@code rendezvous}, implémenté par {@code facturation} (D-120) : état de paiement des séances de l'agenda, calculé PAR LOT (requêtes
 * groupées, jamais une par séance), pour le cabinet courant. Une séance sans créance OUVERTE n'apparaît pas dans la carte. Une seule implémentation (R9).
 */
public interface EncaissementsSeances {

    Map<UUID, EncaissementResume> resumes(Collection<UUID> rendezVousIds);
}
