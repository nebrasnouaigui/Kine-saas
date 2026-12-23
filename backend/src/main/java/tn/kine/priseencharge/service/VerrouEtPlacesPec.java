package tn.kine.priseencharge.service;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.commun.erreur.Exceptions.Conflit;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.priseencharge.domain.PriseEnCharge;
import tn.kine.priseencharge.domain.PriseEnChargeRepository;
import tn.kine.priseencharge.domain.StatutAccord;
import tn.kine.rendezvous.service.ComptagePec;
import tn.kine.rendezvous.service.PlacesPec;
import tn.kine.rendezvous.service.RendezVousLecture;

/**
 * Séquence commune « verrou de la PEC, puis lecture des places » (m-8 de la revue S4) : utilisée par {@link ControleAccordPec} (port de l'agenda)
 * et par {@code PecService#rattacherSerie}. Ne prend JAMAIS le verrou praticien (ordre global : praticien, PEC, rendez-vous). Les places sont lues
 * APRÈS le verrou, par une requête fraîche.
 */
@Service
class VerrouEtPlacesPec {

    /** La PEC verrouillée et les places qui comptent encore normalement. */
    record Verrouillee(PriseEnCharge pec, PlacesPec places) {}

    private final PriseEnChargeRepository pecs;
    private final RendezVousLecture lecture;

    VerrouEtPlacesPec(PriseEnChargeRepository pecs, RendezVousLecture lecture) {
        this.pecs = pecs;
        this.lecture = lecture;
    }

    /**
     * @param patientId patient attendu, ou {@code null} pour ne pas le contrôler
     * @throws RessourceIntrouvable 404 : PEC absente du cabinet
     * @throws ValidationMetier     400 {@code pecId} INVALID : la PEC est d'un autre patient
     * @throws Conflit              409 PEC_VERROUILLEE : DEPOSEE ou REMBOURSEE
     */
    @Transactional(propagation = Propagation.MANDATORY)
    Verrouillee verrouillerEtLire(UUID pecId, UUID patientId) {
        PriseEnCharge p = pecs.findByIdForUpdate(pecId, TenantContext.courant()).orElseThrow(RessourceIntrouvable::new);
        if (patientId != null && !p.getPatientId().equals(patientId)) throw new ValidationMetier("pecId", "INVALID");
        if (p.getStatutCycle().verrouille()) throw new Conflit("PEC_VERROUILLEE");
        ComptagePec c = lecture.compter(List.of(pecId)).getOrDefault(pecId, ComptagePec.VIDE);
        return new Verrouillee(p, new PlacesPec(p.getStatutAccord() == StatutAccord.EN_ATTENTE,
                ReglesPec.placesNormales(p.getStatutAccord(), p.getNbAutorisees(), c.effectuesNormaux())));
    }
}
