package tn.kine.rendezvous.domain;

import java.time.Instant;
import java.util.UUID;

/** Projection de lecture d'une séance (aucune entité chargée : valeurs fraîches à chaque requête). Sert l'encaissement (S6a). Aucune donnée de santé. */
public record SeanceLigne(UUID id, UUID patientId, StatutRendezVous statut, UUID pecId, boolean horsAccord, Instant debut) {
    @Override public String toString() { return "SeanceLigne[" + id + "]"; }
}
