package tn.kine.premierspas;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/**
 * Volontairement basé sur {@link Repository} : ni findById ni findAll ni suppression (règle ArchUnit R6, ADR-002). Chaque lecture porte le cabinet en paramètre ET
 * est filtrée par {@code @TenantId}. Pas de DELETE : le rôle SQL applicatif n'y a pas droit.
 */
public interface OnboardingUtilisateurRepository extends Repository<OnboardingUtilisateur, UUID> {

    Optional<OnboardingUtilisateur> findByCabinetIdAndUtilisateurId(UUID cabinetId, UUID utilisateurId);

    OnboardingUtilisateur save(OnboardingUtilisateur preference);
}
