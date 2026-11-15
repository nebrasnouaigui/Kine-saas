package tn.kine.audit.domain;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import tn.kine.audit.AuditAction;

/**
 * Seule lecture paginée du journal (A-6b) : le cabinet est un paramètre OBLIGATOIRE de la signature, il ne peut donc pas être oublié.
 * Tri fixe : plus récent en premier, puis identifiant décroissant. {@code depuis} inclusif, {@code avant} exclusif ; les autres filtres
 * sont facultatifs (nul = pas de filtre).
 */
public interface AuditLogRecherche {
    Page<AuditLog> rechercher(UUID cabinetId, Instant depuis, Instant avant, UUID utilisateurId, AuditAction action, int page, int size);
}
