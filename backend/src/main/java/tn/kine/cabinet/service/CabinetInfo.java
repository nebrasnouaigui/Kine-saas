package tn.kine.cabinet.service;

import java.util.UUID;

/** Vue publique d'un cabinet pour les autres modules (ADR-001 : on passe par le service, jamais par l'entité). */
public record CabinetInfo(UUID id, String nom, String fuseau, boolean actif) {}
