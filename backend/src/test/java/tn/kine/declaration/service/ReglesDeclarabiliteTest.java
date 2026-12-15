package tn.kine.declaration.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tn.kine.declaration.service.ReglesDeclarabilite.RaisonRefus;
import tn.kine.facturation.service.FacturesPourDeclaration.FactureDeclarable;

/**
 * S7a T2 (ADR-031 point 3, plan 5.1) : UNE seule définition de « déclarable », fonction pure. Ordre des raisons fixé : HORS_CNAM, AVOIR, ANNULEE, ESSAI. La matrice
 * complète (pec ou non, avoir ou non, annulée ou non, essai ou non) est parcourue. Données fictives.
 */
class ReglesDeclarabiliteTest {

    private static FactureDeclarable facture(boolean cnam, boolean avoir, boolean annulee, boolean essai) {
        return new FactureDeclarable(UUID.randomUUID(), cnam ? UUID.randomUUID() : null, avoir, annulee, essai, "0001/2026", 2026, 1, LocalDate.parse("2026-12-07"),
                "Fictif Amel", cnam ? "13/2026/0001" : null, cnam ? 10 : 0, cnam ? LocalDate.parse("2026-11-20") : null, cnam ? LocalDate.parse("2026-12-11") : null,
                115_000, 107_477, 7_523);
    }

    @Test
    void une_facture_cnam_emise_et_reelle_est_declarable() {
        assertThat(ReglesDeclarabilite.raisonRefus(facture(true, false, false, false))).isEmpty();
    }

    @ParameterizedTest(name = "cnam={0} avoir={1} annulee={2} essai={3} -> {4}")
    @CsvSource({
            "false, false, false, false, HORS_CNAM",
            "false, false, false, true,  HORS_CNAM",
            "false, false, true,  false, HORS_CNAM",
            "false, false, true,  true,  HORS_CNAM",
            "false, true,  false, false, HORS_CNAM",
            "false, true,  false, true,  HORS_CNAM",
            "false, true,  true,  false, HORS_CNAM",
            "false, true,  true,  true,  HORS_CNAM",
            "true,  true,  false, false, AVOIR",
            "true,  true,  false, true,  AVOIR",
            "true,  true,  true,  false, AVOIR",
            "true,  true,  true,  true,  AVOIR",
            "true,  false, true,  false, ANNULEE",
            "true,  false, true,  true,  ANNULEE",
            "true,  false, false, true,  ESSAI"})
    void la_matrice_complete_donne_la_premiere_raison_dans_l_ordre_fixe(boolean cnam, boolean avoir, boolean annulee, boolean essai, RaisonRefus attendue) {
        assertThat(ReglesDeclarabilite.raisonRefus(facture(cnam, avoir, annulee, essai))).contains(attendue);
    }

    @Test
    void l_ordre_des_raisons_est_hors_cnam_avoir_annulee_essai() {
        assertThat(RaisonRefus.values()).containsExactly(RaisonRefus.HORS_CNAM, RaisonRefus.AVOIR, RaisonRefus.ANNULEE, RaisonRefus.ESSAI);
    }

    @Test
    void le_caractere_d_essai_est_celui_de_la_facture_jamais_l_etat_du_cabinet() {
        // une facture « E- » le reste après la levée du mode essai : la règle ne reçoit QUE les faits de la facture
        Optional<RaisonRefus> raison = ReglesDeclarabilite.raisonRefus(facture(true, false, false, true));
        assertThat(raison).contains(RaisonRefus.ESSAI);
    }

    @Test
    void le_bureau_compatible_compare_les_codes_sans_les_espaces() {
        assertThat(ReglesDeclarabilite.bureauCompatible("13", "13")).isTrue();
        assertThat(ReglesDeclarabilite.bureauCompatible(" 13", "13 ")).isTrue();
        assertThat(ReglesDeclarabilite.bureauCompatible("13", "99")).isFalse();
        assertThat(ReglesDeclarabilite.bureauCompatible("13", "130")).isFalse();
    }
}
