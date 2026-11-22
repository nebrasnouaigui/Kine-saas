package tn.kine.facturation.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import tn.kine.commun.montant.Millimes;

/** S6a T2 : calculs PURS (sans Spring) de l'encaissement : reste à charge, document remis, signal de régularisation. Montants fictifs. */
class CalculsEncaissementTest {

    private static final UUID PEC_P = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private static final UUID PEC_Q = UUID.fromString("00000000-0000-0000-0000-0000000000a2");

    // ResteAChargeCalcul

    @Test
    void reste_a_charge_est_le_total_moins_la_part_cnam() {
        assertThat(ResteAChargeCalcul.reste(Millimes.de(26_500), Millimes.de(11_500))).isEqualTo(Millimes.de(15_000));
        assertThat(ResteAChargeCalcul.reste(Millimes.de(26_500), Millimes.ZERO)).isEqualTo(Millimes.de(26_500));
    }

    @Test
    void un_total_inferieur_ou_egal_a_la_part_donne_un_reste_nul_jamais_negatif() {
        assertThat(ResteAChargeCalcul.reste(Millimes.de(8_000), Millimes.de(11_500))).isEqualTo(Millimes.ZERO);
        assertThat(ResteAChargeCalcul.reste(Millimes.de(11_500), Millimes.de(11_500))).isEqualTo(Millimes.ZERO);
    }

    // PolitiqueDocumentPatient

    @Test
    void sans_pec_le_patient_paie_tout_donc_une_facture() {
        assertThat(PolitiqueDocumentPatient.typeDocument(null, false)).isEqualTo(TypeDocument.FACTURE);
    }

    @Test
    void une_seance_hors_accord_est_vendue_hors_cnam_donc_une_facture() {
        assertThat(PolitiqueDocumentPatient.typeDocument(PEC_P, true)).isEqualTo(TypeDocument.FACTURE);
    }

    @Test
    void avec_une_pec_et_dans_l_accord_le_patient_recoit_un_recu_pour_sa_part() {
        assertThat(PolitiqueDocumentPatient.typeDocument(PEC_P, false)).isEqualTo(TypeDocument.RECU);
    }

    // RegularisationCalcul : on compare l'INSTANTANÉ (pec, hors accord) à l'état COURANT de la séance

    @Test
    void aucune_difference_aucune_regularisation() {
        assertThat(RegularisationCalcul.evaluer(null, false, null, false).requise()).isFalse();
        assertThat(RegularisationCalcul.evaluer(PEC_P, false, PEC_P, false).requise()).isFalse();
        assertThat(RegularisationCalcul.evaluer(PEC_P, true, PEC_P, true).requise()).isFalse();
        assertThat(RegularisationCalcul.evaluer(null, false, null, false).motif()).isNull();
    }

    @Test
    void une_seance_encaissee_hors_cnam_puis_rattachee_a_une_pec_dans_l_accord_est_a_regulariser() {
        Regularisation r = RegularisationCalcul.evaluer(null, false, PEC_P, false);
        assertThat(r.requise()).isTrue();
        assertThat(r.motif()).isEqualTo(MotifRegularisation.PEC_AJOUTEE);
    }

    @Test
    void une_pec_retiree_ou_changee_est_a_regulariser() {
        assertThat(RegularisationCalcul.evaluer(PEC_P, false, null, false).motif()).isEqualTo(MotifRegularisation.PEC_RETIREE);
        assertThat(RegularisationCalcul.evaluer(PEC_P, false, PEC_Q, false).motif()).isEqualTo(MotifRegularisation.PEC_CHANGEE);
    }

    @Test
    void le_passage_hors_accord_ou_le_retour_dans_l_accord_change_la_part_cnam_donc_a_regulariser() {
        assertThat(RegularisationCalcul.evaluer(PEC_P, false, PEC_P, true).motif()).isEqualTo(MotifRegularisation.HORS_ACCORD_MODIFIE);
        assertThat(RegularisationCalcul.evaluer(PEC_P, true, PEC_P, false).motif()).isEqualTo(MotifRegularisation.HORS_ACCORD_MODIFIE);
    }

    @Test
    void une_seance_hors_accord_ne_change_rien_pour_le_patient_qu_elle_soit_rattachee_ou_non() {
        // part CNAM 0 des deux côtés : le patient paie le tarif complet dans les deux cas
        assertThat(RegularisationCalcul.evaluer(null, false, PEC_P, true).requise()).isFalse();
        assertThat(RegularisationCalcul.evaluer(PEC_P, true, null, false).requise()).isFalse();
        assertThat(RegularisationCalcul.evaluer(PEC_P, true, PEC_Q, true).requise()).isFalse();
    }
}
