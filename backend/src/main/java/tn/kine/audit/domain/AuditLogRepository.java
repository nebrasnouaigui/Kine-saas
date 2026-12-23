package tn.kine.audit.domain;

import java.util.UUID;
import org.springframework.data.repository.Repository;

/**
 * Ajout et lecture filtrée par cabinet uniquement (A-6b) : ni JpaSpecificationExecutor, ni findAll, ni suppression générique
 * (règle ArchUnit). La lecture paginée passe par {@link AuditLogRecherche}, qui exige le cabinet.
 */
public interface AuditLogRepository extends Repository<AuditLog, UUID>, AuditLogRecherche {
    AuditLog save(AuditLog ligne);

    boolean existsByCabinetIdAndRequestIdStartingWith(UUID cabinetId, String prefixeRequestId);
}
