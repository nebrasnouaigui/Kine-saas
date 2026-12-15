package tn.kine.priseencharge.service;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.rendezvous.service.ControleAccord;
import tn.kine.rendezvous.service.PlacesPec;

/**
 * Unique implémentation du port {@link ControleAccord} (R9). Prend le verrou de la PEC (ordre global : praticien, PEC, rendez-vous) ; ne prend
 * JAMAIS le verrou praticien (règle ArchUnit), puis lit les places restantes APRÈS le verrou ({@link VerrouEtPlacesPec}).
 */
@Service
public class ControleAccordPec implements ControleAccord {

    private final VerrouEtPlacesPec verrou;

    ControleAccordPec(VerrouEtPlacesPec verrou) {
        this.verrou = verrou;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public PlacesPec verrouillerEtLire(UUID pecId, UUID patientId) {
        return verrou.verrouillerEtLire(pecId, patientId).places();
    }
}
