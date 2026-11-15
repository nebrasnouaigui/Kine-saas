package tn.kine.audit.service;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Port implémenté par le module utilisateur : évite une dépendance audit -> utilisateur (ADR-001). */
public interface NomsUtilisateurs {
    Map<UUID, String> noms(UUID cabinetId, Collection<UUID> utilisateurIds);
}
