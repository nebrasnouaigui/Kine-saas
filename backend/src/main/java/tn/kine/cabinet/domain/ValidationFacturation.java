package tn.kine.cabinet.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.TenantId;

/**
 * Confirmation écrite du comptable pour CE cabinet (ADR-028 : sortie du MODE ESSAI). LECTURE SEULE pour l'application : le rôle SQL n'a que SELECT,
 * la ligne est insérée par l'exploitant avec le rôle propriétaire (runbook). {@code @Immutable} : Hibernate n'émet jamais d'écriture. La clé primaire
 * de la table est {@code cabinet_id} ; le filtre de tenant s'applique sur la même colonne (mappée deux fois, toujours en lecture seule).
 */
@Entity
@Immutable
@Table(name = "validation_facturation")
public class ValidationFacturation {

    @Id @Column(name = "cabinet_id", insertable = false, updatable = false) private UUID id;
    @TenantId @Column(name = "cabinet_id", nullable = false, insertable = false, updatable = false) private UUID cabinetId;
    @Column(name = "confirmee_le", nullable = false, insertable = false, updatable = false) private LocalDate confirmeeLe;
    @Column(nullable = false, insertable = false, updatable = false) private String reference;

    protected ValidationFacturation() {}

    public UUID getCabinetId() { return cabinetId; }
    public LocalDate getConfirmeeLe() { return confirmeeLe; }

    @Override public String toString() { return "ValidationFacturation[" + cabinetId + "]"; }
}
