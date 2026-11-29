package tn.kine.declaration.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.TenantId;

/**
 * Lien facture-déclaration (S7a, ADR-031 points 1 et 2) : AJOUT SEUL sauf le retrait. Une ligne par ajout ; un lien retiré est CONSERVÉ (historique) et une réadjonction crée
 * une NOUVELLE ligne. Seules {@code retiree}, {@code retiree_le} et {@code retiree_par} sont {@code updatable} (le rôle SQL n'a que ces droits) : la facture visée, la PEC, le
 * type et le caractère d'essai ne changent jamais. Le type et l'essai sont COPIÉS de la facture pour que la clé composite de la base les compare à ceux de la facture : la
 * base refuse un lien vers un avoir, une facture d'essai, une facture hors CNAM ou d'un autre cabinet. Aucune donnée dans {@code toString()}.
 */
@Entity
@Table(name = "declaration_facture")
public class DeclarationFacture {

    /** Le seul type de facture que la base accepte (CHECK {@code ck_decl_fact_type}). */
    public static final String TYPE_FACTURE = "FACTURE";

    @Id private UUID id;
    @TenantId @Column(name = "cabinet_id", nullable = false, updatable = false) private UUID cabinetId;
    @Column(name = "declaration_id", nullable = false, updatable = false) private UUID declarationId;
    @Column(name = "facture_id", nullable = false, updatable = false) private UUID factureId;
    @Column(name = "pec_id", nullable = false, updatable = false) private UUID pecId;
    @Column(name = "type_facture", nullable = false, updatable = false, length = 10) private String typeFacture;
    @Column(nullable = false, updatable = false) private boolean essai;
    @Column(name = "ajoutee_le", nullable = false, updatable = false) private Instant ajouteeLe;
    @Column(name = "ajoutee_par", nullable = false, updatable = false) private UUID ajouteePar;
    @Column(nullable = false) private boolean retiree;
    @Column(name = "retiree_le") private Instant retireeLe;
    @Column(name = "retiree_par") private UUID retireePar;

    protected DeclarationFacture() {}

    /** {@code essai} est celui de la facture : si le service laissait passer une facture d'essai, la clé composite et le CHECK de la base la refuseraient. */
    public static DeclarationFacture ajouter(UUID id, UUID declarationId, UUID factureId, UUID pecId, boolean essai, UUID ajouteePar, Instant maintenant) {
        DeclarationFacture l = new DeclarationFacture();
        l.id = id;
        l.declarationId = declarationId;
        l.factureId = factureId;
        l.pecId = pecId;
        l.typeFacture = TYPE_FACTURE;
        l.essai = essai;
        l.ajouteePar = ajouteePar;
        l.ajouteeLe = maintenant;
        return l;
    }

    /** Le lien est conservé (marqué retiré, avec sa date et son auteur) : jamais supprimé. */
    public void retirer(UUID retireePar, Instant maintenant) {
        this.retiree = true;
        this.retireeLe = maintenant;
        this.retireePar = retireePar;
    }

    @Override public String toString() { return "DeclarationFacture[" + id + "]"; }

    public UUID getId() { return id; }
    public UUID getCabinetId() { return cabinetId; }
    public UUID getDeclarationId() { return declarationId; }
    public UUID getFactureId() { return factureId; }
    public UUID getPecId() { return pecId; }
    public boolean isEssai() { return essai; }
    public Instant getAjouteeLe() { return ajouteeLe; }
    public boolean isRetiree() { return retiree; }
}
