package tn.kine.patient.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.TenantId;
import org.hibernate.type.SqlTypes;
import tn.kine.commun.crypto.AffiliationPatientConverter;
import tn.kine.commun.crypto.PieceIdentiteConverter;
import tn.kine.patient.TypeAssure;
import tn.kine.patient.TypePiece;

/**
 * Fiche patient (S2). {@code @TenantId} : le cabinet est posé et filtré par Hibernate (ADR-002) ; les requêtes écrites à la main
 * filtrent AUSSI par {@code cabinetId}. Le n° de pièce et le n° d'affiliation sont chiffrés (ADR-021) et indexés à l'aveugle.
 * Aucune donnée dans {@code toString()}.
 */
@Entity
@Table(name = "patient")
public class Patient {

    @Id private UUID id;
    @TenantId @Column(name = "cabinet_id", nullable = false, updatable = false) private UUID cabinetId;
    @Column(nullable = false) private String nom;
    @Column(nullable = false) private String prenom;
    @Column(name = "date_naissance") private LocalDate dateNaissance;
    @Column(nullable = false) private String telephone;
    private String adresse;
    @Enumerated(EnumType.STRING) @Column(name = "type_piece") private TypePiece typePiece;
    @Convert(converter = PieceIdentiteConverter.class) @Column(name = "numero_piece_chiffre") private String numeroPiece;
    @JdbcTypeCode(SqlTypes.CHAR) @Column(name = "piece_bidx", length = 64) private String pieceBidx;
    @Convert(converter = AffiliationPatientConverter.class) @Column(name = "numero_affiliation_chiffre") private String numeroAffiliation;
    @JdbcTypeCode(SqlTypes.CHAR) @Column(name = "affiliation_bidx", length = 64) private String affiliationBidx;
    @Enumerated(EnumType.STRING) @Column(name = "type_assure") private TypeAssure typeAssure;
    @Column(name = "medecin_prescripteur") private String medecinPrescripteur;
    private String pathologie;
    @Column(nullable = false) private String recherche;
    @Column(name = "archive_le") private Instant archiveLe;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version private Long version;

    protected Patient() {}

    public static Patient creer(ValeursPatient v, Instant maintenant) {
        return creer(UUID.randomUUID(), v, maintenant);
    }

    /** Identifiant imposé : réservé au jeu de démonstration (identifiants déterministes, ADR-013). */
    public static Patient creer(UUID id, ValeursPatient v, Instant maintenant) {
        Patient p = new Patient();
        p.id = id;
        p.createdAt = maintenant;
        p.updatedAt = maintenant;
        p.recopier(v);
        return p;
    }

    private void recopier(ValeursPatient v) {
        nom = v.nom();
        prenom = v.prenom();
        dateNaissance = v.dateNaissance();
        telephone = v.telephone();
        adresse = v.adresse();
        typePiece = v.typePiece();
        numeroPiece = v.numeroPiece();
        pieceBidx = v.pieceBidx();
        numeroAffiliation = v.numeroAffiliation();
        affiliationBidx = v.affiliationBidx();
        typeAssure = v.typeAssure();
        medecinPrescripteur = v.medecinPrescripteur();
        pathologie = v.pathologie();
        recherche = v.recherche();
    }

    /** Applique les nouvelles valeurs ; renvoie les NOMS des champs modifiés (jamais les valeurs : elles vont dans l'audit). */
    public List<String> appliquer(ValeursPatient v, Instant maintenant) {
        List<String> champs = new ArrayList<>();
        if (!Objects.equals(nom, v.nom())) champs.add("nom");
        if (!Objects.equals(prenom, v.prenom())) champs.add("prenom");
        if (!Objects.equals(dateNaissance, v.dateNaissance())) champs.add("dateNaissance");
        if (!Objects.equals(telephone, v.telephone())) champs.add("telephone");
        if (!Objects.equals(adresse, v.adresse())) champs.add("adresse");
        if (!Objects.equals(typePiece, v.typePiece())) champs.add("typePiece");
        if (!Objects.equals(numeroPiece, v.numeroPiece())) champs.add("numeroPiece");
        if (!Objects.equals(numeroAffiliation, v.numeroAffiliation())) champs.add("numeroAffiliation");
        if (!Objects.equals(typeAssure, v.typeAssure())) champs.add("typeAssure");
        if (!Objects.equals(medecinPrescripteur, v.medecinPrescripteur())) champs.add("medecinPrescripteur");
        if (!Objects.equals(pathologie, v.pathologie())) champs.add("pathologie");
        if (!champs.isEmpty()) {
            recopier(v);
            updatedAt = maintenant;
        }
        return champs;
    }

    /** Archive la fiche (elle disparaît des recherches et des lectures ; le journal affiche « patient indisponible »). */
    public void archiver(Instant maintenant) {
        this.archiveLe = maintenant;
        this.updatedAt = maintenant;
    }

    public boolean aPieceIdentite() {
        return typePiece != null && numeroPiece != null && !numeroPiece.isBlank();
    }

    public boolean aPrescripteurOuPathologie() {
        return (medecinPrescripteur != null && !medecinPrescripteur.isBlank()) || (pathologie != null && !pathologie.isBlank());
    }

    @Override public String toString() { return "Patient[" + id + "]"; }

    public UUID getId() { return id; }
    public UUID getCabinetId() { return cabinetId; }
    public String getNom() { return nom; }
    public String getPrenom() { return prenom; }
    public LocalDate getDateNaissance() { return dateNaissance; }
    public String getTelephone() { return telephone; }
    public String getAdresse() { return adresse; }
    public TypePiece getTypePiece() { return typePiece; }
    public String getNumeroPiece() { return numeroPiece; }
    public String getPieceBidx() { return pieceBidx; }
    public String getNumeroAffiliation() { return numeroAffiliation; }
    public String getAffiliationBidx() { return affiliationBidx; }
    public TypeAssure getTypeAssure() { return typeAssure; }
    public String getMedecinPrescripteur() { return medecinPrescripteur; }
    public String getPathologie() { return pathologie; }
    public Instant getArchiveLe() { return archiveLe; }
    public Instant getCreatedAt() { return createdAt; }
    public Long getVersion() { return version; }
}
