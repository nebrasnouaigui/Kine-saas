package tn.kine.audit.service;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Port implémenté par le module patient (S2) : résolution par lot « nom prénom » des patients du cabinet, à la lecture
 * du journal (le libellé n'est jamais stocké). Un patient introuvable est simplement absent du résultat.
 */
public interface NomsPatients {
    Map<UUID, String> noms(UUID cabinetId, Collection<UUID> patientIds);
}
