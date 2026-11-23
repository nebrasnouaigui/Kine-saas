package tn.kine.facturation.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.TenantId;

/**
 * Ligne d'une facture CNAM : la séance qu'elle couvre, son montant (ligne de la base) et son jour local du cabinet (S6b, ADR-029 point 5). AJOUT SEUL, sauf
 * {@code liberee} : l'avoir de la facture libère ses lignes, la séance peut alors figurer sur une nouvelle facture ({@code ux_facture_seance_active}). Le rôle
 * SQL n'a d'ailleurs que {@code UPDATE (liberee)}. Le cabinet est posé et filtré par Hibernate ({@code @TenantId}). Aucun montant dans {@code toString()}.
 */
@Entity
@Table(name = "facture_seance")
public class FactureSeance {

    @Id private UUID id;
    @TenantId @Column(name = "cabinet_id", nullable = false, updatable = false) private UUID cabinetId;
    @Column(name = "facture_id", nullable = false, updatable = false) private UUID factureId;
    @Column(name = "rendez_vous_id", nullable = false, updatable = false) private UUID rendezVousId;
    @Column(name = "patient_id", nullable = false, updatable = false) private UUID patientId;
    @Column(nullable = false, updatable = false) private short rang;
    @Column(name = "date_seance", nullable = false, updatable = false) private LocalDate dateSeance;
    @Column(name = "montant_ttc_millimes", nullable = false, updatable = false) private long montantTtcMillimes;
    @Column(nullable = false) private boolean liberee;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;

    protected FactureSeance() {}

    public static FactureSeance de(UUID id, UUID factureId, UUID rendezVousId, UUID patientId, int rang, LocalDate dateSeance, long montantTtcMillimes,
                                   Instant maintenant) {
        FactureSeance l = new FactureSeance();
        l.id = id;
        l.factureId = factureId;
        l.rendezVousId = rendezVousId;
        l.patientId = patientId;
        l.rang = (short) rang;
        l.dateSeance = dateSeance;
        l.montantTtcMillimes = montantTtcMillimes;
        l.liberee = false;
        l.createdAt = maintenant;
        return l;
    }

    /** Seul changement permis : l'avoir de la facture libère la séance. */
    public void liberer() {
        this.liberee = true;
    }

    @Override public String toString() { return "FactureSeance[" + id + "]"; }

    public UUID getId() { return id; }
    public UUID getCabinetId() { return cabinetId; }
    public UUID getFactureId() { return factureId; }
    public UUID getRendezVousId() { return rendezVousId; }
    public UUID getPatientId() { return patientId; }
    public int getRang() { return rang; }
    public LocalDate getDateSeance() { return dateSeance; }
    public long getMontantTtcMillimes() { return montantTtcMillimes; }
    public boolean isLiberee() { return liberee; }
}
