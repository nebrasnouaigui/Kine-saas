package tn.kine.audit.service;

import java.time.ZoneId;
import java.util.UUID;

/**
 * Port implémenté par le module cabinet : fuseau horaire d'un cabinet (ADR-009). Il inverse la dépendance : le module cabinet audite
 * ses propres modifications (donc dépend de {@code audit.service}), et le journal n'a plus besoin du module cabinet.
 * Un cabinet inconnu donne Africa/Tunis (le fuseau par défaut du produit).
 */
public interface FuseauCabinet {
    ZoneId fuseau(UUID cabinetId);
}
