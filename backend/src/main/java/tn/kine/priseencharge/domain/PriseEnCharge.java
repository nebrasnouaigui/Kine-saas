package tn.kine.priseencharge.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.TenantId;
import org.hibernate.type.SqlTypes;
import tn.kine.commun.crypto.AffiliationClePecConverter;
import tn.kine.commun.crypto.AffiliationRacinePecConverter;
import tn.kine.commun.crypto.NomAssurePecConverter;

/**
 * Prise en charge CNAM (S4). {@code @TenantId} : le cabinet est posé et filtré par Hibernate (ADR-002). Racine, clé et nom de l'assuré sont
 * chiffrés (ADR-021, contextes distincts) ; l'index aveugle porte sur racine + clé. Aucune donnée dans {@code toString()}.
 */
@Entity
@Table(name = "prise_en_charge")
public class PriseEnCharge {

    @Id private UUID id;
    @TenantId @Column(name = "cabinet_id", nullable = false, updatable = false) private UUID cabinetId;
    @Column(name = "patient_id", nullable = false, updatable = false) private UUID patientId;
    @Column(name = "responsable_id", nullable = false) private UUID responsableId;
    @Column(name = "bureau_cnam", nullable = false) private String bureauCnam;
    @Column(nullable = false) private short annee;
    @Column(name = "numero_ordre", nullable = false) private int numeroOrdre;
    @Enumerated(EnumType.STRING) private QualitePec qualite;
    @Convert(converter = AffiliationRacinePecConverter.class) @Column(name = "affiliation_racine_chiffree") private String affiliationRacine;
    @Convert(converter = AffiliationClePecConverter.class) @Column(name = "affiliation_cle_chiffree") private String affiliationCle;
    @JdbcTypeCode(SqlTypes.CHAR) @Column(name = "affiliation_bidx", length = 64) private String affiliationBidx;
    @Convert(converter = NomAssurePecConverter.class) @Column(name = "nom_assure_chiffre") private String nomAssure;
    @Column(name = "nb_prescrites", nullable = false) private int nbPrescrites;
    @Column(name = "nb_autorisees", nullable = false) private int nbAutorisees;
    @Enumerated(EnumType.STRING) @Column(name = "statut_accord", nullable = false) private StatutAccord statutAccord;
    @Enumerated(EnumType.STRING) @Column(name = "statut_cycle", nullable = false) private StatutCycle statutCycle;
    @Column(name = "tarif_cnam_millimes") private Long tarifCnamMillimes;
    @Column(name = "frequence_par_semaine") private Short frequenceParSemaine;
    @Column(name = "reference_ordonnance") private String referenceOrdonnance;
    @Column(name = "confirmee_le") private Instant confirmeeLe;
    @Column(name = "confirmee_par") private UUID confirmeePar;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version private Long version;

    protected PriseEnCharge() {}

    /** Valeurs saisies ; {@code affiliationBidx} est calculé par le service (HMAC), nul si racine ou clé manque. */
    public record Valeurs(String bureauCnam, int annee, int numeroOrdre, QualitePec qualite, String affiliationRacine, String affiliationCle,
                          String affiliationBidx, String nomAssure, int nbPrescrites, Long tarifCnamMillimes, Short frequenceParSemaine,
                          String referenceOrdonnance) {
        @Override public String toString() { return "Valeurs[***]"; }
    }

    public static PriseEnCharge creer(UUID id, UUID patientId, UUID responsableId, Valeurs v, Instant maintenant) {
        PriseEnCharge p = new PriseEnCharge();
        p.id = id;
        p.patientId = patientId;
        p.responsableId = responsableId;
        p.statutAccord = StatutAccord.EN_ATTENTE;
        p.statutCycle = StatutCycle.BROUILLON;
        p.nbAutorisees = 0;
        p.createdAt = maintenant;
        p.updatedAt = maintenant;
        p.recopier(v);
        return p;
    }

    private void recopier(Valeurs v) {
        bureauCnam = v.bureauCnam();
        annee = (short) v.annee();
        numeroOrdre = v.numeroOrdre();
        qualite = v.qualite();
        affiliationRacine = v.affiliationRacine();
        affiliationCle = v.affiliationCle();
        affiliationBidx = v.affiliationBidx();
        nomAssure = v.nomAssure();
        nbPrescrites = v.nbPrescrites();
        tarifCnamMillimes = v.tarifCnamMillimes();
        frequenceParSemaine = v.frequenceParSemaine();
        referenceOrdonnance = v.referenceOrdonnance();
    }

    /** Noms (contrat PecEcriture) des champs qui DIFFÈRENT des valeurs proposées ; jamais les valeurs. */
    public List<String> champsModifies(Valeurs v, UUID nouveauResponsable) {
        List<String> c = new ArrayList<>();
        if (nouveauResponsable != null && !nouveauResponsable.equals(responsableId)) c.add("responsableId");
        if (!Objects.equals(bureauCnam, v.bureauCnam())) c.add("bureauCnam");
        if (annee != v.annee()) c.add("annee");
        if (numeroOrdre != v.numeroOrdre()) c.add("numeroOrdre");
        if (!Objects.equals(qualite, v.qualite())) c.add("qualite");
        if (!Objects.equals(affiliationRacine, v.affiliationRacine())) c.add("affiliationRacine");
        if (!Objects.equals(affiliationCle, v.affiliationCle())) c.add("affiliationCle");
        if (!Objects.equals(nomAssure, v.nomAssure())) c.add("nomAssure");
        if (nbPrescrites != v.nbPrescrites()) c.add("nbPrescrites");
        if (!Objects.equals(tarifCnamMillimes, v.tarifCnamMillimes())) c.add("tarifCnamMillimes");
        if (!Objects.equals(frequenceParSemaine, v.frequenceParSemaine())) c.add("frequenceParSemaine");
        if (!Objects.equals(referenceOrdonnance, v.referenceOrdonnance())) c.add("referenceOrdonnance");
        return c;
    }

    public void appliquer(Valeurs v, UUID nouveauResponsable, Instant maintenant) {
        recopier(v);
        if (nouveauResponsable != null) responsableId = nouveauResponsable;
        updatedAt = maintenant;
    }

    public void enregistrerAccord(StatutAccord statut, int autorisees, Instant maintenant) {
        this.statutAccord = statut;
        this.nbAutorisees = autorisees;
        this.updatedAt = maintenant;
    }

    public void confirmer(UUID acteurId, Instant maintenant) {
        this.statutCycle = StatutCycle.CONFIRMEE;
        this.confirmeeLe = maintenant;
        this.confirmeePar = acteurId;
        this.updatedAt = maintenant;
    }

    /**
     * CONFIRMEE vers DEPOSEE (ADR-032 H7a-2) : la SEULE méthode qui pose DEPOSEE (règle ArchUnit), appelée par {@code PecPourDeclaration} au dépôt d'une déclaration. Le dépôt est
     * définitif : la PEC est ensuite verrouillée ({@link StatutCycle#verrouille()}). L'accord, la confirmation et le reste ne changent pas.
     *
     * @throws IllegalStateException si le cycle n'est pas CONFIRMEE (le service a déjà vérifié {@code ReglesPec.deposable} : filet)
     */
    public void deposer(Instant maintenant) {
        if (!statutCycle.peutPasserA(StatutCycle.DEPOSEE)) throw new IllegalStateException("PEC non déposable");
        this.statutCycle = StatutCycle.DEPOSEE;
        this.updatedAt = maintenant;
    }

    public void rouvrir(Instant maintenant) {
        this.statutCycle = StatutCycle.BROUILLON;
        this.confirmeeLe = null;
        this.confirmeePar = null;
        this.updatedAt = maintenant;
    }

    @Override public String toString() { return "PriseEnCharge[" + id + "]"; }

    public UUID getId() { return id; }
    public UUID getCabinetId() { return cabinetId; }
    public UUID getPatientId() { return patientId; }
    public UUID getResponsableId() { return responsableId; }
    public String getBureauCnam() { return bureauCnam; }
    public int getAnnee() { return annee; }
    public int getNumeroOrdre() { return numeroOrdre; }
    public QualitePec getQualite() { return qualite; }
    public String getAffiliationRacine() { return affiliationRacine; }
    public String getAffiliationCle() { return affiliationCle; }
    public String getNomAssure() { return nomAssure; }
    public int getNbPrescrites() { return nbPrescrites; }
    public int getNbAutorisees() { return nbAutorisees; }
    public StatutAccord getStatutAccord() { return statutAccord; }
    public StatutCycle getStatutCycle() { return statutCycle; }
    public Long getTarifCnamMillimes() { return tarifCnamMillimes; }
    public Short getFrequenceParSemaine() { return frequenceParSemaine; }
    public String getReferenceOrdonnance() { return referenceOrdonnance; }
    public Instant getCreatedAt() { return createdAt; }
    public Long getVersion() { return version; }
}
