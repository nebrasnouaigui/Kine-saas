package tn.kine.audit.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.service.AuditService;
import tn.kine.audit.service.PageAudit;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;
import tn.kine.commun.tenant.TenantContext;

@RestController
@RequestMapping("/api/v1/audit-logs")
@Validated
public class AuditController {

    @Schema(name = "AuditLog")
    public record AuditLogDto(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id, @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant occurredAt, @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID utilisateurId, @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String utilisateurNom,
                              @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AuditAction action, @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) TypeRessource ressourceType, @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID ressourceId,
                              @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String ressourceLibelle, @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) UUID patientId, @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String ip) {}

    @Schema(name = "PageAuditLog")
    public record PageAuditLog(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<AuditLogDto> content, @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int page, @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int size, @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalElements) {}

    private final AuditService audit;
    private final CabinetService cabinets;

    public AuditController(AuditService audit, CabinetService cabinets) {
        this.audit = audit;
        this.cabinets = cabinets;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('AUDIT_LIRE')")
    public PageAuditLog lister(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID utilisateurId,
            @RequestParam(required = false) UUID patientId,
            @RequestParam(required = false) AuditAction action,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ValidationMetier("to", "OUT_OF_RANGE"); // avant consulter() : pas d'audit READ_AUDIT pour une requête refusée
        }
        UUID cabinetId = TenantContext.courant();
        // Les dates from/to sont interprétées dans le fuseau du cabinet (ADR-009).
        ZoneId fuseau = cabinets.trouver(cabinetId).map(c -> ZoneId.of(c.fuseau())).orElse(ZoneId.of("Africa/Tunis"));
        PageAudit r = audit.consulter(cabinetId, fuseau, from, to, utilisateurId, patientId, action, page, size);
        return new PageAuditLog(r.content().stream().map(e -> new AuditLogDto(e.id(), e.occurredAt(), e.utilisateurId(),
                e.utilisateurNom(), e.action(), e.ressourceType(), e.ressourceId(), e.ressourceLibelle(), e.patientId(), e.ip())).toList(),
                r.page(), r.size(), r.totalElements());
    }
}
