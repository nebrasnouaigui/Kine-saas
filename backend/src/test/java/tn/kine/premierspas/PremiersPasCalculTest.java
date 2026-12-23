package tn.kine.premierspas;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tn.kine.premierspas.PremiersPasCalcul.Avancement;
import tn.kine.premierspas.PremiersPasCalcul.Constats;
import tn.kine.premierspas.PremiersPasCalcul.Etape;

/**
 * S-UI-4a B1 : calcul pur des cinq étapes (plan S-UI section 7). Seulement des booléens en entrée et en sortie : aucune donnée de santé. Les droits sont les
 * noms de permissions du demandeur (ADR-005) : le calcul ne connaît pas les rôles.
 */
class PremiersPasCalculTest {

    private static final Set<String> DROITS_KINE = Set.of("CABINET_PARAMETRER", "PATIENT_ECRIRE", "AGENDA_ECRIRE", "PRISE_EN_CHARGE_ECRIRE", "ENCAISSER");
    private static final Set<String> DROITS_SECRETAIRE = Set.of("PATIENT_ECRIRE", "AGENDA_ECRIRE", "ENCAISSER");

    private static final Constats RIEN = new Constats(false, false, false, false, false);

    private static List<String> codes(Avancement a) {
        return a.etapes().stream().map(Etape::code).toList();
    }

    private static Etape etape(Avancement a, String code) {
        return a.etapes().stream().filter(e -> e.code().equals(code)).findFirst().orElseThrow();
    }

    @Test
    void sans_aucune_donnee_le_kine_est_a_0_sur_5_dans_l_ordre_du_parcours() {
        Avancement a = PremiersPasCalcul.calculer(DROITS_KINE, RIEN);
        assertThat(a.faites()).isZero();
        assertThat(a.total()).isEqualTo(5);
        assertThat(codes(a)).containsExactly("TARIF_DUREE", "PREMIER_PATIENT", "PREMIERE_PLANIFICATION", "PREMIERE_PEC", "PREMIER_ENCAISSEMENT");
        assertThat(a.etapes()).noneMatch(Etape::fait);
    }

    @Test
    void chaque_etape_porte_son_droit_et_son_lien_pour_le_kine() {
        Avancement a = PremiersPasCalcul.calculer(DROITS_KINE, RIEN);
        assertThat(etape(a, "TARIF_DUREE")).isEqualTo(new Etape("TARIF_DUREE", false, "CABINET_PARAMETRER", "/parametres"));
        assertThat(etape(a, "PREMIER_PATIENT")).isEqualTo(new Etape("PREMIER_PATIENT", false, "PATIENT_ECRIRE", "/patients/nouveau"));
        assertThat(etape(a, "PREMIERE_PLANIFICATION")).isEqualTo(new Etape("PREMIERE_PLANIFICATION", false, "AGENDA_ECRIRE", "/agenda"));
        assertThat(etape(a, "PREMIERE_PEC")).isEqualTo(new Etape("PREMIERE_PEC", false, "PRISE_EN_CHARGE_ECRIRE", "/patients"));
        assertThat(etape(a, "PREMIER_ENCAISSEMENT")).isEqualTo(new Etape("PREMIER_ENCAISSEMENT", false, "ENCAISSER", "/agenda"));
    }

    @Test
    void un_patient_fait_passer_a_1_sur_5_et_seule_l_etape_patient_est_faite() {
        Avancement a = PremiersPasCalcul.calculer(DROITS_KINE, new Constats(false, true, false, false, false));
        assertThat(a.faites()).isEqualTo(1);
        assertThat(a.total()).isEqualTo(5);
        assertThat(a.etapes().stream().filter(Etape::fait).map(Etape::code)).containsExactly("PREMIER_PATIENT");
    }

    @Test
    void les_cinq_constats_donnent_5_sur_5() {
        Avancement a = PremiersPasCalcul.calculer(DROITS_KINE, new Constats(true, true, true, true, true));
        assertThat(a.faites()).isEqualTo(5);
        assertThat(a.total()).isEqualTo(5);
    }

    @Test
    void la_secretaire_n_a_pas_l_etape_pec() {
        Avancement a = PremiersPasCalcul.calculer(DROITS_SECRETAIRE, new Constats(true, false, false, true, false));
        assertThat(codes(a)).doesNotContain("PREMIERE_PEC");
        assertThat(a.total()).isEqualTo(4);
        assertThat(a.faites()).as("une PEC existante ne compte pas pour la secrétaire : l'étape n'existe pas pour elle").isEqualTo(1);
    }

    @Test
    void tarif_manquant_la_secretaire_a_une_etape_bloquee_sans_lien() {
        Avancement a = PremiersPasCalcul.calculer(DROITS_SECRETAIRE, RIEN);
        Etape tarif = etape(a, "TARIF_DUREE");
        assertThat(tarif.fait()).isFalse();
        assertThat(tarif.droitRequis()).isEqualTo("CABINET_PARAMETRER");
        assertThat(tarif.lienFront()).as("aucun lien : elle ne peut pas faire cette étape").isNull();
        assertThat(etape(a, "PREMIER_PATIENT").lienFront()).isEqualTo("/patients/nouveau");
        assertThat(a.total()).isEqualTo(4);
    }

    @Test
    void tarif_renseigne_l_etape_est_faite_sans_lien_pour_la_secretaire() {
        Avancement a = PremiersPasCalcul.calculer(DROITS_SECRETAIRE, new Constats(true, false, false, false, false));
        Etape tarif = etape(a, "TARIF_DUREE");
        assertThat(tarif.fait()).isTrue();
        assertThat(tarif.lienFront()).isNull();
        assertThat(a.faites()).isEqualTo(1);
    }

    @Test
    void tarif_manquant_le_kine_garde_le_lien_vers_les_parametres() {
        Avancement a = PremiersPasCalcul.calculer(DROITS_KINE, new Constats(false, true, true, true, true));
        assertThat(etape(a, "TARIF_DUREE").fait()).isFalse();
        assertThat(etape(a, "TARIF_DUREE").lienFront()).isEqualTo("/parametres");
        assertThat(a.faites()).isEqualTo(4);
    }

    @Test
    void sans_aucun_droit_les_etapes_restent_listees_mais_sans_lien_sauf_pec_absente() {
        Avancement a = PremiersPasCalcul.calculer(Set.of(), RIEN);
        assertThat(codes(a)).doesNotContain("PREMIERE_PEC");
        assertThat(a.etapes()).allMatch(e -> e.lienFront() == null);
    }
}
