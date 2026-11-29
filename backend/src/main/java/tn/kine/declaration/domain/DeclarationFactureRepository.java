package tn.kine.declaration.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Volontairement basé sur {@link Repository} : ni findById ni findAll ni suppression (règle ArchUnit R6, ADR-002). Chaque lecture porte le cabinet en paramètre ET est
 * filtrée par {@code @TenantId}. Aucune requête native. Pas de DELETE : le rôle SQL n'y a pas droit (un lien retiré est conservé, marqué {@code retiree}).
 */
public interface DeclarationFactureRepository extends Repository<DeclarationFacture, UUID> {

    DeclarationFacture saveAndFlush(DeclarationFacture lien);

    /** Les liens ACTIFS (non retirés) d'une déclaration, dans l'ordre d'ajout. */
    @Query("select l from DeclarationFacture l where l.declarationId = :declarationId and l.cabinetId = :cabinetId and l.retiree = false order by l.ajouteeLe, l.id")
    List<DeclarationFacture> liensActifs(@Param("declarationId") UUID declarationId, @Param("cabinetId") UUID cabinetId);

    /** Les liens ACTIFS de plusieurs déclarations (UNE requête, pour les listes). */
    @Query("select l from DeclarationFacture l where l.declarationId in :declarationIds and l.cabinetId = :cabinetId and l.retiree = false")
    List<DeclarationFacture> liensActifsDeDeclarations(@Param("declarationIds") Collection<UUID> declarationIds, @Param("cabinetId") UUID cabinetId);

    /** Les liens ACTIFS de ces factures, dans n'importe quelle déclaration : au plus un par facture (index unique partiel {@code ux_declaration_facture_active}). */
    @Query("select l from DeclarationFacture l where l.factureId in :factureIds and l.cabinetId = :cabinetId and l.retiree = false")
    List<DeclarationFacture> liensActifsDeFactures(@Param("factureIds") Collection<UUID> factureIds, @Param("cabinetId") UUID cabinetId);

    /** Le lien ACTIF d'une facture dans CETTE déclaration (le retrait). */
    @Query("select l from DeclarationFacture l where l.declarationId = :declarationId and l.factureId = :factureId and l.cabinetId = :cabinetId and l.retiree = false")
    Optional<DeclarationFacture> lienActif(@Param("declarationId") UUID declarationId, @Param("factureId") UUID factureId, @Param("cabinetId") UUID cabinetId);
}
