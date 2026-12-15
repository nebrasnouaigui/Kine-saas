package tn.kine.cabinet.domain;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/**
 * Volontairement basé sur {@link Repository} (ni findById ni findAll ni deleteAll : ADR-002). Chaque lecture porte le cabinet en paramètre ET est
 * filtrée par {@code @TenantId}. Le {@code delete} est permis : suppression physique et auditée d'un jour férié, seule table dans ce cas (ADR-027).
 */
public interface JourFerieRepository extends Repository<JourFerie, UUID> {

    /** La contrainte {@code ux_jour_ferie_cabinet_jour} arbitre les courses : le flush remonte la violation dans la transaction. */
    JourFerie saveAndFlush(JourFerie jourFerie);

    void delete(JourFerie jourFerie);

    Optional<JourFerie> findByIdAndCabinetId(UUID id, UUID cabinetId);

    boolean existsByCabinetIdAndJour(UUID cabinetId, LocalDate jour);

    /** Bornes incluses, par ordre de date (index de la contrainte d'unicité). */
    List<JourFerie> findByCabinetIdAndJourBetweenOrderByJourAsc(UUID cabinetId, LocalDate de, LocalDate a);
}
