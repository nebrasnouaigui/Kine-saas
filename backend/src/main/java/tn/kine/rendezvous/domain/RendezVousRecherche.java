package tn.kine.rendezvous.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Seule liste de rendez-vous d'une période : le cabinet est un paramètre OBLIGATOIRE (en plus du filtre {@code @TenantId}).
 * Rendez-vous dont le DÉBUT est dans {@code [debutInclus, finExclue)}, triés par début puis identifiant.
 *
 * @param praticienId    nul = tous les praticiens du cabinet
 * @param patientId      nul = tous les patients
 * @param inclureInactifs vrai : ABSENT et ANNULE inclus
 */
public interface RendezVousRecherche {
    List<RendezVous> parPeriode(UUID cabinetId, Instant debutInclus, Instant finExclue, UUID praticienId, UUID patientId, boolean inclureInactifs);
}
