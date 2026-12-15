package tn.kine.facturation.domain;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Volontairement basé sur {@link Repository} : ni findById ni findAll ni suppression (règle ArchUnit R6, ADR-002). Chaque lecture porte le cabinet en paramètre
 * ET est filtrée par {@code @TenantId}. Aucune requête native. Pas de DELETE : le rôle SQL n'y a pas droit.
 */
public interface FactureSeanceRepository extends Repository<FactureSeance, UUID> {

    FactureSeance saveAndFlush(FactureSeance ligne);

    /** Les lignes d'une facture dans l'ordre d'impression (rang). */
    List<FactureSeance> findByFactureIdAndCabinetIdOrderByRangAsc(UUID factureId, UUID cabinetId);

    /** Vrai si la séance figure sur une facture ACTIVE (ligne non libérée) : la garde de statut et de détachement. */
    @Query("select count(l) > 0 from FactureSeance l where l.rendezVousId = :rendezVousId and l.cabinetId = :cabinetId and l.liberee = false")
    boolean existeActive(@Param("rendezVousId") UUID rendezVousId, @Param("cabinetId") UUID cabinetId);

    /** Les lignes de PLUSIEURS factures (UNE requête, impression en lot), par facture puis dans l'ordre d'impression (rang). */
    @Query("select l from FactureSeance l where l.factureId in :factureIds and l.cabinetId = :cabinetId order by l.factureId, l.rang")
    List<FactureSeance> findParFactures(@Param("factureIds") Collection<UUID> factureIds, @Param("cabinetId") UUID cabinetId);

    /** Les séances de la liste qui figurent sur une facture active, avec la facture (UNE requête, pour les listes et les signaux). */
    @Query("select l from FactureSeance l where l.rendezVousId in :ids and l.cabinetId = :cabinetId and l.liberee = false")
    List<FactureSeance> findActivesParRendezVous(@Param("ids") Collection<UUID> rendezVousIds, @Param("cabinetId") UUID cabinetId);
}
