package tn.kine.declaration.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.TenantId;

/**
 * Déclaration CNAM (S7a, ADR-031) : un bureau, un statut, un code DEC attribué à la confirmation (lot 2), des dates. {@code @TenantId} : le cabinet est posé et filtré par
 * Hibernate (ADR-002). Aucun montant n'est stocké : les totaux sont la somme des factures liées, calculée à la lecture. Seules les colonnes que le rôle SQL a le droit de
 * modifier sont {@code updatable} (bureau, statut, code, dates, version) : l'identifiant, le cabinet, le créateur et la date de création sont immuables. Aucune suppression
 * (droit retiré, aucune route). Pas de setter public : une méthode par geste (bureau, confirmer, déposer, terminer). Aucune donnée dans {@code toString()}.
 */
@Entity
@Table(name = "declaration")
public class Declaration {

    @Id private UUID id;
    @TenantId @Column(name = "cabinet_id", nullable = false, updatable = false) private UUID cabinetId;
    @Column(name = "bureau_cnam", nullable = false, length = 10) private String bureauCnam;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10) private StatutDeclaration statut;
    @Column(name = "code_annee") private Short codeAnnee;
    @Column(name = "code_mois") private Short codeMois;
    @Column(name = "code_numero") private Integer codeNumero;
    @Column(name = "creee_le", nullable = false, updatable = false) private Instant creeeLe;
    @Column(name = "cree_par", nullable = false, updatable = false) private UUID creePar;
    @Column(name = "confirmee_le") private Instant confirmeeLe;
    @Column(name = "date_depot") private LocalDate dateDepot;
    @Column(name = "deposee_le") private Instant deposeeLe;
    @Column(name = "terminee_le") private Instant termineeLe;
    @Version private Long version;

    protected Declaration() {}

    /** Un brouillon : ni code, ni date de confirmation, ni facture. */
    public static Declaration creer(UUID id, String bureauCnam, UUID creePar, Instant maintenant) {
        Declaration d = new Declaration();
        d.id = id;
        d.bureauCnam = bureauCnam;
        d.statut = StatutDeclaration.BROUILLON;
        d.creeeLe = maintenant;
        d.creePar = creePar;
        return d;
    }

    public boolean estBrouillon() {
        return statut == StatutDeclaration.BROUILLON;
    }

    /** Le service vérifie que la déclaration est un brouillon vide, sous le verrou de la déclaration. */
    public void changerBureau(String nouveau) {
        this.bureauCnam = nouveau;
    }

    /**
     * BROUILLON vers CONFIRMEE : pose le code DEC (année et mois du cabinet, numéro de la suite annuelle) et l'instant. Le service a vérifié la transition
     * ({@code ReglesDeclaration}) sous le verrou de la déclaration.
     */
    public void confirmer(int annee, int mois, int numero, Instant maintenant) {
        this.statut = StatutDeclaration.CONFIRMEE;
        this.codeAnnee = (short) annee;
        this.codeMois = (short) mois;
        this.codeNumero = numero;
        this.confirmeeLe = maintenant;
    }

    /** CONFIRMEE vers DEPOSEE : le jour de dépôt (jour du cabinet) et l'instant du geste. */
    public void deposer(LocalDate jourDepot, Instant maintenant) {
        this.statut = StatutDeclaration.DEPOSEE;
        this.dateDepot = jourDepot;
        this.deposeeLe = maintenant;
    }

    /** DEPOSEE vers TERMINEE : clôture manuelle, l'instant du geste. */
    public void terminer(Instant maintenant) {
        this.statut = StatutDeclaration.TERMINEE;
        this.termineeLe = maintenant;
    }

    @Override public String toString() { return "Declaration[" + id + "]"; }

    public UUID getId() { return id; }
    public UUID getCabinetId() { return cabinetId; }
    public String getBureauCnam() { return bureauCnam; }
    public StatutDeclaration getStatut() { return statut; }
    public Short getCodeAnnee() { return codeAnnee; }
    public Short getCodeMois() { return codeMois; }
    public Integer getCodeNumero() { return codeNumero; }
    public Instant getCreeeLe() { return creeeLe; }
    public UUID getCreePar() { return creePar; }
    public Instant getConfirmeeLe() { return confirmeeLe; }
    public LocalDate getDateDepot() { return dateDepot; }
    public Instant getDeposeeLe() { return deposeeLe; }
    public Instant getTermineeLe() { return termineeLe; }
    public Long getVersion() { return version; }
}
