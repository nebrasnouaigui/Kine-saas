package tn.kine.cabinet.domain;

import java.util.UUID;
import org.springframework.data.repository.Repository;

/** Lecture seule (aucun save, aucune suppression) : la table n'est écrite que par l'exploitant. Filtré par {@code @TenantId} ET par le cabinet en paramètre. */
public interface ValidationFacturationRepository extends Repository<ValidationFacturation, UUID> {

    boolean existsByCabinetId(UUID cabinetId);
}
