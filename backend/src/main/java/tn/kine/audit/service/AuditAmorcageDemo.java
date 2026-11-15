package tn.kine.audit.service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.domain.AuditLog;
import tn.kine.audit.domain.AuditLogRepository;

/**
 * Chemin d'écriture RÉSERVÉ au chargeur du profil demo : ajoute une ligne d'historique FICTIF avec un horodatage choisi
 * (ADR-006, ADR-013). Garanties : INSERT uniquement (aucune mise à jour ni suppression, le rôle SQL applicatif n'a d'ailleurs
 * ni UPDATE ni DELETE sur audit_log), et ce bean n'existe pas hors du profil demo ; une règle ArchUnit interdit à tout code
 * hors {@code tn.kine.demo} de s'en servir. Le fonctionnement normal reste {@link AuditService} (horodatage = horloge).
 */
@Service
@Profile("demo")
public class AuditAmorcageDemo {

    /** Préfixe de request_id qui marque les lignes de démonstration (détection d'un jeu déjà chargé). */
    public static final String PREFIXE_REQUEST_ID = "demo-";

    private final AuditLogRepository repository;

    public AuditAmorcageDemo(AuditLogRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void ajouter(UUID cabinetId, UUID utilisateurId, AuditAction action, TypeRessource type, UUID ressourceId,
                        Instant occurredAt, String ip, String requestId, Map<String, Object> details) {
        repository.save(new AuditLog(cabinetId, utilisateurId, action, type, ressourceId, null, occurredAt, ip, requestId,
                details == null ? Map.of() : details));
    }

    @Transactional(readOnly = true)
    public boolean dejaAmorce(UUID cabinetId) {
        Specification<AuditLog> spec = (root, query, cb) -> cb.and(
                cb.equal(root.get("cabinetId"), cabinetId),
                cb.like(root.get("requestId"), PREFIXE_REQUEST_ID + "%"));
        return repository.count(spec) > 0;
    }
}
