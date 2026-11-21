package tn.kine.priseencharge.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.priseencharge.domain.PriseEnCharge;
import tn.kine.rendezvous.service.ComptagePec;
import tn.kine.rendezvous.service.RendezVousLecture;

/** Compteurs d'un lot de PEC (ADR-024) : UNE requête groupée de {@link RendezVousLecture}, première et dernière séance en date locale du cabinet. */
@Component
class CompteursPecService {

    /** Compteurs et dates des séances faites (nulles s'il n'y en a pas). */
    record Detail(Compteurs compteurs, LocalDate premiere, LocalDate derniere) {}

    private final RendezVousLecture lecture;
    private final CabinetService cabinets;

    CompteursPecService(RendezVousLecture lecture, CabinetService cabinets) {
        this.lecture = lecture;
        this.cabinets = cabinets;
    }

    Map<UUID, Detail> de(UUID cabinetId, Collection<PriseEnCharge> pecs) {
        if (pecs.isEmpty()) return Map.of();
        Map<UUID, ComptagePec> comptes = lecture.compter(pecs.stream().map(PriseEnCharge::getId).toList());
        ZoneId fuseau = ZoneId.of(cabinets.parametres(cabinetId).fuseau());
        Map<UUID, Detail> resultat = new HashMap<>();
        for (PriseEnCharge p : pecs) {
            ComptagePec c = comptes.getOrDefault(p.getId(), ComptagePec.VIDE);
            resultat.put(p.getId(), new Detail(ReglesPec.compteurs(p.getStatutAccord(), p.getNbPrescrites(), p.getNbAutorisees(), c.effectuesNormaux(),
                    c.effectuesHorsAccord(), c.planifies()), local(c.premierEffectue(), fuseau), local(c.dernierEffectue(), fuseau)));
        }
        return resultat;
    }

    private static LocalDate local(Instant i, ZoneId fuseau) {
        return i == null ? null : i.atZone(fuseau).toLocalDate();
    }

    static List<String> aucun() {
        return List.of();
    }
}
