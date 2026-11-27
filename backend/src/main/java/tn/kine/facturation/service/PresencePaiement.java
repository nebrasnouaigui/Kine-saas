package tn.kine.facturation.service;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.facturation.domain.PaiementPatientRepository;
import tn.kine.facturation.domain.TypePaiement;

/** Question booléenne posée par les premiers pas (S-UI-4a) : le cabinet a-t-il au moins un paiement saisi (hors annulation) ? Aucun montant n'est lu ; aucun audit. */
@Service
public class PresencePaiement {

    private final PaiementPatientRepository paiements;

    public PresencePaiement(PaiementPatientRepository paiements) {
        this.paiements = paiements;
    }

    @Transactional(readOnly = true)
    public boolean auMoinsUn(UUID cabinetId) {
        return paiements.existsByCabinetIdAndType(cabinetId, TypePaiement.PAIEMENT);
    }
}
