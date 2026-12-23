package tn.kine.audit.service;

import java.time.Instant;
import java.util.UUID;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;

public record EntreeAudit(UUID id, Instant occurredAt, UUID utilisateurId, String utilisateurNom, AuditAction action,
                          TypeRessource ressourceType, UUID ressourceId, String ressourceLibelle, UUID patientId, String ip) {}
