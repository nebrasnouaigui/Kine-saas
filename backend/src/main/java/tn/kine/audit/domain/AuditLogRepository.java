package tn.kine.audit.domain;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

/** Ajout et lecture par spécification uniquement ; AuditService impose toujours {@code cabinet_id} dans la spécification. */
public interface AuditLogRepository extends Repository<AuditLog, UUID>, JpaSpecificationExecutor<AuditLog> {
    AuditLog save(AuditLog ligne);
}
