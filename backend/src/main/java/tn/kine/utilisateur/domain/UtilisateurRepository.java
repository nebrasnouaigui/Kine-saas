package tn.kine.utilisateur.domain;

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
 * Volontairement basé sur {@link Repository} (et non JpaRepository) : pas de {@code findById} / {@code findAll}
 * hérités qui contourneraient le filtre par cabinet (ADR-002).
 */
public interface UtilisateurRepository extends Repository<Utilisateur, UUID> {

    Utilisateur save(Utilisateur utilisateur);

    Utilisateur saveAndFlush(Utilisateur utilisateur);

    /** Recherche globale : seule exception au filtre par cabinet (connexion). Verrou pour fiabiliser le compteur d'échecs. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Utilisateur> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    List<Utilisateur> findAllByCabinetIdOrderByNomAscPrenomAsc(UUID cabinetId);

    Optional<Utilisateur> findByIdAndCabinetId(UUID id, UUID cabinetId);

    /**
     * Verrou d'écriture sur la ligne d'un utilisateur du cabinet : sert de verrou par praticien pour sérialiser les écritures de
     * créneaux (ADR-022). JPQL, donc sans requête native (règle ArchUnit R3).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u.id from Utilisateur u where u.id = :id and u.cabinetId = :cabinetId")
    Optional<UUID> verrouillerParIdEtCabinet(@Param("id") UUID id, @Param("cabinetId") UUID cabinetId);

    List<Utilisateur> findAllByCabinetIdAndIdIn(UUID cabinetId, Collection<UUID> ids);

    /** Praticiens (ADR-020) : utilisateurs de rôle donné ET actifs du cabinet, triés par nom. */
    List<Utilisateur> findAllByCabinetIdAndRoleAndActifTrueOrderByNomAscPrenomAsc(UUID cabinetId, Role role);
}
