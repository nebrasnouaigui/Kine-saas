package tn.kine.referentiel.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Centre (bureau) CNAM : référentiel GLOBAL, public, en lecture seule (ADR-026). Volontairement sans {@code @TenantId} (exception R2
 * par paquet) et sans setter ; {@code @Immutable} (règle R10) : aucun UPDATE n'est jamais émis.
 */
@Entity
@Immutable
@Table(name = "centre_cnam")
public class CentreCnam {

    @Id @JdbcTypeCode(SqlTypes.CHAR) @Column(length = 2, nullable = false) private String code;
    @Column(nullable = false) private String nom;
    @Column(name = "code_postal") private String codePostal;
    @Column(nullable = false) private boolean actif;

    protected CentreCnam() {}

    public String getCode() { return code; }
    public String getNom() { return nom; }
    public String getCodePostal() { return codePostal; }
    public boolean isActif() { return actif; }

    @Override public String toString() { return "CentreCnam[" + code + "]"; }
}
