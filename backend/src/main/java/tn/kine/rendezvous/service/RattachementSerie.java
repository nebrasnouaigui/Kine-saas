package tn.kine.rendezvous.service;

import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.commun.erreur.Exceptions.ConflitAvecDetails;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.rendezvous.domain.RendezVous;
import tn.kine.rendezvous.domain.RendezVousRepository;
import tn.kine.rendezvous.domain.SerieSeances;
import tn.kine.rendezvous.domain.SerieSeancesRepository;
import tn.kine.rendezvous.domain.StatutRendezVous;

/**
 * Rattachement après coup d'une SÉRIE à une PEC (S4-19). Appelé par {@code PecService} DANS sa transaction, APRÈS son propre verrou de PEC
 * (ordre global des verrous : praticien, PEC, rendez-vous). Aucune comparaison entre la date d'une séance et celle de la PEC : seul le nombre
 * de places normales décide du hors accord ({@link Repartition}). Tout ou rien : un surplus sans confirmation n'écrit RIEN.
 */
@Service
public class RattachementSerie {

    /** @param nbRattaches rendez-vous rattachés ; @param nbHorsAccord parmi eux, ceux posés hors accord ; @param rendezVousIds les rattachés */
    public record Resultat(int nbRattaches, int nbHorsAccord, List<UUID> rendezVousIds) {}

    private final RendezVousRepository rendezVous;
    private final SerieSeancesRepository series;
    private final Clock clock;

    public RattachementSerie(RendezVousRepository rendezVous, SerieSeancesRepository series, Clock clock) {
        this.rendezVous = rendezVous;
        this.series = series;
        this.clock = clock;
    }

    /**
     * @throws RessourceIntrouvable   404 : la série n'est pas du cabinet
     * @throws ValidationMetier       400 {@code serieId} INVALID : la série est d'un autre patient
     * @throws ConflitAvecDetails     409 HORS_ACCORD_CONFIRMATION_REQUISE (extension {@code nbHorsAccord}) : surplus sans confirmation
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Resultat rattacher(UUID serieId, UUID pecId, UUID patientId, PlacesPec places, boolean confirmer) {
        UUID cabinetId = TenantContext.courant();
        SerieSeances serie = series.findByIdAndCabinetId(serieId, cabinetId).orElseThrow(RessourceIntrouvable::new);
        if (!serie.getPatientId().equals(patientId)) throw new ValidationMetier("serieId", "INVALID");

        List<RendezVous> lot = rendezVous.findByCabinetIdAndSerieIdAndPecIdIsNullOrderByDebutAscIdAsc(cabinetId, serieId);
        List<Repartition.Seance> effectues = lot.stream().filter(r -> r.getStatut() == StatutRendezVous.EFFECTUE)
                .map(r -> new Repartition.Seance(r.getId(), r.getDebut())).toList();
        Repartition.Resultat repartition = Repartition.repartir(places, effectues.size());
        if (repartition.horsAccord() > 0 && !confirmer) {
            throw new ConflitAvecDetails("HORS_ACCORD_CONFIRMATION_REQUISE", Map.of("nbHorsAccord", repartition.horsAccord()));
        }
        Set<UUID> horsAccord = new HashSet<>(Repartition.designerHorsAccord(effectues, repartition.normales()));
        var maintenant = clock.instant();
        for (RendezVous r : lot) {
            r.rattacher(pecId, horsAccord.contains(r.getId()), maintenant);
            rendezVous.saveAndFlush(r);
        }
        if (serie.getPecId() == null) { // un pec_id déjà posé sur la série n'est jamais écrasé (m-5)
            serie.rattacher(pecId);
            series.saveAndFlush(serie);
        }
        return new Resultat(lot.size(), horsAccord.size(), lot.stream().map(RendezVous::getId).toList());
    }
}
