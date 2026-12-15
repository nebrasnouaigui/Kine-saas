package tn.kine.facturation.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.TenantId;

/**
 * Créance d'UNE séance (S6a, ADR-025) : instantané FIGÉ à l'ouverture du tarif total, de la part CNAM, du reste à charge, de la PEC et du « hors accord ».
 * Un rattachement ultérieur à une PEC ne la modifie jamais (signal calculé « part CNAM à régulariser »). Le cabinet est posé et filtré par Hibernate
 * ({@code @TenantId}). Seuls {@link #rouvrir} (et, plus tard, la correction et l'abandon) modifient l'instantané. Aucune donnée de patient ni montant
 * dans {@code toString()}.
 */
@Entity
@Table(name = "encaissement")
public class Encaissement {

    @Id private UUID id;
    @TenantId @Column(name = "cabinet_id", nullable = false, updatable = false) private UUID cabinetId;
    @Column(name = "rendez_vous_id", nullable = false, updatable = false) private UUID rendezVousId;
    @Column(name = "patient_id", nullable = false, updatable = false) private UUID patientId;
    @Column(name = "pec_id") private UUID pecId;
    @Column(name = "hors_accord", nullable = false) private boolean horsAccord;
    @Column(name = "tarif_total_millimes", nullable = false) private long tarifTotalMillimes;
    @Column(name = "part_cnam_millimes", nullable = false) private long partCnamMillimes;
    @Column(name = "reste_a_charge_millimes", nullable = false) private long resteAChargeMillimes;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private StatutEncaissement statut;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version private Long version;

    protected Encaissement() {}

    public static Encaissement ouvrir(UUID id, UUID rendezVousId, UUID patientId, UUID pecId, boolean horsAccord, long tarifTotalMillimes,
                                      long partCnamMillimes, long resteAChargeMillimes, Instant maintenant) {
        Encaissement e = new Encaissement();
        e.id = id;
        e.rendezVousId = rendezVousId;
        e.patientId = patientId;
        e.createdAt = maintenant;
        e.statut = StatutEncaissement.OUVERTE;
        e.figer(pecId, horsAccord, tarifTotalMillimes, partCnamMillimes, resteAChargeMillimes, maintenant);
        return e;
    }

    private void figer(UUID pec, boolean hors, long total, long part, long reste, Instant maintenant) {
        this.pecId = pec;
        this.horsAccord = hors;
        this.tarifTotalMillimes = total;
        this.partCnamMillimes = part;
        this.resteAChargeMillimes = reste;
        this.updatedAt = maintenant;
    }

    /** Rouvre une créance ABANDONNEE avec un NOUVEL instantané (aucun paiement ni facture ne peut exister sur une créance abandonnée). */
    public void rouvrir(UUID pec, boolean hors, long total, long part, long reste, Instant maintenant) {
        figer(pec, hors, total, part, reste, maintenant);
        this.statut = StatutEncaissement.OUVERTE;
    }

    /** Abandon (la séance quitte EFFECTUE sans paiement ni facture) : la créance et son instantané restent ; elle ne se paie plus tant qu'elle n'est pas rouverte. */
    public void abandonner(Instant maintenant) {
        this.statut = StatutEncaissement.ABANDONNEE;
        toucher(maintenant);
    }

    /** Correction (S6a T8) : RE-FIGE l'instantané. L'appelant a vérifié qu'aucun paiement non annulé ni facture active n'existe. */
    public void corriger(UUID pec, boolean hors, long total, long part, long reste, Instant maintenant) {
        figer(pec, hors, total, part, reste, maintenant);
        toucher(maintenant);
    }

    /** Marque la créance modifiée : Hibernate incrémente {@code version} au flush, ce qui fait échouer la double soumission d'une version périmée (verrou posé par le repository). */
    public void toucher(Instant maintenant) {
        // toujours un changement réel (au moins une microseconde, la précision de la colonne) : sans lui, deux écritures dans la même milliseconde ne seraient pas vues « sales »
        this.updatedAt = maintenant.isAfter(updatedAt) ? maintenant : updatedAt.plusNanos(1_000);
    }

    @Override public String toString() { return "Encaissement[" + id + "]"; }

    public UUID getId() { return id; }
    public UUID getCabinetId() { return cabinetId; }
    public UUID getRendezVousId() { return rendezVousId; }
    public UUID getPatientId() { return patientId; }
    public UUID getPecId() { return pecId; }
    public boolean isHorsAccord() { return horsAccord; }
    public long getTarifTotalMillimes() { return tarifTotalMillimes; }
    public long getPartCnamMillimes() { return partCnamMillimes; }
    public long getResteAChargeMillimes() { return resteAChargeMillimes; }
    public StatutEncaissement getStatut() { return statut; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Long getVersion() { return version; }
}
