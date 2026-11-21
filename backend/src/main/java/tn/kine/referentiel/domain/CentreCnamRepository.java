package tn.kine.referentiel.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/** Lecture seule (règle R10, ADR-026) : {@link Repository}, méthodes {@code find*} seulement, ni save ni delete, aucun {@code @Modifying}. */
public interface CentreCnamRepository extends Repository<CentreCnam, String> {

    List<CentreCnam> findAllByOrderByCodeAsc();

    Optional<CentreCnam> findByCode(String code);

    List<CentreCnam> findByCodeIn(Collection<String> codes);
}
