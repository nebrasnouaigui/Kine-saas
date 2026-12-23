package tn.kine.cabinet.service;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.cabinet.domain.ValidationFacturationRepository;
import tn.kine.commun.tenant.TenantContext;

/**
 * Garde-fou « facture réelle » (ADR-028, plan S6a 3.4) : vrai si et seulement si une ligne {@code validation_facturation} existe pour le cabinet
 * COURANT. Absente (défaut de tous les cabinets, démo comprise) : MODE ESSAI. Une requête par appel, jamais de cache (la levée par l'exploitant
 * est immédiate). L'API ne peut pas écrire cette table (droits SQL).
 */
@Service
public class FacturationReelle {

    private final ValidationFacturationRepository validations;

    public FacturationReelle(ValidationFacturationRepository validations) {
        this.validations = validations;
    }

    @Transactional(readOnly = true)
    public boolean reelle() {
        return reelle(TenantContext.courant());
    }

    @Transactional(readOnly = true)
    public boolean reelle(UUID cabinetId) {
        return validations.existsByCabinetId(cabinetId);
    }
}
