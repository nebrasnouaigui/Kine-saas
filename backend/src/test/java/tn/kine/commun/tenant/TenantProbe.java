package tn.kine.commun.tenant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.TenantId;

/** Entité de test portant @TenantId, modèle des futures entités métier (patient, rendez-vous...). */
@Entity
@Table(name = "tenant_probe")
public class TenantProbe {
    @Id private UUID id = UUID.randomUUID();
    @TenantId @Column(name = "cabinet_id", nullable = false, updatable = false) private UUID cabinetId;
    @Column(nullable = false) private String valeur;

    protected TenantProbe() {}

    public TenantProbe(String valeur) { this.valeur = valeur; }

    /** Constructeur de test : entité "détachée" avec un id imposé. */
    public TenantProbe(UUID id, String valeur) { this.id = id; this.valeur = valeur; }

    public UUID getId() { return id; }
    public UUID getCabinetId() { return cabinetId; }
    public String getValeur() { return valeur; }
}
