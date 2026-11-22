package tn.kine.facturation.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.TenantId;

/**
 * Reçu numéroté d'un paiement d'un patient AVEC PEC (document non fiscal provisoire, QO-49). Toutes les colonnes sont {@code updatable = false} SAUF
 * {@code statut} (EMIS vers ANNULE quand le paiement est annulé ; le numéro reste utilisé) ; le rôle SQL n'a d'ailleurs que {@code UPDATE (statut)}.
 * Le cabinet est posé et filtré par Hibernate ({@code @TenantId}). Aucun montant ni donnée de patient dans {@code toString()}.
 */
@Entity
@Table(name = "recu")
public class Recu {

    @Id private UUID id;
    @TenantId @Column(name = "cabinet_id", nullable = false, updatable = false) private UUID cabinetId;
    @Column(name = "paiement_id", nullable = false, updatable = false) private UUID paiementId;
    @Column(nullable = false, updatable = false) private short annee;
    @Column(nullable = false, updatable = false) private int numero;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private StatutRecu statut;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;

    protected Recu() {}

    public static Recu emettre(UUID id, UUID paiementId, int annee, int numero, Instant maintenant) {
        Recu r = new Recu();
        r.id = id;
        r.paiementId = paiementId;
        r.annee = (short) annee;
        r.numero = numero;
        r.statut = StatutRecu.EMIS;
        r.createdAt = maintenant;
        return r;
    }

    /** Seul changement permis : le paiement du reçu est annulé. */
    public void annuler() {
        this.statut = StatutRecu.ANNULE;
    }

    @Override public String toString() { return "Recu[" + id + "]"; }

    public UUID getId() { return id; }
    public UUID getCabinetId() { return cabinetId; }
    public UUID getPaiementId() { return paiementId; }
    public int getAnnee() { return annee; }
    public int getNumero() { return numero; }
    public StatutRecu getStatut() { return statut; }
    public Instant getCreatedAt() { return createdAt; }
}
