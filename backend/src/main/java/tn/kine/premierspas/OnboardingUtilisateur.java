package tn.kine.premierspas;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.TenantId;

/**
 * Préférence d'affichage de la checklist « premiers pas » d'UN utilisateur (S-UI-4a). Aucune donnée de santé ni donnée patient. Le cabinet est posé et filtré par
 * Hibernate ({@code @TenantId}, ADR-002) ; la clé primaire de la base est (cabinet_id, utilisateur_id), l'identifiant JPA est l'utilisateur (un identifiant
 * d'utilisateur n'existe que dans un cabinet). {@code toString()} : l'identifiant seulement.
 */
@Entity
@Table(name = "onboarding_utilisateur")
public class OnboardingUtilisateur {

    @Id @Column(name = "utilisateur_id", nullable = false, updatable = false) private UUID utilisateurId;
    @TenantId @Column(name = "cabinet_id", nullable = false, updatable = false) private UUID cabinetId;
    @Column(name = "checklist_masquee_le") private Instant checklistMasqueeLe;
    @Column(name = "fin_affichee_le") private Instant finAfficheeLe;
    @Column(name = "cree_le", nullable = false, updatable = false) private Instant creeLe;
    @Version @Column(nullable = false) private long version;

    protected OnboardingUtilisateur() {}

    public OnboardingUtilisateur(UUID utilisateurId, Instant creeLe) {
        this.utilisateurId = utilisateurId;
        this.creeLe = creeLe;
    }

    public UUID getUtilisateurId() { return utilisateurId; }
    public UUID getCabinetId() { return cabinetId; }
    public Instant getChecklistMasqueeLe() { return checklistMasqueeLe; }
    public Instant getFinAfficheeLe() { return finAfficheeLe; }
    public Instant getCreeLe() { return creeLe; }

    /** Idempotent : un second masquage garde le premier instant. */
    public void masquer(Instant maintenant) {
        if (checklistMasqueeLe == null) checklistMasqueeLe = maintenant;
    }

    /** Réafficher remet à nul le masquage ET la visite de fin : la fin sera montrée une fois de plus avant le masquage automatique. */
    public void reafficher() {
        checklistMasqueeLe = null;
        finAfficheeLe = null;
    }

    public void marquerFinAffichee(Instant maintenant) {
        if (finAfficheeLe == null) finAfficheeLe = maintenant;
    }

    public void oublierFinAffichee() {
        finAfficheeLe = null;
    }

    @Override public String toString() { return "OnboardingUtilisateur[" + utilisateurId + "]"; }
}
