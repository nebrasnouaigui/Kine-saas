package tn.kine.declaration.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import tn.kine.commun.montant.Millimes;
import tn.kine.declaration.service.TotauxDeclaration.Montants;
import tn.kine.declaration.service.VuesDeclaration.ResumeVue;
import tn.kine.facturation.service.CalculFacture;

/**
 * S7a T3 (ADR-031 point 5, plan 5.3, QO-66, hypothèse H7a-5) : les totaux d'une déclaration sont la SOMME des TTC, des HT et des TVA des factures liées (jamais un
 * recalcul global). Millimes entiers. Les tests marqués {@code a_confirmer} figent le CHOIX « somme » en attendant la confirmation du comptable : s'il répond
 * « recalcul », seule {@link TotauxDeclaration} change, et ces tests sont à réécrire avec lui. Montants fictifs.
 */
class TotauxDeclarationTest {

    private static final Montants FACTURE_115 = new Montants(115_000, 107_477, 7_523);

    @Test
    void trois_factures_de_115_000_donnent_345_000_322_431_et_22_569_hypothese_somme_a_confirmer() {
        ResumeVue r = TotauxDeclaration.somme(List.of(FACTURE_115, FACTURE_115, FACTURE_115));
        assertThat(r.nbFactures()).isEqualTo(3);
        assertThat(r.totalTtcMillimes()).isEqualTo(345_000);
        assertThat(r.totalHtMillimes()).isEqualTo(322_431);
        assertThat(r.totalTvaMillimes()).isEqualTo(22_569);
    }

    @Test
    void le_recalcul_global_donnerait_322_430_et_22_570_et_n_est_pas_retenu_a_confirmer() {
        // contre-exemple documenté : un recalcul de la TVA sur le TOTAL 345 000 diffère d'un millime de la somme des factures
        CalculFacture.Ventilation global = CalculFacture.depuisTtc(Millimes.de(345_000), 700);
        assertThat(global.ht().valeur()).isEqualTo(322_430);
        assertThat(global.tva().valeur()).isEqualTo(22_570);
        ResumeVue somme = TotauxDeclaration.somme(List.of(FACTURE_115, FACTURE_115, FACTURE_115));
        assertThat(somme.totalHtMillimes()).isNotEqualTo(global.ht().valeur());
        assertThat(somme.totalTvaMillimes()).isNotEqualTo(global.tva().valeur());
    }

    @Test
    void deux_factures_de_115_000_donnent_230_000_214_954_et_15_046() {
        ResumeVue r = TotauxDeclaration.somme(List.of(FACTURE_115, FACTURE_115));
        assertThat(r.totalTtcMillimes()).isEqualTo(230_000);
        assertThat(r.totalHtMillimes()).isEqualTo(214_954);
        assertThat(r.totalTvaMillimes()).isEqualTo(15_046);
    }

    @Test
    void des_taux_meles_7_pour_cent_et_0_pour_cent_se_somment_ligne_par_ligne() {
        ResumeVue r = TotauxDeclaration.somme(List.of(new Montants(107_000, 100_000, 7_000), new Montants(50_000, 50_000, 0)));
        assertThat(r.totalTtcMillimes()).isEqualTo(157_000);
        assertThat(r.totalHtMillimes()).isEqualTo(150_000);
        assertThat(r.totalTvaMillimes()).isEqualTo(7_000);
    }

    @Test
    void une_declaration_vide_a_des_totaux_nuls() {
        ResumeVue r = TotauxDeclaration.somme(List.of());
        assertThat(r).isEqualTo(new ResumeVue(0, 0, 0, 0));
    }

    @Test
    void le_ttc_est_toujours_la_somme_du_ht_et_de_la_tva() {
        ResumeVue r = TotauxDeclaration.somme(List.of(FACTURE_115, new Montants(34_500, 32_243, 2_257), new Montants(11_500, 10_748, 752)));
        assertThat(r.totalHtMillimes() + r.totalTvaMillimes()).isEqualTo(r.totalTtcMillimes());
    }
}
