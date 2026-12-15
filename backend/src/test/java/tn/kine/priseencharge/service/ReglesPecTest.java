package tn.kine.priseencharge.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tn.kine.priseencharge.domain.DecisionAccord;
import tn.kine.priseencharge.domain.StatutAccord;
import tn.kine.priseencharge.domain.StatutCycle;

/** Plan S4, test 1 : règles pures de la PEC (sans Spring). Données fictives. */
class ReglesPecTest {

    // ---- transitions du cycle : table COMPLÈTE (16 paires) ----

    @Test
    void table_complete_des_transitions_du_cycle() {
        Set<String> autorisees = Set.of("BROUILLON>CONFIRMEE", "CONFIRMEE>BROUILLON", "CONFIRMEE>DEPOSEE", "DEPOSEE>REMBOURSEE");
        int n = 0;
        for (StatutCycle de : StatutCycle.values()) {
            for (StatutCycle vers : StatutCycle.values()) {
                n++;
                assertThat(ReglesPec.transitionAutorisee(de, vers)).as(de + " -> " + vers).isEqualTo(autorisees.contains(de + ">" + vers));
            }
        }
        assertThat(n).isEqualTo(16);
    }

    @Test
    void seuls_les_cycles_deposee_et_remboursee_verrouillent() {
        assertThat(StatutCycle.values()).extracting(StatutCycle::verrouille).containsExactly(false, false, true, true);
    }

    // ---- confirmation (décision du CEO) ----

    @Test
    void confirmation_possible_depuis_brouillon_sans_accord_recu_et_avec_accord_en_attente() {
        assertThat(ReglesPec.refusConfirmation(StatutCycle.BROUILLON, StatutAccord.EN_ATTENTE)).isEmpty();
        assertThat(ReglesPec.refusConfirmation(StatutCycle.BROUILLON, StatutAccord.ACCORDEE)).isEmpty();
        assertThat(ReglesPec.refusConfirmation(StatutCycle.BROUILLON, StatutAccord.REDUITE)).isEmpty();
    }

    @Test
    void confirmation_refusee_si_accord_refuse() {
        assertThat(ReglesPec.refusConfirmation(StatutCycle.BROUILLON, StatutAccord.REFUSEE)).contains("PEC_REFUSEE");
    }

    @Test
    void confirmation_refusee_hors_brouillon() {
        for (StatutCycle c : List.of(StatutCycle.CONFIRMEE, StatutCycle.DEPOSEE, StatutCycle.REMBOURSEE)) {
            assertThat(ReglesPec.refusConfirmation(c, StatutAccord.ACCORDEE)).as(c.name()).contains("TRANSITION_INTERDITE");
        }
    }

    @Test
    void champs_manquants_pour_confirmer() {
        assertThat(ReglesPec.champsManquantsPourConfirmer("99000001", "12", 10, 11_500L)).isEmpty();
        assertThat(ReglesPec.champsManquantsPourConfirmer("99000001", null, 10, 11_500L)).containsExactly("affiliationCle");
        assertThat(ReglesPec.champsManquantsPourConfirmer(null, "12", 10, 11_500L)).containsExactly("affiliationRacine");
        assertThat(ReglesPec.champsManquantsPourConfirmer("  ", "", 10, 11_500L)).containsExactly("affiliationRacine", "affiliationCle");
        assertThat(ReglesPec.champsManquantsPourConfirmer("99000001", "12", 0, 11_500L)).containsExactly("nbPrescrites");
        assertThat(ReglesPec.champsManquantsPourConfirmer("99000001", "12", 10, null)).containsExactly("tarifCnamMillimes");
        assertThat(ReglesPec.champsManquantsPourConfirmer("99000001", "12", 10, 0L)).containsExactly("tarifCnamMillimes");
        assertThat(ReglesPec.champsManquantsPourConfirmer(null, null, 0, null))
                .containsExactly("affiliationRacine", "affiliationCle", "nbPrescrites", "tarifCnamMillimes");
    }

    @Test
    void ni_le_bureau_inconnu_ni_la_qualite_absente_ne_figurent_parmi_les_champs_manquants() {
        // la signature ne reçoit ni le bureau ni la qualité : ils ne peuvent pas être exigés
        assertThat(ReglesPec.champsManquantsPourConfirmer("99000001", "12", 10, 11_500L)).doesNotContain("bureauCnam", "qualite");
    }

    // ---- accord ----

    @Test
    void accord_enregistrable_en_brouillon_et_confirmee_pas_en_deposee_ni_remboursee() {
        assertThat(ReglesPec.accordEnregistrable(StatutCycle.BROUILLON)).isTrue();
        assertThat(ReglesPec.accordEnregistrable(StatutCycle.CONFIRMEE)).isTrue();
        assertThat(ReglesPec.accordEnregistrable(StatutCycle.DEPOSEE)).isFalse();
        assertThat(ReglesPec.accordEnregistrable(StatutCycle.REMBOURSEE)).isFalse();
    }

    @Test
    void reouverture_seulement_depuis_confirmee() {
        assertThat(ReglesPec.reouverturePossible(StatutCycle.CONFIRMEE)).isTrue();
        assertThat(ReglesPec.reouverturePossible(StatutCycle.BROUILLON)).isFalse();
        assertThat(ReglesPec.reouverturePossible(StatutCycle.DEPOSEE)).isFalse();
        assertThat(ReglesPec.reouverturePossible(StatutCycle.REMBOURSEE)).isFalse();
    }

    @Test
    void accord_reduit_deduit_quand_les_autorisees_sont_inferieures_aux_prescrites() {
        ReglesPec.AccordCalcule a = ReglesPec.calculerAccord(DecisionAccord.ACCORDEE, 8, 10);
        assertThat(a.statut()).isEqualTo(StatutAccord.REDUITE);
        assertThat(a.nbAutorisees()).isEqualTo(8);
    }

    @Test
    void accord_complet_quand_les_autorisees_atteignent_ou_depassent_les_prescrites() {
        assertThat(ReglesPec.calculerAccord(DecisionAccord.ACCORDEE, 10, 10).statut()).isEqualTo(StatutAccord.ACCORDEE);
        assertThat(ReglesPec.calculerAccord(DecisionAccord.ACCORDEE, 12, 10).statut()).isEqualTo(StatutAccord.ACCORDEE);
    }

    @Test
    void refus_et_attente_mettent_les_autorisees_a_zero_meme_si_un_nombre_est_fourni() {
        ReglesPec.AccordCalcule refus = ReglesPec.calculerAccord(DecisionAccord.REFUSEE, 5, 10);
        assertThat(refus.statut()).isEqualTo(StatutAccord.REFUSEE);
        assertThat(refus.nbAutorisees()).isZero();
        ReglesPec.AccordCalcule attente = ReglesPec.calculerAccord(DecisionAccord.EN_ATTENTE, null, 10);
        assertThat(attente.statut()).isEqualTo(StatutAccord.EN_ATTENTE);
        assertThat(attente.nbAutorisees()).isZero();
    }

    @Test
    void accordee_sans_nombre_valide_est_refusee_par_la_fonction() {
        assertThatThrownBy(() -> ReglesPec.calculerAccord(DecisionAccord.ACCORDEE, null, 10)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ReglesPec.calculerAccord(DecisionAccord.ACCORDEE, 0, 10)).isInstanceOf(IllegalArgumentException.class);
    }

    // ---- champs figés ----

    @Test
    void en_brouillon_aucun_champ_n_est_fige() {
        for (String champ : ReglesPec.CHAMPS_FIGES_APRES_CONFIRMATION) {
            assertThat(ReglesPec.modifiable(champ, StatutCycle.BROUILLON)).as(champ).isTrue();
        }
    }

    @Test
    void apres_confirmation_les_champs_du_code_de_l_assure_du_tarif_et_des_prescrites_sont_figes() {
        assertThat(ReglesPec.CHAMPS_FIGES_APRES_CONFIRMATION).containsExactlyInAnyOrder("responsableId", "bureauCnam", "annee", "numeroOrdre",
                "qualite", "affiliationRacine", "affiliationCle", "nomAssure", "nbPrescrites", "tarifCnamMillimes");
        for (String champ : ReglesPec.CHAMPS_FIGES_APRES_CONFIRMATION) {
            assertThat(ReglesPec.modifiable(champ, StatutCycle.CONFIRMEE)).as(champ).isFalse();
        }
    }

    @Test
    void frequence_et_reference_d_ordonnance_restent_libres_apres_confirmation() {
        assertThat(ReglesPec.modifiable("frequenceParSemaine", StatutCycle.CONFIRMEE)).isTrue();
        assertThat(ReglesPec.modifiable("referenceOrdonnance", StatutCycle.CONFIRMEE)).isTrue();
    }

    @Test
    void en_deposee_et_remboursee_rien_n_est_modifiable() {
        for (StatutCycle c : List.of(StatutCycle.DEPOSEE, StatutCycle.REMBOURSEE)) {
            assertThat(ReglesPec.modifiable("referenceOrdonnance", c)).as(c.name()).isFalse();
        }
    }

    @Test
    void champs_refuses_liste_ceux_qui_changent_et_sont_figes() {
        assertThat(ReglesPec.champsRefuses(StatutCycle.CONFIRMEE, List.of("tarifCnamMillimes", "referenceOrdonnance", "nbPrescrites")))
                .containsExactly("tarifCnamMillimes", "nbPrescrites");
        assertThat(ReglesPec.champsRefuses(StatutCycle.BROUILLON, List.of("tarifCnamMillimes"))).isEmpty();
    }

    // ---- places normales (utilisées par le port ControleAccord) ----

    @Test
    void places_normales_accord_en_attente_et_refuse_donnent_zero() {
        assertThat(ReglesPec.placesNormales(StatutAccord.EN_ATTENTE, 0, 3)).isZero();
        assertThat(ReglesPec.placesNormales(StatutAccord.REFUSEE, 0, 0)).isZero();
        assertThat(ReglesPec.placesNormales(StatutAccord.REFUSEE, 8, 0)).isZero(); // défensif : REFUSEE n'a jamais de place
    }

    @Test
    void places_normales_accordee_ou_reduite_et_depassement() {
        assertThat(ReglesPec.placesNormales(StatutAccord.ACCORDEE, 8, 3)).isEqualTo(5);
        assertThat(ReglesPec.placesNormales(StatutAccord.REDUITE, 8, 8)).isZero();
        assertThat(ReglesPec.placesNormales(StatutAccord.REDUITE, 6, 8)).isZero(); // dépassement : jamais négatif
    }

    @Test
    void le_seuil_d_alerte_est_deux() {
        assertThat(ReglesPec.SEUIL_ALERTE_RESTANTES).isEqualTo(2);
    }
}
