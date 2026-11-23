package tn.kine.facturation.domain;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Volontairement basé sur {@link Repository} : ni findById ni findAll ni suppression (règle ArchUnit R6, ADR-002). Chaque lecture porte le cabinet en
 * paramètre ET est filtrée par {@code @TenantId}. Aucune requête native. Pas de DELETE : le rôle SQL n'y a pas droit.
 */
public interface FactureRepository extends Repository<Facture, UUID> {

    Facture saveAndFlush(Facture facture);

    Optional<Facture> findByIdAndCabinetId(UUID id, UUID cabinetId);

    /** L'encaissement d'une facture (projection : aucune entité chargée), pour prendre le verrou de l'encaissement AVANT de relire la facture (ordre global des verrous). */
    @Query("select f.encaissementId from Facture f where f.id = :id and f.cabinetId = :cabinetId")
    Optional<UUID> findEncaissementId(@Param("id") UUID id, @Param("cabinetId") UUID cabinetId);

    /** La facture ACTIVE (FACTURE émise, non annulée) d'un encaissement : au plus une (index unique partiel {@code ux_facture_active}). */
    @Query("select f from Facture f where f.encaissementId = :encaissementId and f.cabinetId = :cabinetId"
            + " and f.type = tn.kine.facturation.domain.TypeFacture.FACTURE and f.statut = tn.kine.facturation.domain.StatutFacture.EMISE")
    Optional<Facture> findActive(@Param("encaissementId") UUID encaissementId, @Param("cabinetId") UUID cabinetId);

    /** La dernière FACTURE d'un encaissement, annulée ou non (l'écran montre une facture annulée et propose d'en émettre une autre). */
    Optional<Facture> findFirstByEncaissementIdAndCabinetIdAndTypeOrderByCreatedAtDescIdDesc(UUID encaissementId, UUID cabinetId, TypeFacture type);

    /** Les FACTURES (annulées ou non, jamais les avoirs) de plusieurs créances, la plus récente d'abord (UNE requête, pour les listes). */
    @Query("select f from Facture f where f.encaissementId in :ids and f.cabinetId = :cabinetId and f.type = tn.kine.facturation.domain.TypeFacture.FACTURE"
            + " order by f.createdAt desc, f.id desc")
    java.util.List<Facture> findFacturesDe(@Param("ids") java.util.Collection<UUID> encaissementIds, @Param("cabinetId") UUID cabinetId);

    // ---- facture CNAM d'une PEC (S6b) ----

    /** La facture CNAM ACTIVE (FACTURE émise, non annulée) d'une PEC : au plus une (index unique partiel {@code ux_facture_pec_active}). */
    @Query("select f from Facture f where f.pecId = :pecId and f.cabinetId = :cabinetId"
            + " and f.type = tn.kine.facturation.domain.TypeFacture.FACTURE and f.statut = tn.kine.facturation.domain.StatutFacture.EMISE")
    Optional<Facture> findActivePec(@Param("pecId") UUID pecId, @Param("cabinetId") UUID cabinetId);

    /** Facture OU avoir CNAM (pec_id non nul) : une facture de séance répond vide (404 uniforme sur /factures-pec). */
    @Query("select f from Facture f where f.id = :id and f.cabinetId = :cabinetId and f.pecId is not null")
    Optional<Facture> findPecByIdAndCabinetId(@Param("id") UUID id, @Param("cabinetId") UUID cabinetId);

    /** Facture OU avoir de SÉANCE (pec_id nul) : une facture CNAM répond vide (404 uniforme sur /factures). */
    @Query("select f from Facture f where f.id = :id and f.cabinetId = :cabinetId and f.pecId is null")
    Optional<Facture> findSeanceByIdAndCabinetId(@Param("id") UUID id, @Param("cabinetId") UUID cabinetId);

    /** La PEC d'une facture CNAM (projection : aucune entité chargée), pour prendre le verrou de la PEC AVANT de relire la facture (ordre global des verrous). */
    @Query("select f.pecId from Facture f where f.id = :id and f.cabinetId = :cabinetId and f.pecId is not null")
    Optional<UUID> findPecId(@Param("id") UUID id, @Param("cabinetId") UUID cabinetId);

    /** Les factures CNAM ACTIVES (FACTURE émise) parmi ces identifiants (UNE requête) : l'indication « facturée » des créances. */
    @Query("select f from Facture f where f.cabinetId = :cabinetId and f.type = tn.kine.facturation.domain.TypeFacture.FACTURE"
            + " and f.statut = tn.kine.facturation.domain.StatutFacture.EMISE and f.id in :ids")
    java.util.List<Facture> findActivesParIds(@Param("ids") java.util.Collection<UUID> ids, @Param("cabinetId") UUID cabinetId);
}
