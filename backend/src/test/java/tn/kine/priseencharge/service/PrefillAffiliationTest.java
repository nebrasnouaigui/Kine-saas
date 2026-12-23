package tn.kine.priseencharge.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Plan S4, test 3 : découpage heuristique du n° d'affiliation par défaut (QO-32). Valeurs fictives. */
class PrefillAffiliationTest {

    @Test
    void sans_separateur_tout_va_dans_la_racine() {
        assertThat(PrefillAffiliation.decouper("99000001")).isEqualTo(new PrefillAffiliation.Affiliation("99000001", null));
    }

    @Test
    void coupe_au_dernier_separateur_barre_tiret_ou_espace() {
        assertThat(PrefillAffiliation.decouper("99000001/12")).isEqualTo(new PrefillAffiliation.Affiliation("99000001", "12"));
        assertThat(PrefillAffiliation.decouper("99000001-12")).isEqualTo(new PrefillAffiliation.Affiliation("99000001", "12"));
        assertThat(PrefillAffiliation.decouper("99000001 12")).isEqualTo(new PrefillAffiliation.Affiliation("99000001", "12"));
        assertThat(PrefillAffiliation.decouper("99/000001/12")).isEqualTo(new PrefillAffiliation.Affiliation("99/000001", "12"));
    }

    @Test
    void les_espaces_autour_sont_ignores() {
        assertThat(PrefillAffiliation.decouper("  99000001 / 12 ")).isEqualTo(new PrefillAffiliation.Affiliation("99000001", "12"));
    }

    @Test
    void separateur_final_ou_initial_ne_cree_pas_de_partie_vide() {
        assertThat(PrefillAffiliation.decouper("99000001/")).isEqualTo(new PrefillAffiliation.Affiliation("99000001", null));
        assertThat(PrefillAffiliation.decouper("/12")).isEqualTo(new PrefillAffiliation.Affiliation(null, "12"));
    }

    @Test
    void vide_ou_nul_donne_deux_champs_vides() {
        assertThat(PrefillAffiliation.decouper("")).isEqualTo(new PrefillAffiliation.Affiliation(null, null));
        assertThat(PrefillAffiliation.decouper("   ")).isEqualTo(new PrefillAffiliation.Affiliation(null, null));
        assertThat(PrefillAffiliation.decouper(null)).isEqualTo(new PrefillAffiliation.Affiliation(null, null));
    }

    @Test
    void toString_ne_revele_pas_le_numero() {
        assertThat(new PrefillAffiliation.Affiliation("99000001", "12").toString()).doesNotContain("99000001").doesNotContain("12");
    }
}
