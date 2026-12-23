package tn.kine.rendezvous.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/** Ni findById ni findAll ni suppression (règle ArchUnit R6, ADR-002) : une série est créée puis jamais modifiée. */
public interface SerieSeancesRepository extends Repository<SerieSeances, UUID> {

    SerieSeances saveAndFlush(SerieSeances serie);

    Optional<SerieSeances> findByIdAndCabinetId(UUID id, UUID cabinetId);

    /** Séries d'un patient, de la plus récente à la plus ancienne. */
    List<SerieSeances> findByCabinetIdAndPatientIdOrderByDateDebutDescCreatedAtDescIdAsc(UUID cabinetId, UUID patientId);

    /** Le cabinet a-t-il déjà une série ? Sert à l'idempotence du jeu de démonstration. */
    boolean existsByCabinetId(UUID cabinetId);
}
