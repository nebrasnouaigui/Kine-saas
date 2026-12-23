package tn.kine.patient.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.TenantId;
import org.springframework.data.domain.Persistable;

/**
 * Consentement d'un patient au traitement de ses données (S2-4) : historique, jamais supprimé. Seules les colonnes de retrait sont
 * modifiables (le rôle SQL applicatif n'a pas d'autre droit UPDATE). Aucune donnée dans {@code toString()}.
 */
@Entity
@Table(name = "consentement")
public class Consentement implements Persistable<UUID> {

    @Id private UUID id;
    @TenantId @Column(name = "cabinet_id", nullable = false, updatable = false) private UUID cabinetId;
    @Column(name = "patient_id", nullable = false, updatable = false) private UUID patientId;
    @Column(name = "version_texte", nullable = false, updatable = false) private String versionTexte;
    @Column(name = "recueilli_le", nullable = false, updatable = false) private Instant recueilliLe;
    @Column(name = "recueilli_par", nullable = false, updatable = false) private UUID recueilliPar;
    @Column(name = "retire_le") private Instant retireLe;
    @Column(name = "retire_par") private UUID retirePar;

    @Transient private boolean nouveau = true;

    protected Consentement() {}

    public static Consentement recueillir(UUID patientId, String versionTexte, UUID recueilliPar, Instant maintenant) {
        Consentement c = new Consentement();
        c.id = UUID.randomUUID();
        c.patientId = patientId;
        c.versionTexte = versionTexte;
        c.recueilliPar = recueilliPar;
        c.recueilliLe = maintenant;
        return c;
    }

    public void retirer(Instant maintenant, UUID par) {
        this.retireLe = maintenant;
        this.retirePar = par;
    }

    @Override public UUID getId() { return id; }
    @Override public boolean isNew() { return nouveau; }

    @PostLoad
    @PostPersist
    void marquerPersiste() { this.nouveau = false; }

    @Override public String toString() { return "Consentement[" + id + "]"; }

    public UUID getCabinetId() { return cabinetId; }
    public UUID getPatientId() { return patientId; }
    public String getVersionTexte() { return versionTexte; }
    public Instant getRecueilliLe() { return recueilliLe; }
    public UUID getRecueilliPar() { return recueilliPar; }
    public Instant getRetireLe() { return retireLe; }
    public UUID getRetirePar() { return retirePar; }
}
