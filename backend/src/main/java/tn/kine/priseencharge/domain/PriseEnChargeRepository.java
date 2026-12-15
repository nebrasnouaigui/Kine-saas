package tn.kine.priseencharge.domain;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Volontairement basé sur {@link Repository} : ni findById ni findAll ni suppression (règle ArchUnit R6, ADR-002). Chaque lecture porte le
 * cabinet en paramètre ET est filtrée par {@code @TenantId}. Aucune requête native. Pas de DELETE : le rôle SQL n'y a pas droit.
 */
public interface PriseEnChargeRepository extends Repository<PriseEnCharge, UUID>, PriseEnChargeRecherche {

    PriseEnCharge saveAndFlush(PriseEnCharge pec);

    Optional<PriseEnCharge> findByIdAndCabinetId(UUID id, UUID cabinetId);

    /** Verrou d'écriture (ADR-024, ordre global : praticien, PEC, rendez-vous) : {@code SELECT ... FOR UPDATE} jusqu'à la fin de la transaction. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PriseEnCharge p where p.id = :id and p.cabinetId = :cabinetId")
    Optional<PriseEnCharge> findByIdForUpdate(@Param("id") UUID id, @Param("cabinetId") UUID cabinetId);

    List<PriseEnCharge> findByCabinetIdAndIdIn(UUID cabinetId, Collection<UUID> ids);

    Optional<PriseEnCharge> findByCabinetIdAndBureauCnamAndAnneeAndNumeroOrdre(UUID cabinetId, String bureauCnam, short annee, int numeroOrdre);

    /** Le cabinet a-t-il déjà une PEC ? Sert à l'idempotence du jeu de démonstration. */
    boolean existsByCabinetId(UUID cabinetId);
}
