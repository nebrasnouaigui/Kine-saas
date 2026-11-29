package tn.kine.cabinet.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Le tenant lui-même : pas de {@code @TenantId} (ADR-002). */
@Entity
@Table(name = "cabinet")
public class Cabinet {

    /** Taux de TVA par défaut en points de base (700 = 7 %), le MÊME que le DEFAULT de la colonne (V5) ; un test compare les deux. NON validé par un comptable. */
    public static final int TVA_DEFAUT_BP = 700;

    /** Seuil d'alerte « à déclarer » par défaut, en jours : le MÊME que le DEFAULT de la colonne (V8) ; un test compare les deux (H7a-9, à confirmer). */
    public static final int SEUIL_DECLARATION_DEFAUT_JOURS = 30;

    @Id private UUID id;
    @Column(nullable = false) private String nom;
    @Column(nullable = false) private String fuseau;
    @Column(nullable = false) private boolean actif = true;
    @Column(name = "duree_seance_defaut_minutes", nullable = false) private int dureeSeanceDefautMinutes = 30;
    @Column(name = "taux_tva_bp", nullable = false) private int tauxTvaBp = TVA_DEFAUT_BP;
    @Column(name = "tarif_seance_defaut_millimes") private Long tarifSeanceDefautMillimes;
    @Column(name = "identifiant_fiscal", length = 40) private String identifiantFiscal;
    @Column(length = 200) private String adresse;
    @Column(name = "seuil_alerte_declaration_jours", nullable = false) private int seuilAlerteDeclarationJours = SEUIL_DECLARATION_DEFAUT_JOURS;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;

    protected Cabinet() {}

    public Cabinet(String nom, String fuseau, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.nom = nom;
        this.fuseau = fuseau;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public String getNom() { return nom; }
    public String getFuseau() { return fuseau; }
    public boolean isActif() { return actif; }
    public int getDureeSeanceDefautMinutes() { return dureeSeanceDefautMinutes; }

    public int getTauxTvaBp() { return tauxTvaBp; }
    public Long getTarifSeanceDefautMillimes() { return tarifSeanceDefautMillimes; }
    public String getIdentifiantFiscal() { return identifiantFiscal; }
    public String getAdresse() { return adresse; }
    public int getSeuilAlerteDeclarationJours() { return seuilAlerteDeclarationJours; }

    /** Les bornes (0 à 10000) sont vérifiées par le service ; le CHECK de la base est le filet. N'affecte aucun document déjà émis (le taux est copié sur chaque facture). */
    public void definirTauxTvaBp(int taux) { this.tauxTvaBp = taux; }
    public void definirTarifSeanceDefautMillimes(Long millimes) { this.tarifSeanceDefautMillimes = millimes; }
    public void definirIdentifiantFiscal(String valeur) { this.identifiantFiscal = valeur; }
    public void definirAdresse(String valeur) { this.adresse = valeur; }
    /** Les bornes (1 à 365) sont vérifiées par le service ; le CHECK de la base est le filet. N'affecte aucune facture (l'alerte est calculée à la lecture). */
    public void definirSeuilAlerteDeclarationJours(int jours) { this.seuilAlerteDeclarationJours = jours; }

    /** La validation des bornes est faite par le service (ReglesDuree) ; le CHECK de la base est le filet. */
    public void definirDureeSeanceDefautMinutes(int minutes) { this.dureeSeanceDefautMinutes = minutes; }
}
