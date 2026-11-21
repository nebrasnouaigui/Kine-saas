package tn.kine.cabinet.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.TenantId;

/**
 * Jour férié propre à un cabinet (S3b, ADR-027) : date LOCALE du cabinet et libellé saisis à la main. Jamais modifié (aucun setter, toutes les
 * colonnes {@code updatable = false}, pas d'UPDATE pour le rôle SQL) ; supprimé physiquement et audité. Le cabinet est posé et filtré par
 * Hibernate ({@code @TenantId}, ADR-002). {@code toString()} : l'identifiant seulement.
 */
@Entity
@Table(name = "jour_ferie")
public class JourFerie {

    @Id private UUID id;
    @TenantId @Column(name = "cabinet_id", nullable = false, updatable = false) private UUID cabinetId;
    @Column(nullable = false, updatable = false) private LocalDate jour;
    @Column(nullable = false, updatable = false, length = 80) private String libelle;
    @Column(name = "created_by", nullable = false, updatable = false) private UUID createdBy;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;

    protected JourFerie() {}

    /** Le libellé est déjà normalisé (rogné, 1 à 80 caractères) par {@code ReglesJourFerie}. */
    public JourFerie(LocalDate jour, String libelle, UUID createdBy, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.jour = jour;
        this.libelle = libelle;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getCabinetId() { return cabinetId; }
    public LocalDate getJour() { return jour; }
    public String getLibelle() { return libelle; }
    public UUID getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }

    @Override public String toString() { return "JourFerie[" + id + "]"; }
}
