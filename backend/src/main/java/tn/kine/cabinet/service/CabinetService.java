package tn.kine.cabinet.service;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.cabinet.domain.Cabinet;
import tn.kine.cabinet.domain.CabinetRepository;

@Service
public class CabinetService {

    private final CabinetRepository repository;
    private final Clock clock;

    public CabinetService(CabinetRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public CabinetInfo creer(String nom, String fuseau) {
        try {
            ZoneId.of(fuseau);
        } catch (DateTimeException e) {
            throw new IllegalArgumentException("fuseau invalide");
        }
        return versInfo(repository.save(new Cabinet(nom, fuseau, clock.instant())));
    }

    @Transactional(readOnly = true)
    public Optional<CabinetInfo> trouver(UUID id) {
        return repository.findById(id).map(CabinetService::versInfo);
    }

    private static CabinetInfo versInfo(Cabinet c) {
        return new CabinetInfo(c.getId(), c.getNom(), c.getFuseau(), c.isActif());
    }
}
