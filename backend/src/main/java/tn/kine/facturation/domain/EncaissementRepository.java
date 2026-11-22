package tn.kine.facturation.domain;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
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
}
