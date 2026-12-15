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

    // ---- propositions de déclaration (S7a, ADR-031 point 3) ----

    /**
     * Le prédicat « proposable à la déclaration », écrit UNE FOIS pour la liste et les comptes : une FACTURE (pas un avoir) EMISE (pas annulée), liée à une PEC, RÉELLE (pas
     * d'essai) et qui ne figure dans aucune déclaration ACTIVE (lien non retiré). C'est le même verdict que {@code ReglesDeclarabilite} du module déclaration ;
     * {@code ProposablesCoherenceTest} les compare sur une matrice. DÉROGATION au plan à signaler : la sous-requête désigne l'entité {@code DeclarationFacture} PAR SON NOM dans le
     * texte JPQL (aucune dépendance de code de la facturation vers la déclaration : ArchUnit ne la voit pas, et Spring Data valide la requête au démarrage) ; c'est le seul moyen de
     * ne pas charger tout l'historique des factures déjà déclarées.
     */
    String PROPOSABLE = "f.cabinetId = :cabinetId and f.type = tn.kine.facturation.domain.TypeFacture.FACTURE and f.statut = tn.kine.facturation.domain.StatutFacture.EMISE"
            + " and f.pecId is not null and f.essai = false"
            + " and not exists (select 1 from DeclarationFacture l where l.factureId = f.id and l.cabinetId = :cabinetId and l.retiree = false)";

    /** Les factures proposables du cabinet, par année puis numéro (UNE requête). */
    @Query("select f from Facture f where " + PROPOSABLE + " order by f.annee, f.numero, f.id")
    java.util.List<Facture> proposables(@Param("cabinetId") UUID cabinetId);

    @Query("select count(f) from Facture f where " + PROPOSABLE)
    long compterProposables(@Param("cabinetId") UUID cabinetId);

    /** Les proposables dont la dernière séance est STRICTEMENT avant la limite (jour du cabinet moins le seuil : « plus de N jours »). */
    @Query("select count(f) from Facture f where " + PROPOSABLE + " and f.dateDerniereSeance < :limite")
    long compterProposablesAvant(@Param("cabinetId") UUID cabinetId, @Param("limite") java.time.LocalDate limite);

    /** Les factures CNAM émises qui seraient proposables sans leur caractère d'essai (l'écran dit combien sont ignorées). */
    @Query("select count(f) from Facture f where f.cabinetId = :cabinetId and f.type = tn.kine.facturation.domain.TypeFacture.FACTURE"
            + " and f.statut = tn.kine.facturation.domain.StatutFacture.EMISE and f.pecId is not null and f.essai = true")
    long compterEssaiIgnorees(@Param("cabinetId") UUID cabinetId);

    /** Factures OU avoirs de CES identifiants dans le cabinet (UNE requête) : toute autre facture est absente (404 uniforme). */
    java.util.List<Facture> findByCabinetIdAndIdIn(UUID cabinetId, java.util.Collection<UUID> ids);

    /** Factures OU avoirs CNAM (pec_id non nul) de CES identifiants dans le cabinet (UNE requête, impression en lot) : toute autre facture est absente. */
    @Query("select f from Facture f where f.id in :ids and f.cabinetId = :cabinetId and f.pecId is not null")
    java.util.List<Facture> findPecByIdInAndCabinetId(@Param("ids") java.util.Collection<UUID> ids, @Param("cabinetId") UUID cabinetId);

    /** Les PEC de ces factures, TRIÉES (projection : AUCUNE entité chargée ; le tri rend la lecture déterministe, le verrou retrie de toute façon), pour verrouiller les PEC AVANT de relire les factures (ordre global des verrous). */
    @Query("select distinct f.pecId from Facture f where f.cabinetId = :cabinetId and f.id in :ids and f.pecId is not null order by f.pecId")
    java.util.List<UUID> findPecIds(@Param("ids") java.util.Collection<UUID> ids, @Param("cabinetId") UUID cabinetId);

    /** Les factures CNAM ACTIVES (FACTURE émise) parmi ces identifiants (UNE requête) : l'indication « facturée » des créances. */
    @Query("select f from Facture f where f.cabinetId = :cabinetId and f.type = tn.kine.facturation.domain.TypeFacture.FACTURE"
            + " and f.statut = tn.kine.facturation.domain.StatutFacture.EMISE and f.id in :ids")
    java.util.List<Facture> findActivesParIds(@Param("ids") java.util.Collection<UUID> ids, @Param("cabinetId") UUID cabinetId);
}
