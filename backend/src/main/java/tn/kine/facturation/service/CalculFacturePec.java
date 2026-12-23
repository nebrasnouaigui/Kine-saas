package tn.kine.facturation.service;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;
import tn.kine.commun.montant.Millimes;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.facturation.domain.EncaissementRepository;
import tn.kine.facturation.service.SelectionSeancesFacturables.NonFacturable;
import tn.kine.facturation.service.SelectionSeancesFacturables.Resultat;
import tn.kine.facturation.service.SelectionSeancesFacturables.Seance;
import tn.kine.facturation.service.VuesFacturePec.LigneFacturePecVue;
import tn.kine.facturation.service.VuesFacturePec.SeanceNonFacturableVue;
import tn.kine.priseencharge.service.PecLecture.PecPourFacturation;
import tn.kine.rendezvous.service.RendezVousLecture;
import tn.kine.rendezvous.service.RendezVousLecture.SeanceEffectuee;

/**
 * Séances facturables d'une PEC et leurs montants (aperçu ET génération : UN seul calcul, donc jamais deux listes différentes). Le total est la SOMME des lignes
 * (millimes entiers), la TVA se calcule ensuite sur le TOTAL. UNE requête pour les séances et UNE pour les créances hors CNAM, quel que soit le nombre de séances.
 * Aucune écriture, aucun verrou, aucun audit.
 */
@Component
class CalculFacturePec {

    /** {@code facturables} et {@code lignes} sont parallèles (même ordre chronologique) ; {@code total} est la somme des lignes. */
    record Calcul(List<Seance> facturables, List<LigneFacturePecVue> lignes, List<SeanceNonFacturableVue> exclues, Millimes total) {}

    private final RendezVousLecture seances;
    private final EncaissementRepository encaissements;
    private final BaseFacturePec base;

    CalculFacturePec(RendezVousLecture seances, EncaissementRepository encaissements, BaseFacturePec base) {
        this.seances = seances;
        this.encaissements = encaissements;
        this.base = base;
    }

    BaseFacturation baseActive() {
        return base.code();
    }

    Calcul calculer(PecPourFacturation pec, ZoneId fuseau) {
        List<SeanceEffectuee> effectuees = seances.effectuesDeLaPec(pec.id());
        Set<UUID> horsCnam = new HashSet<>();
        if (!effectuees.isEmpty()) {
            horsCnam.addAll(encaissements.rendezVousSansPec(effectuees.stream().map(SeanceEffectuee::id).toList(), TenantContext.courant()));
        }
        Resultat selection = SelectionSeancesFacturables.selectionner(effectuees.stream().map(s -> new Seance(s.id(), s.debut(), s.horsAccord())).toList(),
                pec.autorisees(), horsCnam);
        Millimes tarif = pec.tarifCnam().orElse(Millimes.ZERO);
        Millimes total = Millimes.ZERO;
        List<LigneFacturePecVue> lignes = new ArrayList<>();
        for (Seance s : selection.facturables()) {
            Millimes ligne = base.montantTtc(s, tarif);
            total = total.plus(ligne);
            lignes.add(new LigneFacturePecVue(s.rendezVousId(), ContextePec.jour(s.debut(), fuseau), ligne.valeur()));
        }
        List<SeanceNonFacturableVue> exclues = new ArrayList<>();
        for (NonFacturable n : selection.nonFacturables()) {
            exclues.add(new SeanceNonFacturableVue(n.seance().rendezVousId(), ContextePec.jour(n.seance().debut(), fuseau), n.raison()));
        }
        return new Calcul(selection.facturables(), lignes, exclues, total);
    }
}
