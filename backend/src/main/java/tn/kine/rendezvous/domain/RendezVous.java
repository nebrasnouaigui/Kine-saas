package tn.kine.rendezvous.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.TenantId;

/**
 * Rendez-vous (S3). {@code debut} et {@code fin} sont la SEULE vérité de la durée (ADR-022) ; la durée en minutes est dérivée. Le cabinet
 * est posé et filtré par Hibernate ({@code @TenantId}, ADR-002) ; la base ajoute la contrainte d'exclusion des créneaux par praticien.
 * Aucune donnée de patient dans {@code toString()}.
 */
@Entity
@Table(name = "rendez_vous")
public class RendezVous {

    @Id private UUID id;
    @TenantId @Column(name = "cabinet_id", nullable = false, updatable = false) private UUID cabinetId;
    @Column(name = "patient_id", nullable = false, updatable = false) private UUID patientId;
    @Column(name = "praticien_id", nullable = false) private UUID praticienId;
    @Column(name = "serie_id", updatable = false) private UUID serieId;
    @Column(nullable = false) private Instant debut;
    @Column(nullable = false) private Instant fin;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private StatutRendezVous statut;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version private Long version;

    protected RendezVous() {}

    /** Identifiant imposé : réservé au jeu de démonstration (le reste du code passe par {@link #planifier}). */
    public static RendezVous planifier(UUID id, UUID patientId, UUID praticienId, UUID serieId, Instant debut, Instant fin, Instant maintenant) {
        RendezVous r = new RendezVous();
        r.id = id;
        r.patientId = patientId;
        r.praticienId = praticienId;
        r.serieId = serieId;
        r.debut = debut;
        r.fin = fin;
        r.statut = StatutRendezVous.PLANIFIE;
        r.createdAt = maintenant;
        r.updatedAt = maintenant;
        return r;
    }

    public static RendezVous planifier(UUID patientId, UUID praticienId, UUID serieId, Instant debut, Instant fin, Instant maintenant) {
        return planifier(UUID.randomUUID(), patientId, praticienId, serieId, debut, fin, maintenant);
    }

    /** Déplace, change la durée (via {@code fin}) et/ou réaffecte CE rendez-vous ; la série n'est jamais touchée. */
    public void replanifier(Instant nouveauDebut, Instant nouvelleFin, UUID nouveauPraticienId, Instant maintenant) {
        this.debut = nouveauDebut;
        this.fin = nouvelleFin;
        this.praticienId = nouveauPraticienId;
        this.updatedAt = maintenant;
    }

    public void changerStatut(StatutRendezVous nouveau, Instant maintenant) {
        this.statut = nouveau;
        this.updatedAt = maintenant;
    }

    /** Dérivée de {@code fin - debut} (jamais stockée). */
    public int dureeMinutes() {
        return (int) Duration.between(debut, fin).toMinutes();
    }

    @Override public String toString() { return "RendezVous[" + id + "]"; }

    public UUID getId() { return id; }
    public UUID getCabinetId() { return cabinetId; }
    public UUID getPatientId() { return patientId; }
    public UUID getPraticienId() { return praticienId; }
    public UUID getSerieId() { return serieId; }
    public Instant getDebut() { return debut; }
    public Instant getFin() { return fin; }
    public StatutRendezVous getStatut() { return statut; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Long getVersion() { return version; }
}
