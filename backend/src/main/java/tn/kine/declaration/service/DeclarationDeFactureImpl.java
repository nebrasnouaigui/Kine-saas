package tn.kine.declaration.service;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.declaration.domain.Declaration;
import tn.kine.declaration.domain.DeclarationFacture;
import tn.kine.declaration.domain.DeclarationFactureRepository;
import tn.kine.declaration.domain.DeclarationRepository;
import tn.kine.facturation.service.DeclarationDeFacture;

/**
 * UNIQUE implémentation du port {@link DeclarationDeFacture} de la facturation (R9, S7a) : donne à la facturation la déclaration ACTIVE d'une facture, pour la garde d'avoir
 * et pour {@code FactureRef.declaration}. Lecture seule, filtrée par cabinet, aucun verrou, aucun audit (l'appelant audite son cas d'usage).
 */
@Service
public class DeclarationDeFactureImpl implements DeclarationDeFacture {

    private final DeclarationFactureRepository liens;
    private final DeclarationRepository declarations;

    public DeclarationDeFactureImpl(DeclarationFactureRepository liens, DeclarationRepository declarations) {
        this.liens = liens;
        this.declarations = declarations;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<RefDeclaration> actuelle(UUID factureId) {
        return Optional.ofNullable(actuelles(List.of(factureId)).get(factureId));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, RefDeclaration> actuelles(Collection<UUID> factureIds) {
        Map<UUID, RefDeclaration> resultat = new HashMap<>();
        if (factureIds.isEmpty()) return resultat;
        UUID cabinetId = TenantContext.courant();
        List<DeclarationFacture> actifs = liens.liensActifsDeFactures(factureIds, cabinetId);
        if (actifs.isEmpty()) return resultat;
        Map<UUID, Declaration> parId = new HashMap<>();
        declarations.findByCabinetIdAndIdIn(cabinetId, actifs.stream().map(DeclarationFacture::getDeclarationId).distinct().toList())
                .forEach(d -> parId.put(d.getId(), d));
        for (DeclarationFacture l : actifs) {
            Declaration d = parId.get(l.getDeclarationId());
            if (d != null) resultat.put(l.getFactureId(), new RefDeclaration(d.getId(), DeclarationService.codeAffiche(d), d.getStatut().name(), d.getDateDepot()));
        }
        return resultat;
    }
}
