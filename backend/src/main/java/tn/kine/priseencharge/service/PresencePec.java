package tn.kine.priseencharge.service;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.priseencharge.domain.PriseEnChargeRepository;

/** Question booléenne posée par les premiers pas (S-UI-4a) : le cabinet a-t-il au moins une PEC (quel que soit son statut) ? Aucune PEC n'est chargée ; aucun audit. */
@Service
public class PresencePec {

    private final PriseEnChargeRepository pecs;

    public PresencePec(PriseEnChargeRepository pecs) {
        this.pecs = pecs;
    }

    @Transactional(readOnly = true)
    public boolean auMoinsUne(UUID cabinetId) {
        return pecs.existsByCabinetId(cabinetId);
    }
}
