package tn.kine.rendezvous.service;

import java.util.UUID;

/**
 * Résumé de PEC pour la pastille de l'agenda : code, statut d'accord (texte, {@code rendezvous} ne connaît pas l'énumération de la PEC),
 * séances restantes (nul tant que l'accord est en attente) et alerte. Aucun n° d'assuré.
 */
public record ResumePec(UUID id, String code, String statutAccord, Integer restantes, boolean alerte) {
    @Override public String toString() { return "ResumePec[" + id + "]"; }
}
