package tn.kine.cabinet.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Le tenant lui-même : pas de {@code @TenantId} (ADR-002). */
@Entity
@Table(name = "cabinet")
public class Cabinet {

    @Id private UUID id;
    @Column(nullable = false) private String nom;
    @Column(nullable = false) private String fuseau;
    @Column(nullable = false) private boolean actif = true;
    @Column(name = "duree_seance_defaut_minutes", nullable = false) private int dureeSeanceDefautMinutes = 30;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;

    protected Cabinet() {}

    public Cabinet(String nom, String fuseau, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.nom = nom;
        this.fuseau = fuseau;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public String getNom() { return nom; }
    public String getFuseau() { return fuseau; }
    public boolean isActif() { return actif; }
    public int getDureeSeanceDefautMinutes() { return dureeSeanceDefautMinutes; }

    /** La validation des bornes est faite par le service (ReglesDuree) ; le CHECK de la base est le filet. */
    public void definirDureeSeanceDefautMinutes(int minutes) { this.dureeSeanceDefautMinutes = minutes; }
}
