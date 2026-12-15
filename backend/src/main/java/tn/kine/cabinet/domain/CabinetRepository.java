package tn.kine.cabinet.domain;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

public interface CabinetRepository extends Repository<Cabinet, UUID> {
    Cabinet save(Cabinet cabinet);

    Optional<Cabinet> findById(UUID id);
}
