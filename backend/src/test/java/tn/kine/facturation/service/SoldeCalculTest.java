package tn.kine.facturation.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tn.kine.commun.montant.Millimes;

/** S6a T4 : solde d'une créance, calcul PUR (sans Spring) : reste à charge moins les paiements plus les annulations. Montants fictifs. */
class SoldeCalculTest {

    @Test
    void sans_paiement_le_solde_est_le_reste_a_charge() {
        assertThat(SoldeCalcul.solde(Millimes.de(15_000), Millimes.ZERO, Millimes.ZERO)).isEqualTo(Millimes.de(15_000));
    }

    @Test
    void un_paiement_partiel_diminue_le_solde() {
        assertThat(SoldeCalcul.solde(Millimes.de(15_000), Millimes.de(10_000), Millimes.ZERO)).isEqualTo(Millimes.de(5_000));
    }

    @Test
    void une_annulation_remonte_le_solde() {
        assertThat(SoldeCalcul.solde(Millimes.de(15_000), Millimes.de(15_000), Millimes.de(15_000))).isEqualTo(Millimes.de(15_000));
        assertThat(SoldeCalcul.solde(Millimes.de(15_000), Millimes.de(15_000), Millimes.de(5_000))).isEqualTo(Millimes.de(5_000));
    }

    @Test
    void le_total_paye_est_les_paiements_moins_les_annulations() {
        assertThat(SoldeCalcul.totalPaye(Millimes.de(15_000), Millimes.de(5_000))).isEqualTo(Millimes.de(10_000));
    }

    @Test
    void le_solde_atteint_zero_exactement_au_paiement_complet() {
        assertThat(SoldeCalcul.solde(Millimes.de(11_500), Millimes.de(11_500), Millimes.ZERO)).isEqualTo(Millimes.ZERO);
    }

    @Test
    void un_reste_nul_ne_laisse_aucun_solde() {
        assertThat(SoldeCalcul.solde(Millimes.ZERO, Millimes.ZERO, Millimes.ZERO)).isEqualTo(Millimes.ZERO);
    }
}
