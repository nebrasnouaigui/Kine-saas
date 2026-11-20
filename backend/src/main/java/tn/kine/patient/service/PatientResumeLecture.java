package tn.kine.patient.service;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Interface publique du module patient pour les autres modules (S3 agenda, S4 PEC, S6a encaissement) : aucune entité exposée (ADR-001).
 * Toutes les lectures sont limitées au cabinet courant ({@code TenantContext}) ; un identifiant d'un autre cabinet, inconnu ou
 * ARCHIVÉ donne un résultat vide (« patient indisponible »).
 */
public interface PatientResumeLecture {

    Optional<PatientResume> resume(UUID id);

    /** Les identifiants absents (inconnus, archivés, autre cabinet) n'apparaissent pas dans la carte. */
    Map<UUID, PatientResume> resumes(Collection<UUID> ids);

    Optional<PatientPourPec> pourPec(UUID id);
}
