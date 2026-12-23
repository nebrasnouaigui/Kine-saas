package tn.kine.facturation.domain;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Volontairement basé sur {@link Repository} : ni findById ni findAll ni suppression (règle ArchUnit R6, ADR-002). Chaque lecture porte le cabinet en
 * paramètre ET est filtrée par {@code @TenantId}. Aucune requête native. Pas de DELETE : le rôle SQL n'y a pas droit.
 */
public interface EncaissementRepository extends Repository<Encaissement, UUID> {

    Encaissement saveAndFlush(Encaissement encaissement);

    /** Vrai si le cabinet a déjà au moins une créance (idempotence du chargeur de démonstration). */
    boolean existsByCabinetId(UUID cabinetId);

    Optional<Encaissement> findByIdAndCabinetId(UUID id, UUID cabinetId);

    Optional<Encaissement> findByRendezVousIdAndCabinetId(UUID rendezVousId, UUID cabinetId);

    /**
     * Verrou d'écriture ({@code FOR UPDATE}, ordre global : praticien, PEC, rendez-vous, encaissement, compteur) : une seconde écriture ATTEND la première
     * (sérialisation) au lieu d'échouer. Pas {@code PESSIMISTIC_FORCE_INCREMENT} : Hibernate l'exécute en {@code NOWAIT}, donc la perdante échouerait en 500.
     * L'incrément de version (détection de la double soumission) est fait par {@link Encaissement#toucher}, appelé par chaque écriture sous ce verrou.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Encaissement e where e.id = :id and e.cabinetId = :cabinetId")
    Optional<Encaissement> findByIdForUpdate(@Param("id") UUID id, @Param("cabinetId") UUID cabinetId);

    /** Les créances de plusieurs identifiants (UNE requête, par exemple les patients de la caisse). */
    java.util.List<Encaissement> findByIdInAndCabinetId(java.util.Collection<UUID> ids, UUID cabinetId);

    /** Part du solde : reste à charge moins les paiements plus les annulations, calculée en SQL (jamais stockée). */
    String SOLDE_RESTANT = "(e.statut = tn.kine.facturation.domain.StatutEncaissement.OUVERTE and e.resteAChargeMillimes > (select coalesce(sum(case when p.type ="
            + " tn.kine.facturation.domain.TypePaiement.PAIEMENT then p.montantMillimes else -p.montantMillimes end), 0) from PaiementPatient p"
            + " where p.encaissementId = e.id and p.cabinetId = e.cabinetId))";

    /** Impayés du cabinet (ou toutes les créances) : UNE page, la plus récente d'abord, sans requête par ligne. {@code soldeRestant} vrai = OUVERTES au solde > 0. */
    @Query(value = "select e from Encaissement e where e.cabinetId = :cabinetId and (:soldeRestant = false or " + SOLDE_RESTANT + ") order by e.createdAt desc, e.id desc",
            countQuery = "select count(e) from Encaissement e where e.cabinetId = :cabinetId and (:soldeRestant = false or " + SOLDE_RESTANT + ")")
    Page<Encaissement> pageDuCabinet(@Param("cabinetId") UUID cabinetId, @Param("soldeRestant") boolean soldeRestant, Pageable pageable);

    /** Même liste, restreinte à un patient. */
    @Query(value = "select e from Encaissement e where e.cabinetId = :cabinetId and e.patientId = :patientId and (:soldeRestant = false or " + SOLDE_RESTANT
            + ") order by e.createdAt desc, e.id desc",
            countQuery = "select count(e) from Encaissement e where e.cabinetId = :cabinetId and e.patientId = :patientId and (:soldeRestant = false or " + SOLDE_RESTANT + ")")
    Page<Encaissement> pageDuPatient(@Param("cabinetId") UUID cabinetId, @Param("patientId") UUID patientId, @Param("soldeRestant") boolean soldeRestant, Pageable pageable);

    /** Les créances d'un statut pour ces séances (UNE requête, agenda D-120). */
    java.util.List<Encaissement> findByRendezVousIdInAndCabinetIdAndStatut(java.util.Collection<UUID> rendezVousIds, UUID cabinetId, StatutEncaissement statut);

    /** Les créances d'un patient dans un statut (bornées par nature : une par séance). */
    java.util.List<Encaissement> findByPatientIdAndCabinetIdAndStatut(UUID patientId, UUID cabinetId, StatutEncaissement statut);

    /**
     * Parmi ces séances, celles dont une créance NON ABANDONNÉE a été figée SANS PEC (S6b, ENCAISSEE_HORS_CNAM : les facturer à la CNAM doublerait la facture ou
     * le paiement du patient). Projection, UNE requête.
     */
    @Query("select e.rendezVousId from Encaissement e where e.cabinetId = :cabinetId and e.pecId is null and e.rendezVousId in :ids"
            + " and e.statut <> tn.kine.facturation.domain.StatutEncaissement.ABANDONNEE")
    java.util.List<UUID> rendezVousSansPec(@Param("ids") java.util.Collection<UUID> ids, @Param("cabinetId") UUID cabinetId);

    /** Séance d'une créance (projection : AUCUNE entité n'est chargée avant le verrou). */
    @Query("select e.rendezVousId from Encaissement e where e.id = :id and e.cabinetId = :cabinetId")
    Optional<UUID> findRendezVousId(@Param("id") UUID id, @Param("cabinetId") UUID cabinetId);

    /** Identifiant de la créance d'une séance (projection : AUCUNE entité n'est chargée, pour prendre le verrou ensuite sans état périmé). */
    @Query("select e.id from Encaissement e where e.rendezVousId = :rendezVousId and e.cabinetId = :cabinetId")
    Optional<UUID> findIdByRendezVous(@Param("rendezVousId") UUID rendezVousId, @Param("cabinetId") UUID cabinetId);
}
