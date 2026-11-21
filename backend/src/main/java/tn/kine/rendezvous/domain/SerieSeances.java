package tn.kine.rendezvous.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.hibernate.annotations.TenantId;

/**
 * Série de séances : trace des paramètres de création (jamais modifiée ensuite, sauf sa PEC indicative : un déplacement ou un changement de
 * durée ne touche que le rendez-vous concerné ; seule {@code pec_id} est modifiable, par droit SQL de colonne, S4-19). {@code dureeMinutes} est la durée RÉSOLUE à la création (ADR-022).
 */
@Entity
@Table(name = "serie_seances")
public class SerieSeances {

    @Id private UUID id;
    @TenantId @Column(name = "cabinet_id", nullable = false, updatable = false) private UUID cabinetId;
    @Column(name = "patient_id", nullable = false, updatable = false) private UUID patientId;
    @Column(name = "praticien_id", nullable = false, updatable = false) private UUID praticienId;
    @Column(nullable = false, updatable = false) private short nombre;
    @Column(name = "jours_semaine", nullable = false, updatable = false) private String joursSemaine;
    @Column(name = "heure_debut", nullable = false, updatable = false) private LocalTime heureDebut;
    @Column(name = "duree_minutes", nullable = false, updatable = false) private int dureeMinutes;
    @Column(name = "date_debut", nullable = false, updatable = false) private LocalDate dateDebut;
    @Column(name = "created_by", nullable = false, updatable = false) private UUID createdBy;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    /** SEULE colonne modifiable (droit SQL par colonne, V4) : PEC indicative de la série, posée à la création ou par un rattachement après coup. */
    @Column(name = "pec_id") private UUID pecId;

    protected SerieSeances() {}

    public SerieSeances(UUID patientId, UUID praticienId, int nombre, Set<DayOfWeek> jours, LocalTime heureDebut, int dureeMinutes,
                        LocalDate dateDebut, UUID createdBy, Instant maintenant) {
        this(patientId, praticienId, nombre, jours, heureDebut, dureeMinutes, dateDebut, createdBy, maintenant, null);
    }

    public SerieSeances(UUID patientId, UUID praticienId, int nombre, Set<DayOfWeek> jours, LocalTime heureDebut, int dureeMinutes,
                        LocalDate dateDebut, UUID createdBy, Instant maintenant, UUID pecId) {
        this.pecId = pecId;
        this.id = UUID.randomUUID();
        this.patientId = patientId;
        this.praticienId = praticienId;
        this.nombre = (short) nombre;
        this.joursSemaine = jours.stream().sorted().map(Enum::name).collect(Collectors.joining(","));
        this.heureDebut = heureDebut;
        this.dureeMinutes = dureeMinutes;
        this.dateDebut = dateDebut;
        this.createdBy = createdBy;
        this.createdAt = maintenant;
    }

    public void rattacher(UUID nouvellePecId) {
        this.pecId = nouvellePecId;
    }

    public Set<DayOfWeek> jours() {
        Set<DayOfWeek> r = EnumSet.noneOf(DayOfWeek.class);
        Arrays.stream(joursSemaine.split(",")).map(DayOfWeek::valueOf).forEach(r::add);
        return r;
    }

    @Override public String toString() { return "SerieSeances[" + id + "]"; }

    public UUID getId() { return id; }
    public UUID getCabinetId() { return cabinetId; }
    public UUID getPatientId() { return patientId; }
    public UUID getPecId() { return pecId; }
    public UUID getPraticienId() { return praticienId; }
    public int getNombre() { return nombre; }
    public LocalTime getHeureDebut() { return heureDebut; }
    public int getDureeMinutes() { return dureeMinutes; }
    public LocalDate getDateDebut() { return dateDebut; }
}
