package tn.kine.audit.service;

import jakarta.persistence.criteria.Predicate;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.domain.AuditLog;
import tn.kine.audit.domain.AuditLogRepository;
import tn.kine.commun.securite.ContexteRequete;
import tn.kine.commun.securite.UtilisateurCourant;
import tn.kine.commun.tenant.TenantContext;

/**
 * Interface publique du module audit (ADR-006). Jamais de donnée de santé ni de PII dans {@code details}.
 */
@Service
public class AuditService {

    private final AuditLogRepository repository;
    private final NomsUtilisateurs noms;
    private final NomsPatients nomsPatients;
    private final Clock clock;

    public AuditService(AuditLogRepository repository, @Lazy NomsUtilisateurs noms, @Lazy NomsPatients nomsPatients, Clock clock) {
        this.repository = repository;
        this.noms = noms;
        this.nomsPatients = nomsPatients;
        this.clock = clock;
    }

    /**
     * Audit d'une action de l'utilisateur authentifié, dans la transaction de l'appelant (échec fermé :
     * si l'audit échoue, l'opération échoue). Exige une transaction ouverte.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void enregistrer(AuditAction action, TypeRessource type, UUID ressourceId, UUID patientId, Map<String, Object> details) {
        UtilisateurCourant u = TenantContext.utilisateurCourant()
                .orElseThrow(() -> new IllegalStateException("audit sans utilisateur authentifié"));
        enregistrerPour(u.cabinetId(), u.utilisateurId(), action, type, ressourceId, patientId, details);
    }

    /** Variante à contexte explicite (connexion : aucun utilisateur n'est encore authentifié). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void enregistrerPour(UUID cabinetId, UUID utilisateurId, AuditAction action, TypeRessource type, UUID ressourceId,
                                UUID patientId, Map<String, Object> details) {
        repository.save(new AuditLog(cabinetId, utilisateurId, action, type, ressourceId, patientId, clock.instant(),
                ContexteRequete.ip(), ContexteRequete.requestId(), details == null ? Map.of() : details));
    }

    /** Consultation du journal du cabinet, elle-même auditée (READ_AUDIT), dans la même transaction. */
    @Transactional
    public PageAudit consulter(UUID cabinetId, ZoneId fuseau, LocalDate from, LocalDate to, UUID utilisateurId,
                               AuditAction action, int page, int size) {
        Specification<AuditLog> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            p.add(cb.equal(root.get("cabinetId"), cabinetId));
            if (from != null) p.add(cb.greaterThanOrEqualTo(root.get("occurredAt"), from.atStartOfDay(fuseau).toInstant()));
            if (to != null) p.add(cb.lessThan(root.get("occurredAt"), to.plusDays(1).atStartOfDay(fuseau).toInstant()));
            if (utilisateurId != null) p.add(cb.equal(root.get("utilisateurId"), utilisateurId));
            if (action != null) p.add(cb.equal(root.get("action"), action));
            return cb.and(p.toArray(new Predicate[0]));
        };
        Page<AuditLog> resultat = repository.findAll(spec,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "occurredAt").and(Sort.by(Sort.Direction.DESC, "id"))));

        // Résolution par lot, à la lecture : auteurs, utilisateurs ciblés, patients (jamais stockés dans le journal).
        Set<UUID> idsUtilisateurs = new HashSet<>();
        Set<UUID> idsPatients = new HashSet<>();
        resultat.forEach(l -> {
            if (l.getUtilisateurId() != null) idsUtilisateurs.add(l.getUtilisateurId());
            if (l.getPatientId() != null) {
                idsPatients.add(l.getPatientId());
            } else if (l.getRessourceType() == TypeRessource.UTILISATEUR && l.getRessourceId() != null) {
                idsUtilisateurs.add(l.getRessourceId());
            }
        });
        Map<UUID, String> nomsUtilisateurs = idsUtilisateurs.isEmpty() ? Map.of() : noms.noms(cabinetId, idsUtilisateurs);
        Map<UUID, String> nomsDesPatients = idsPatients.isEmpty() ? Map.of() : nomsPatients.noms(cabinetId, idsPatients);

        List<EntreeAudit> contenu = resultat.stream().map(l -> new EntreeAudit(l.getId(), l.getOccurredAt(), l.getUtilisateurId(),
                l.getUtilisateurId() == null ? null : nomsUtilisateurs.get(l.getUtilisateurId()), l.getAction(), l.getRessourceType(),
                l.getRessourceId(), libelle(l, nomsUtilisateurs, nomsDesPatients), l.getPatientId(), l.getIp())).toList();

        Map<String, Object> details = new HashMap<>();
        details.put("page", page);
        if (from != null) details.put("from", from.toString());
        if (to != null) details.put("to", to.toString());
        if (action != null) details.put("action", action.name());
        enregistrer(AuditAction.READ_AUDIT, TypeRessource.AUDIT, null, null, details);
        return new PageAudit(contenu, page, size, resultat.getTotalElements());
    }

    private static String libelle(AuditLog l, Map<UUID, String> utilisateurs, Map<UUID, String> patients) {
        if (l.getPatientId() != null) return patients.get(l.getPatientId());
        if (l.getRessourceType() == TypeRessource.UTILISATEUR && l.getRessourceId() != null) return utilisateurs.get(l.getRessourceId());
        return null;
    }
}
