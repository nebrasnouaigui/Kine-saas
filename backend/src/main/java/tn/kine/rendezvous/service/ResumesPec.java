package tn.kine.rendezvous.service;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Port défini par {@code rendezvous}, implémenté par {@code priseencharge} (ADR-024 point 7) : résumés de PEC pour la pastille de l'agenda,
 * calculés PAR LOT (une requête groupée par page, pas de N+1). Une PEC absente du cabinet n'apparaît pas dans la carte. Une seule
 * implémentation (règle R9).
 */
public interface ResumesPec {

    Map<UUID, ResumePec> resumes(Collection<UUID> pecIds);
}
