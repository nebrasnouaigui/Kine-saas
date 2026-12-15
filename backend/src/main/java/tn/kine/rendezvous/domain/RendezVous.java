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
    /** PEC rattachée (S4) : nulle pour un patient hors CNAM ou une PEC pas encore reçue ; se pose et se retire après coup (S4-19). */
    @Column(name = "pec_id") private UUID pecId;
    /** Séance EFFECTUE au-delà de l'accord, confirmée (ADR-024) ; toujours faux hors EFFECTUE ou sans PEC (CHECK de la base). */
    @Column(name = "hors_accord", nullable = false) private boolean horsAccord;
    @Column(nullable = false) private Instant debut;
    @Column(nullable = false) private Instant fin;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private StatutRendezVous statut;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version private Long version;

    protected RendezVous() {}

    /** Identifiant imposé : réservé au jeu de démonstration (le reste du code passe par {@link #planifier}). */
    public static RendezVous planifier(UUID id, UUID patientId, UUID praticienId, UUID serieId, Instant debut, Instant fin, Instant maintenant) {
        return planifier(id, patientId, praticienId, serieId, null, debut, fin, maintenant);
    }

    public static RendezVous planifier(UUID id, UUID patientId, UUID praticienId, UUID serieId, UUID pecId, Instant debut, Instant fin, Instant maintenant) {
        RendezVous r = new RendezVous();
        r.pecId = pecId;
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
        return planifier(UUID.randomUUID(), patientId, praticienId, serieId, null, debut, fin, maintenant);
    }

    public static RendezVous planifierAvecPec(UUID patientId, UUID praticienId, UUID serieId, UUID pecId, Instant debut, Instant fin, Instant maintenant) {
        return planifier(UUID.randomUUID(), patientId, praticienId, serieId, pecId, debut, fin, maintenant);
    }

    /** Déplace, change la durée (via {@code fin}) et/ou réaffecte CE rendez-vous ; la série n'est jamais touchée. */
    public void replanifier(Instant nouveauDebut, Instant nouvelleFin, UUID nouveauPraticienId, Instant maintenant) {
        this.debut = nouveauDebut;
        this.fin = nouvelleFin;
        this.praticienId = nouveauPraticienId;
        this.updatedAt = maintenant;
    }

    public void changerStatut(StatutRendezVous nouveau, Instant maintenant) {
        changerStatut(nouveau, false, maintenant);
    }

    /** {@code horsAccord} n'est retenu qu'en entrant en EFFECTUE ; quitter EFFECTUE le remet toujours à faux (ADR-024 point 3). */
    public void changerStatut(StatutRendezVous nouveau, boolean horsAccord, Instant maintenant) {
        this.statut = nouveau;
        this.horsAccord = nouveau == StatutRendezVous.EFFECTUE && pecId != null && horsAccord;
        this.updatedAt = maintenant;
    }

    /** Rattache à une PEC (même patient, vérifié par le port et la clé composite) ; {@code horsAccord} seulement pour un rendez-vous EFFECTUE. */
    public void rattacher(UUID nouvellePecId, boolean horsAccord, Instant maintenant) {
        this.pecId = nouvellePecId;
        this.horsAccord = statut == StatutRendezVous.EFFECTUE && horsAccord;
        this.updatedAt = maintenant;
    }

    /** Détache de la PEC : {@code pec_id} NULL ET {@code hors_accord} faux (la contrainte de la base l'exige). */
    public void detacher(Instant maintenant) {
        this.pecId = null;
        this.horsAccord = false;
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
    public UUID getPecId() { return pecId; }
    public boolean isHorsAccord() { return horsAccord; }
    public Instant getDebut() { return debut; }
    public Instant getFin() { return fin; }
    public StatutRendezVous getStatut() { return statut; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Long getVersion() { return version; }
}
