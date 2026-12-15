package tn.kine.patient.service;

import java.util.ArrayList;
import java.util.List;
import tn.kine.patient.ChampManquant;
import tn.kine.patient.domain.Patient;
import tn.kine.patient.service.PolitiquePatient.Exigence;

/** S2-14 : champs « signalés » par la politique qui manquent à la fiche (fonction pure). L'affiliation n'en fait JAMAIS partie (S2-11). */
public final class FicheCompletude {

    private FicheCompletude() {}

    public static List<ChampManquant> champsManquants(Patient p, PolitiquePatient politique) {
        List<ChampManquant> manquants = new ArrayList<>();
        if (politique.signalees().contains(Exigence.PIECE_IDENTITE) && !p.aPieceIdentite()) {
            manquants.add(ChampManquant.PIECE_IDENTITE);
        }
        if (politique.signalees().contains(Exigence.PRESCRIPTEUR_OU_PATHOLOGIE) && !p.aPrescripteurOuPathologie()) {
            manquants.add(ChampManquant.PRESCRIPTEUR_OU_PATHOLOGIE);
        }
        return manquants;
    }
}
