package tn.kine.facturation.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tn.kine.facturation.service.SelectionSeancesFacturables.NonFacturable;
import tn.kine.facturation.service.SelectionSeancesFacturables.Resultat;
import tn.kine.facturation.service.SelectionSeancesFacturables.Seance;

/** S6b-5 (ADR-029 point 3) : sélection pure des séances facturables d'une PEC. Identifiants et dates fictifs. */
class SelectionSeancesFacturablesTest {

    private static final Instant J0 = Instant.parse("2026-12-07T08:00:00Z");

    private static Seance seance(int jour, boolean horsAccord) {
        return new Seance(new UUID(0, jour), J0.plusSeconds(86_400L * jour), horsAccord);
    }

    private static List<Seance> normales(int n) {
        List<Seance> l = new ArrayList<>();
        for (int i = 0; i < n; i++) l.add(seance(i, false));
        return l;
    }

    private static List<UUID> ids(List<Seance> s) {
        return s.stream().map(Seance::rendezVousId).toList();
    }

    @Test
    void dix_seances_normales_avec_un_accord_de_dix_sont_toutes_facturables() {
        Resultat r = SelectionSeancesFacturables.selectionner(normales(10), 10, Set.of());
        assertThat(r.facturables()).hasSize(10);
        assertThat(r.nonFacturables()).isEmpty();
    }

    @Test
    void deux_hors_accord_sont_exclues_avec_la_raison_hors_accord() {
        List<Seance> s = new ArrayList<>(normales(8));
        s.add(seance(8, true));
        s.add(seance(9, true));
        Resultat r = SelectionSeancesFacturables.selectionner(s, 8, Set.of());
        assertThat(r.facturables()).hasSize(8);
        assertThat(r.nonFacturables()).extracting(NonFacturable::raison).containsExactly(RaisonNonFacturable.HORS_ACCORD, RaisonNonFacturable.HORS_ACCORD);
        assertThat(r.nonFacturables()).extracting(n -> n.seance().rendezVousId()).containsExactly(new UUID(0, 8), new UUID(0, 9));
    }

    @Test
    void accord_de_huit_et_dix_faites_les_deux_dernieres_sont_au_dela_de_l_accord() {
        List<Seance> s = normales(10);
        Resultat r = SelectionSeancesFacturables.selectionner(s, 8, Set.of());
        assertThat(ids(r.facturables())).isEqualTo(ids(s.subList(0, 8)));
        assertThat(r.nonFacturables()).extracting(NonFacturable::raison).containsOnly(RaisonNonFacturable.AU_DELA_ACCORD);
        assertThat(r.nonFacturables()).extracting(n -> n.seance().rendezVousId()).containsExactly(new UUID(0, 8), new UUID(0, 9));
    }

    @Test
    void une_seance_encaissee_hors_cnam_est_exclue_et_ne_prend_pas_de_place_dans_l_accord() {
        List<Seance> s = normales(4);
        Resultat r = SelectionSeancesFacturables.selectionner(s, 3, Set.of(new UUID(0, 0)));
        assertThat(ids(r.facturables())).containsExactly(new UUID(0, 1), new UUID(0, 2), new UUID(0, 3));
        assertThat(r.nonFacturables()).singleElement().satisfies(n -> {
            assertThat(n.seance().rendezVousId()).isEqualTo(new UUID(0, 0));
            assertThat(n.raison()).isEqualTo(RaisonNonFacturable.ENCAISSEE_HORS_CNAM);
        });
    }

    @Test
    void hors_accord_et_encaissee_donne_une_seule_raison_hors_accord_d_abord() {
        List<Seance> s = List.of(seance(0, false), seance(1, true));
        Resultat r = SelectionSeancesFacturables.selectionner(s, 5, Set.of(new UUID(0, 1)));
        assertThat(r.nonFacturables()).singleElement().extracting(NonFacturable::raison).isEqualTo(RaisonNonFacturable.HORS_ACCORD);
        assertThat(r.facturables()).hasSize(1);
    }

    @Test
    void l_ordre_est_chronologique_et_stable_a_date_egale_par_identifiant() {
        Instant meme = J0;
        Seance c = new Seance(new UUID(0, 3), meme, false);
        Seance a = new Seance(new UUID(0, 1), meme, false);
        Seance tot = new Seance(new UUID(0, 9), meme.minusSeconds(3_600), false);
        Resultat r = SelectionSeancesFacturables.selectionner(List.of(c, a, tot), 2, Set.of());
        assertThat(ids(r.facturables())).containsExactly(new UUID(0, 9), new UUID(0, 1));
        assertThat(r.nonFacturables()).singleElement().extracting(n -> n.seance().rendezVousId()).isEqualTo(new UUID(0, 3));
    }

    @Test
    void aucune_seance_donne_deux_listes_vides() {
        Resultat r = SelectionSeancesFacturables.selectionner(List.of(), 10, Set.of());
        assertThat(r.facturables()).isEmpty();
        assertThat(r.nonFacturables()).isEmpty();
    }

    @Test
    void un_accord_de_zero_rend_toute_seance_normale_au_dela_de_l_accord() {
        Resultat r = SelectionSeancesFacturables.selectionner(normales(2), 0, Set.of());
        assertThat(r.facturables()).isEmpty();
        assertThat(r.nonFacturables()).extracting(NonFacturable::raison).containsOnly(RaisonNonFacturable.AU_DELA_ACCORD);
    }
}
