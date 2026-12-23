package tn.kine.utilisateur.domain;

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

/**
 * Compte utilisateur. Pas de {@code @TenantId} (ADR-002 : la recherche par e-mail précède la connaissance du tenant) :
 * toutes les lectures passent par des méthodes de repository qui prennent {@code cabinetId}.
 */
@Entity
@Table(name = "utilisateur")
public class Utilisateur {

    public static final int MAX_ECHECS = 5;
    public static final Duration DUREE_VERROU = Duration.ofMinutes(15);

    @Id private UUID id;
    @Column(name = "cabinet_id", nullable = false, updatable = false) private UUID cabinetId;
    @Column(nullable = false) private String email;
    @Column(nullable = false) private String nom;
    private String prenom;
    @Column(name = "mot_de_passe_hash", nullable = false) private String motDePasseHash;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Role role;
    @Column(nullable = false) private boolean actif = true;
    @Column(name = "doit_changer_mdp", nullable = false) private boolean doitChangerMdp;
    @Column(name = "tentatives_echec", nullable = false) private int tentativesEchec;
    @Column(name = "verrouille_jusqu_a") private Instant verrouilleJusquA;
    @Column(name = "mfa_actif", nullable = false) private boolean mfaActif;
    @Column(name = "derniere_connexion") private Instant derniereConnexion;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version private Long version;

    protected Utilisateur() {}

    public static Utilisateur creer(UUID cabinetId, String email, String nom, String prenom, String motDePasseHash,
                                    Role role, boolean doitChangerMdp, Instant maintenant) {
        Utilisateur u = new Utilisateur();
        u.id = UUID.randomUUID();
        u.cabinetId = cabinetId;
        u.email = email;
        u.nom = nom;
        u.prenom = prenom;
        u.motDePasseHash = motDePasseHash;
        u.role = role;
        u.doitChangerMdp = doitChangerMdp;
        u.createdAt = maintenant;
        u.updatedAt = maintenant;
        return u;
    }

    public boolean estVerrouille(Instant maintenant) {
        return verrouilleJusquA != null && maintenant.isBefore(verrouilleJusquA);
    }

    /** @return true si cet échec vient de verrouiller le compte. */
    public boolean enregistrerEchec(Instant maintenant) {
        tentativesEchec++;
        updatedAt = maintenant;
        if (tentativesEchec >= MAX_ECHECS) {
            verrouilleJusquA = maintenant.plus(DUREE_VERROU);
            tentativesEchec = 0;
            return true;
        }
        return false;
    }

    public void enregistrerSucces(Instant maintenant) {
        tentativesEchec = 0;
        verrouilleJusquA = null;
        derniereConnexion = maintenant;
        updatedAt = maintenant;
    }

    public void deverrouiller() {
        tentativesEchec = 0;
        verrouilleJusquA = null;
    }

    public void definirActif(boolean actif, Instant maintenant) {
        this.actif = actif;
        this.updatedAt = maintenant;
    }

    public void changerMotDePasse(String nouveauHash, Instant maintenant) {
        this.motDePasseHash = nouveauHash;
        this.doitChangerMdp = false;
        this.updatedAt = maintenant;
    }

    /** Jamais d'e-mail, de nom ni de haché dans les logs (Hibernate/Spring Data peuvent journaliser les entités en DEBUG). */
    @Override public String toString() { return "Utilisateur[" + id + "]"; }

    public UUID getId() { return id; }
    public UUID getCabinetId() { return cabinetId; }
    public String getEmail() { return email; }
    public String getNom() { return nom; }
    public String getPrenom() { return prenom; }
    public String getMotDePasseHash() { return motDePasseHash; }
    public Role getRole() { return role; }
    public boolean isActif() { return actif; }
    public boolean isDoitChangerMdp() { return doitChangerMdp; }
    public int getTentativesEchec() { return tentativesEchec; }
    public Instant getVerrouilleJusquA() { return verrouilleJusquA; }
    public boolean isMfaActif() { return mfaActif; }
    public Instant getDerniereConnexion() { return derniereConnexion; }
    public Instant getCreatedAt() { return createdAt; }
    public Long getVersion() { return version; }
}
