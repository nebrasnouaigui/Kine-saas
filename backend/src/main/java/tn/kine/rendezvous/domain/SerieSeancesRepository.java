package tn.kine.rendezvous.domain;

import java.util.UUID;
import org.springframework.data.repository.Repository;

/** Ni findById ni findAll ni suppression (règle ArchUnit R6, ADR-002) : une série est créée puis jamais modifiée. */
public interface SerieSeancesRepository extends Repository<SerieSeances, UUID> {

    SerieSeances saveAndFlush(SerieSeances serie);

    /** Le cabinet a-t-il déjà une série ? Sert à l'idempotence du jeu de démonstration. */
    boolean existsByCabinetId(UUID cabinetId);
}
