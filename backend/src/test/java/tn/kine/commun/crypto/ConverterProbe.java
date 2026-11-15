package tn.kine.commun.crypto;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** Entité de test (pas de @TenantId : table sans cabinet) : modèle d'une entité à colonnes chiffrées. */
@Entity
@Table(name = "converter_probe")
public class ConverterProbe {
    @Id private UUID id = UUID.randomUUID();
    @Convert(converter = PieceIdentiteConverter.class) @Column(name = "piece") private String piece;
    @Convert(converter = AffiliationPatientConverter.class) @Column(name = "affiliation") private String affiliation;
    @Convert(converter = SecretTotpConverter.class) @Column(name = "secret") private String secret;

    protected ConverterProbe() {}

    public ConverterProbe(String piece, String affiliation, String secret) {
        this.piece = piece;
        this.affiliation = affiliation;
        this.secret = secret;
    }

    public UUID getId() { return id; }
    public String getPiece() { return piece; }
    public String getAffiliation() { return affiliation; }
    public String getSecret() { return secret; }
}
