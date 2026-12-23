package tn.kine.facturation.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Sélection PURE des séances facturables d'une PEC (ADR-029 point 3), sans Spring. Entrée : les séances EFFECTUE de la PEC. Règles, dans l'ordre, pour chaque
 * séance en ordre chronologique (début puis identifiant, stable) : (1) hors accord : {@code HORS_ACCORD} ; (2) créance non abandonnée figée sans PEC :
 * {@code ENCAISSEE_HORS_CNAM} ; (3) parmi le reste, les {@code nbAutorisees} premières sont facturables, les suivantes {@code AU_DELA_ACCORD}.
 */
public final class SelectionSeancesFacturables {

    private SelectionSeancesFacturables() {}

    public record Seance(UUID rendezVousId, Instant debut, boolean horsAccord) {
        @Override public String toString() { return "Seance[" + rendezVousId + "]"; }
    }

    public record NonFacturable(Seance seance, RaisonNonFacturable raison) {}

    public record Resultat(List<Seance> facturables, List<NonFacturable> nonFacturables) {}

    public static Resultat selectionner(List<Seance> effectuees, int nbAutorisees, Set<UUID> enregistreesHorsCnam) {
        List<Seance> triees = effectuees.stream().sorted(Comparator.comparing(Seance::debut).thenComparing(Seance::rendezVousId)).toList();
        List<Seance> facturables = new ArrayList<>();
        List<NonFacturable> nonFacturables = new ArrayList<>();
        for (Seance s : triees) {
            if (s.horsAccord()) nonFacturables.add(new NonFacturable(s, RaisonNonFacturable.HORS_ACCORD));
            else if (enregistreesHorsCnam.contains(s.rendezVousId())) nonFacturables.add(new NonFacturable(s, RaisonNonFacturable.ENCAISSEE_HORS_CNAM));
            else if (facturables.size() < nbAutorisees) facturables.add(s);
            else nonFacturables.add(new NonFacturable(s, RaisonNonFacturable.AU_DELA_ACCORD));
        }
        return new Resultat(List.copyOf(facturables), List.copyOf(nonFacturables));
    }
}
