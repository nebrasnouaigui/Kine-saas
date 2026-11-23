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
 * Facture OU avoir (ADR-028) : INSTANTANÉ copié à l'émission (taux de TVA, montants, nom du client, identification de l'émetteur). Un document émis ne change
 * jamais (facture de SÉANCE ou facture CNAM d'une PEC, S6b : bloc PEC renseigné, sans encaissement) : toutes les colonnes sont {@code updatable = false} SAUF {@code statut} (EMISE vers ANNULEE quand un avoir l'annule) ; le rôle SQL n'a d'ailleurs que
 * {@code UPDATE (statut)}. Aucune suppression (droit retiré, aucune route). Le cabinet est posé et filtré par Hibernate ({@code @TenantId}). Aucune donnée de
 * patient, de cabinet ni montant dans {@code toString()}.
 */
@Entity
@Table(name = "facture")
public class Facture {

    @Id private UUID id;
    @TenantId @Column(name = "cabinet_id", nullable = false, updatable = false) private UUID cabinetId;
    @Enumerated(EnumType.STRING) @Column(nullable = false, updatable = false) private TypeFacture type;
    @Column(nullable = false, updatable = false) private boolean essai;
    @Column(nullable = false, updatable = false) private short annee;
    @Column(nullable = false, updatable = false) private int numero;
    @Column(name = "date_emission", nullable = false, updatable = false) private LocalDate dateEmission;
    @Column(name = "patient_id", nullable = false, updatable = false) private UUID patientId;
    @Column(name = "encaissement_id", updatable = false) private UUID encaissementId;
    @Column(name = "facture_origine_id", updatable = false) private UUID factureOrigineId;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private StatutFacture statut;
    @Enumerated(EnumType.STRING) @Column(name = "motif_avoir", updatable = false) private MotifAvoir motifAvoir;
    @Column(name = "taux_tva_bp", nullable = false, updatable = false) private int tauxTvaBp;
    @Column(name = "total_ttc_millimes", nullable = false, updatable = false) private long totalTtcMillimes;
    @Column(name = "total_ht_millimes", nullable = false, updatable = false) private long totalHtMillimes;
    @Column(name = "total_tva_millimes", nullable = false, updatable = false) private long totalTvaMillimes;
    @Column(name = "date_prestation", updatable = false) private LocalDate datePrestation;
    @Column(name = "client_nom", nullable = false, updatable = false, length = 160) private String clientNom;
    @Column(name = "emetteur_nom", nullable = false, updatable = false, length = 160) private String emetteurNom;
    @Column(name = "emetteur_identifiant_fiscal", updatable = false, length = 40) private String emetteurIdentifiantFiscal;
    @Column(name = "emetteur_adresse", updatable = false, length = 200) private String emetteurAdresse;
    // bloc PEC (V6) : tout nul pour une facture de séance, tout renseigné pour une facture CNAM et son avoir
    @Column(name = "pec_id", updatable = false) private UUID pecId;
    @Column(name = "praticien_id", updatable = false) private UUID praticienId;
    @Column(name = "praticien_nom", updatable = false, length = 160) private String praticienNom;
    @Column(name = "pec_code", updatable = false, length = 40) private String pecCode;
    @Column(name = "base", updatable = false, length = 12) private String base;
    @Column(name = "nb_seances", updatable = false) private Short nbSeances;
    @Column(name = "date_premiere_seance", updatable = false) private LocalDate datePremiereSeance;
    @Column(name = "date_derniere_seance", updatable = false) private LocalDate dateDerniereSeance;
    @Column(name = "cree_par", nullable = false, updatable = false) private UUID creePar;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;

    protected Facture() {}

    /** Montants : TTC strictement positif, HT + TVA = TTC (CHECK {@code ck_facture_forme} en filet). */
    public static Facture emettre(UUID id, UUID encaissementId, UUID patientId, boolean essai, int annee, int numero, LocalDate dateEmission,
                                  LocalDate datePrestation, int tauxTvaBp, long ttc, long ht, long tva, String clientNom, String emetteurNom,
                                  String emetteurIdentifiantFiscal, String emetteurAdresse, UUID creePar, Instant maintenant) {
        Facture f = new Facture();
        f.id = id;
        f.type = TypeFacture.FACTURE;
        f.essai = essai;
        f.annee = (short) annee;
        f.numero = numero;
        f.dateEmission = dateEmission;
        f.patientId = patientId;
        f.encaissementId = encaissementId;
        f.statut = StatutFacture.EMISE;
        f.tauxTvaBp = tauxTvaBp;
        f.totalTtcMillimes = ttc;
        f.totalHtMillimes = ht;
        f.totalTvaMillimes = tva;
        f.datePrestation = datePrestation;
        f.clientNom = clientNom;
        f.emetteurNom = emetteurNom;
        f.emetteurIdentifiantFiscal = emetteurIdentifiantFiscal;
        f.emetteurAdresse = emetteurAdresse;
        f.creePar = creePar;
        f.createdAt = maintenant;
        return f;
    }

    /**
     * Facture CNAM d'une PEC (S6b, ADR-029) : sans encaissement ni date de prestation (CHECK {@code ck_facture_cible}), avec le praticien responsable, le code de
     * la PEC, la base et la période en INSTANTANÉ.
     */
    public static Facture emettrePec(UUID id, UUID pecId, UUID patientId, UUID praticienId, String praticienNom, String pecCode, String base, int nbSeances,
                                     LocalDate datePremiere, LocalDate dateDerniere, boolean essai, int annee, int numero, LocalDate dateEmission, int tauxTvaBp,
                                     long ttc, long ht, long tva, String clientNom, String emetteurNom, String emetteurIdentifiantFiscal, String emetteurAdresse,
                                     UUID creePar, Instant maintenant) {
        Facture f = emettre(id, null, patientId, essai, annee, numero, dateEmission, null, tauxTvaBp, ttc, ht, tva, clientNom, emetteurNom,
                emetteurIdentifiantFiscal, emetteurAdresse, creePar, maintenant);
        f.pecId = pecId;
        f.praticienId = praticienId;
        f.praticienNom = praticienNom;
        f.pecCode = pecCode;
        f.base = base;
        f.nbSeances = (short) nbSeances;
        f.datePremiereSeance = datePremiere;
        f.dateDerniereSeance = dateDerniere;
        return f;
    }

    /**
     * Avoir d'une facture : COPIE l'instantané de l'origine (taux, client, émetteur, séance, suite essai ou réelle) avec les montants fournis, déjà OPPOSÉS
     * (jamais recalculés), son propre numéro et sa propre date d'émission.
     */
    public static Facture avoirDe(UUID id, Facture origine, int annee, int numero, LocalDate dateEmission, MotifAvoir motif, long ttc, long ht, long tva,
                                  UUID creePar, Instant maintenant) {
        Facture f = emettre(id, origine.encaissementId, origine.patientId, origine.essai, annee, numero, dateEmission, origine.datePrestation,
                origine.tauxTvaBp, ttc, ht, tva, origine.clientNom, origine.emetteurNom, origine.emetteurIdentifiantFiscal, origine.emetteurAdresse, creePar,
                maintenant);
        f.pecId = origine.pecId; // le bloc PEC est copié tel quel (nul pour une facture de séance)
        f.praticienId = origine.praticienId;
        f.praticienNom = origine.praticienNom;
        f.pecCode = origine.pecCode;
        f.base = origine.base;
        f.nbSeances = origine.nbSeances;
        f.datePremiereSeance = origine.datePremiereSeance;
        f.dateDerniereSeance = origine.dateDerniereSeance;
        f.type = TypeFacture.AVOIR;
        f.factureOrigineId = origine.id;
        f.motifAvoir = motif;
        return f;
    }

    /** Seul changement permis d'une facture émise : l'avoir qui l'annule. */
    public void annuler() {
        this.statut = StatutFacture.ANNULEE;
    }

    @Override public String toString() { return "Facture[" + id + "]"; }

    public UUID getId() { return id; }
    public UUID getCabinetId() { return cabinetId; }
    public TypeFacture getType() { return type; }
    public boolean isEssai() { return essai; }
    public int getAnnee() { return annee; }
    public int getNumero() { return numero; }
    public LocalDate getDateEmission() { return dateEmission; }
    public UUID getPatientId() { return patientId; }
    public UUID getEncaissementId() { return encaissementId; }
    public UUID getFactureOrigineId() { return factureOrigineId; }
    public StatutFacture getStatut() { return statut; }
    public MotifAvoir getMotifAvoir() { return motifAvoir; }
    public int getTauxTvaBp() { return tauxTvaBp; }
    public long getTotalTtcMillimes() { return totalTtcMillimes; }
    public long getTotalHtMillimes() { return totalHtMillimes; }
    public long getTotalTvaMillimes() { return totalTvaMillimes; }
    public LocalDate getDatePrestation() { return datePrestation; }
    public String getClientNom() { return clientNom; }
    public String getEmetteurNom() { return emetteurNom; }
    public String getEmetteurIdentifiantFiscal() { return emetteurIdentifiantFiscal; }
    public String getEmetteurAdresse() { return emetteurAdresse; }
    public UUID getPecId() { return pecId; }
    public UUID getPraticienId() { return praticienId; }
    public String getPraticienNom() { return praticienNom; }
    public String getPecCode() { return pecCode; }
    public String getBase() { return base; }
    public Integer getNbSeances() { return nbSeances == null ? null : nbSeances.intValue(); }
    public LocalDate getDatePremiereSeance() { return datePremiereSeance; }
    public LocalDate getDateDerniereSeance() { return dateDerniereSeance; }
    public UUID getCreePar() { return creePar; }
    public Instant getCreatedAt() { return createdAt; }
}
