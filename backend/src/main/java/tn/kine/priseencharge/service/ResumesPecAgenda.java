package tn.kine.priseencharge.service;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.priseencharge.domain.PriseEnCharge;
import tn.kine.priseencharge.domain.PriseEnChargeRepository;
import tn.kine.rendezvous.service.ResumePec;
import tn.kine.rendezvous.service.ResumesPec;

/** Unique implémentation du port {@link ResumesPec} (R9) : pastille de l'agenda, par lot (deux requêtes quel que soit le nombre de PEC). */
@Service
public class ResumesPecAgenda implements ResumesPec {

    private final PriseEnChargeRepository pecs;
    private final CompteursPecService compteurs;

    public ResumesPecAgenda(PriseEnChargeRepository pecs, CompteursPecService compteurs) {
        this.pecs = pecs;
        this.compteurs = compteurs;
    }

    @Override
    public Map<UUID, ResumePec> resumes(Collection<UUID> pecIds) {
        if (pecIds.isEmpty()) return Map.of();
        UUID cabinetId = TenantContext.courant();
        var trouvees = pecs.findByCabinetIdAndIdIn(cabinetId, pecIds);
        Map<UUID, CompteursPecService.Detail> details = compteurs.de(cabinetId, trouvees);
        Map<UUID, ResumePec> resultat = new HashMap<>();
        for (PriseEnCharge p : trouvees) {
            Compteurs c = details.get(p.getId()).compteurs();
            resultat.put(p.getId(), new ResumePec(p.getId(), CodePec.formater(p.getBureauCnam(), p.getAnnee(), p.getNumeroOrdre()),
                    p.getStatutAccord().name(), c.restantes(), c.alerte()));
        }
        return resultat;
    }
}
