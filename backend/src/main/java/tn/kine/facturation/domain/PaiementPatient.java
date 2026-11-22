package tn.kine.facturation.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.TenantId;

/**
 * Paiement ou annulation de paiement (S6a T4), AJOUT SEUL : aucun setter, toutes les colonnes {@code updatable = false}, et le rôle SQL n'a ni UPDATE ni
 * DELETE sur la table (comme {@code audit_log}). Une annulation est une NOUVELLE ligne de type ANNULATION (même montant et même mode) qui vise le paiement
 * annulé. Le cabinet est posé et filtré par Hibernate ({@code @TenantId}). Aucun montant ni donnée de patient dans {@code toString()}.
 */
@Entity
@Table(name = "paiement_patient")
public class PaiementPatient {

    @Id private UUID id;
    @TenantId @Column(name = "cabinet_id", nullable = false, updatable = false) private UUID cabinetId;
    @Column(name = "encaissement_id", nullable = false, updatable = false) private UUID encaissementId;
    @Enumerated(EnumType.STRING) @Column(nullable = false, updatable = false) private TypePaiement type;
    @Column(name = "montant_millimes", nullable = false, updatable = false) private long montantMillimes;
    @Enumerated(EnumType.STRING) @Column(nullable = false, updatable = false) private ModePaiement mode;
    @Column(name = "date_paiement", nullable = false, updatable = false) private LocalDate datePaiement;
    @Column(name = "annule_paiement_id", updatable = false) private UUID annulePaiementId;
    @Column(name = "cree_par", nullable = false, updatable = false) private UUID creePar;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;

    protected PaiementPatient() {}

    public static PaiementPatient payer(UUID id, UUID encaissementId, long montantMillimes, ModePaiement mode, LocalDate datePaiement, UUID creePar,
                                        Instant maintenant) {
        PaiementPatient p = new PaiementPatient();
        p.id = id;
        p.encaissementId = encaissementId;
        p.type = TypePaiement.PAIEMENT;
        p.montantMillimes = montantMillimes;
        p.mode = mode;
        p.datePaiement = datePaiement;
        p.creePar = creePar;
        p.createdAt = maintenant;
        return p;
    }

    /** Écriture inverse d'un paiement : même montant et même mode, date = jour de la saisie de l'annulation. */
    public static PaiementPatient annulationDe(UUID id, PaiementPatient paiement, LocalDate datePaiement, UUID creePar, Instant maintenant) {
        PaiementPatient p = payer(id, paiement.encaissementId, paiement.montantMillimes, paiement.mode, datePaiement, creePar, maintenant);
        p.type = TypePaiement.ANNULATION;
        p.annulePaiementId = paiement.id;
        return p;
    }

    @Override public String toString() { return "PaiementPatient[" + id + "]"; }

    public UUID getId() { return id; }
    public UUID getCabinetId() { return cabinetId; }
    public UUID getEncaissementId() { return encaissementId; }
    public TypePaiement getType() { return type; }
    public long getMontantMillimes() { return montantMillimes; }
    public ModePaiement getMode() { return mode; }
    public LocalDate getDatePaiement() { return datePaiement; }
    public UUID getAnnulePaiementId() { return annulePaiementId; }
    public UUID getCreePar() { return creePar; }
    public Instant getCreatedAt() { return createdAt; }
}
