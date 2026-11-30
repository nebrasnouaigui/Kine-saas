package tn.kine.declaration.domain;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Volontairement basé sur {@link Repository} : ni findById ni findAll ni suppression (règle ArchUnit R6, ADR-002). Chaque lecture porte le cabinet en paramètre ET est
 * filtrée par {@code @TenantId}. Aucune requête native. Pas de DELETE : le rôle SQL n'y a pas droit.
 */
public interface DeclarationRepository extends Repository<Declaration, UUID> {

    Declaration saveAndFlush(Declaration declaration);

    Optional<Declaration> findByIdAndCabinetId(UUID id, UUID cabinetId);

    /**
     * Verrou d'écriture de la déclaration ({@code SELECT ... FOR UPDATE}), CINQUIÈME dans l'ordre global (praticien, PEC, rendez-vous, encaissement, déclaration, compteur) :
     * jamais pris avant une PEC (ADR-031 point 9).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Declaration d where d.id = :id and d.cabinetId = :cabinetId")
    Optional<Declaration> findByIdForUpdate(@Param("id") UUID id, @Param("cabinetId") UUID cabinetId);

    /**
     * Le statut SEUL (projection : aucune entité n'entre dans la session, donc un {@code FOR UPDATE} ultérieur relit l'état validé, jamais une copie périmée). Sert au dépôt, qui
     * doit connaître l'ensemble des PEC AVANT de prendre le verrou de la déclaration (ordre global : PEC puis déclaration).
     */
    @Query("select d.statut from Declaration d where d.id = :id and d.cabinetId = :cabinetId")
    Optional<StatutDeclaration> statutDe(@Param("id") UUID id, @Param("cabinetId") UUID cabinetId);

    List<Declaration> findByCabinetIdAndIdIn(UUID cabinetId, Collection<UUID> ids);

    Page<Declaration> findByCabinetId(UUID cabinetId, Pageable page);

    Page<Declaration> findByCabinetIdAndStatut(UUID cabinetId, StatutDeclaration statut, Pageable page);
}
