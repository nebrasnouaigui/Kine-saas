package tn.kine.facturation.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/**
 * Volontairement basé sur {@link Repository} : ni findById ni findAll ni suppression (règle ArchUnit R6, ADR-002). Chaque lecture porte le cabinet en
 * paramètre ET est filtrée par {@code @TenantId}. Aucune requête native. Pas de DELETE : le rôle SQL n'y a pas droit.
 */
public interface RecuRepository extends Repository<Recu, UUID> {

    Recu saveAndFlush(Recu recu);

    Optional<Recu> findByIdAndCabinetId(UUID id, UUID cabinetId);

    Optional<Recu> findByPaiementIdAndCabinetId(UUID paiementId, UUID cabinetId);

    /** Les reçus de plusieurs paiements (UNE requête). */
    List<Recu> findByPaiementIdInAndCabinetId(Collection<UUID> paiementIds, UUID cabinetId);
}
