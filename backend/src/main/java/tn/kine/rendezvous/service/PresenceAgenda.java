package tn.kine.rendezvous.service;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.rendezvous.domain.RendezVousRepository;
import tn.kine.rendezvous.domain.SerieSeancesRepository;
import tn.kine.rendezvous.domain.StatutRendezVous;

/**
 * Question booléenne posée par les premiers pas (S-UI-4a) : le cabinet a-t-il au moins une série, ou un rendez-vous planifié (statut PLANIFIE ou EFFECTUE : un
 * rendez-vous annulé ou absent ne compte pas) ? Aucune ligne n'est chargée ni renvoyée ; aucun audit.
 */
@Service
public class PresenceAgenda {

    private final SerieSeancesRepository series;
    private final RendezVousRepository rendezVous;

    public PresenceAgenda(SerieSeancesRepository series, RendezVousRepository rendezVous) {
        this.series = series;
        this.rendezVous = rendezVous;
    }

    @Transactional(readOnly = true)
    public boolean auMoinsUneSerieOuUnRendezVousPlanifie(UUID cabinetId) {
        return series.existsByCabinetId(cabinetId) || rendezVous.existsByCabinetIdAndStatutIn(cabinetId, StatutRendezVous.ACTIFS);
    }
}
