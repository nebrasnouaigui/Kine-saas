package tn.kine.facturation.service;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.commun.erreur.Exceptions.Conflit;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.facturation.domain.FactureRepository;
import tn.kine.priseencharge.service.GardePecFacturee;

/**
 * Unique implémentation du port {@link GardePecFacturee} (R9, S6b T4) : une PEC qui a une facture CNAM active ne se rouvre pas (409 PEC_FACTUREE). Lecture seule,
 * aucun verrou (celui de la PEC est déjà pris par l'appelant).
 */
@Service
public class GardePecFactureeFacturation implements GardePecFacturee {

    private final FactureRepository factures;

    GardePecFactureeFacturation(FactureRepository factures) {
        this.factures = factures;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void verifierReouverture(UUID pecId) {
        if (factures.findActivePec(pecId, TenantContext.courant()).isPresent()) throw new Conflit("PEC_FACTUREE");
    }
}
