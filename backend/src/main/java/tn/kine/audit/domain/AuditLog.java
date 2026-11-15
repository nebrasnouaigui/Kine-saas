package tn.kine.audit.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;

/** Ligne du journal : ajout seul (le rôle SQL applicatif n'a pas UPDATE/DELETE). Sans {@code @TenantId} : ADR-002. */
@Entity
@Table(name = "audit_log")
public class AuditLog implements Persistable<UUID> {

    @Id private UUID id;
    @Column(name = "cabinet_id", nullable = false, updatable = false) private UUID cabinetId;
    @Column(name = "utilisateur_id", updatable = false) private UUID utilisateurId;
    @Enumerated(EnumType.STRING) @Column(nullable = false, updatable = false) private AuditAction action;
    @Enumerated(EnumType.STRING) @Column(name = "ressource_type", updatable = false) private TypeRessource ressourceType;
    @Column(name = "ressource_id", updatable = false) private UUID ressourceId;
    @Column(name = "patient_id", updatable = false) private UUID patientId;
    @Column(name = "occurred_at", nullable = false, updatable = false) private Instant occurredAt;
    @Column(updatable = false) private String ip;
    @Column(name = "request_id", updatable = false) private String requestId;
    @JdbcTypeCode(SqlTypes.JSON) @Column(columnDefinition = "jsonb", updatable = false) private Map<String, Object> details;

    @Transient private boolean nouveau = true;

    protected AuditLog() {}

    public AuditLog(UUID cabinetId, UUID utilisateurId, AuditAction action, TypeRessource ressourceType, UUID ressourceId,
                    UUID patientId, Instant occurredAt, String ip, String requestId, Map<String, Object> details) {
        this.id = UUID.randomUUID();
        this.cabinetId = cabinetId;
        this.utilisateurId = utilisateurId;
        this.action = action;
        this.ressourceType = ressourceType;
        this.ressourceId = ressourceId;
        this.patientId = patientId;
        this.occurredAt = occurredAt;
        this.ip = ip;
        this.requestId = requestId;
        this.details = details;
    }

    @Override public UUID getId() { return id; }
    @Override public boolean isNew() { return nouveau; }

    @PostLoad
    @PostPersist
    void marquerPersiste() { this.nouveau = false; }

    public UUID getCabinetId() { return cabinetId; }
    public UUID getUtilisateurId() { return utilisateurId; }
    public AuditAction getAction() { return action; }
    public TypeRessource getRessourceType() { return ressourceType; }
    public UUID getRessourceId() { return ressourceId; }
    public UUID getPatientId() { return patientId; }
    public Instant getOccurredAt() { return occurredAt; }
    public String getIp() { return ip; }
}
