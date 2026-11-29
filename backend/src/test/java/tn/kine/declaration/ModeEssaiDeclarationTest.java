package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/**
 * S7a T2 (L1.9, ADR-028, plan 5.1) : garde du MODE ESSAI. Tant que le cabinet n'a pas de ligne {@code validation_facturation} (cas réel de la pile de démonstration aujourd'hui),
 * toutes ses factures sont d'essai : « À déclarer » est vide et le dit. Une facture {@code E-} le RESTE après la levée du mode essai (le caractère d'essai est celui de la
 * facture, jamais l'état courant du cabinet) ; les factures réelles émises ensuite sont proposées. Les factures sont celles de l'API réelle de facturation. Données fictives.
 */
class ModeEssaiDeclarationTest extends DeclarationTestBase {

    private ClientHttp kine;

    @BeforeEach
    void connecterKine() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kine = connecte(KINE_A);
    }

    @Test
    void sans_ligne_de_validation_la_facture_de_l_api_est_d_essai_et_n_est_jamais_proposee() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 10, 10);
        UUID facture = facturePecGeneree(kine, d.pec());
        assertThat(sql("select essai::text from facture where id = ?", facture)).isEqualTo("true");
        aDeclarer(kine).andExpect(status().isOk()).andExpect(jsonPath("$.modeEssai").value(true)).andExpect(jsonPath("$.items", empty()))
                .andExpect(jsonPath("$.nbEssaiIgnorees").value(1));
        resumeADeclarer(kine).andExpect(status().isOk()).andExpect(jsonPath("$.modeEssai").value(true)).andExpect(jsonPath("$.nbADeclarer").value(0))
                .andExpect(jsonPath("$.nbEnAlerte").value(0));
    }

    @Test
    void apres_la_levee_du_mode_essai_l_ancienne_facture_d_essai_reste_exclue_et_les_nouvelles_sont_proposees() throws Exception {
        Dossier ancien = dossier(kine, "Amel", 10, true, 10, 10);
        UUID factureEssai = facturePecGeneree(kine, ancien.pec());
        assertThat(sql("select numero::text from facture where id = ?", factureEssai)).isEqualTo("1");

        leverModeEssai(cabinetA.id());
        aDeclarer(kine).andExpect(status().isOk()).andExpect(jsonPath("$.modeEssai").value(false)).andExpect(jsonPath("$.items", empty()))
                .andExpect(jsonPath("$.nbEssaiIgnorees").value(1));

        Dossier nouveau = dossier(kine, "Hela", 10, true, 10, 10, "2027-03-01");
        UUID factureReelle = facturePecGeneree(kine, nouveau.pec());
        assertThat(sql("select essai::text from facture where id = ?", factureReelle)).isEqualTo("false");
        String corps = texte(aDeclarer(kine).andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(1))).andExpect(jsonPath("$.nbEssaiIgnorees").value(1))
                .andExpect(jsonPath("$.items[0].numeroAffiche").value("0001/2026")));
        List<String> ids = com.jayway.jsonpath.JsonPath.read(corps, "$.items[*].factureId");
        assertThat(ids).containsExactly(factureReelle.toString()).doesNotContain(factureEssai.toString());
        resumeADeclarer(kine).andExpect(jsonPath("$.nbADeclarer").value(1)).andExpect(jsonPath("$.modeEssai").value(false));
    }

    @Test
    void le_mode_essai_est_propre_a_chaque_cabinet() throws Exception {
        leverModeEssai(cabinetA.id());
        ClientHttp kineB = connecte(KINE_B);
        aDeclarer(kine).andExpect(status().isOk()).andExpect(jsonPath("$.modeEssai").value(false));
        aDeclarer(kineB).andExpect(status().isOk()).andExpect(jsonPath("$.modeEssai").value(true));
    }

    @Test
    void la_facture_cnam_reelle_de_l_api_est_declarable_de_bout_en_bout() throws Exception {
        leverModeEssai(cabinetA.id());
        Dossier d = dossier(kine, "Amel", 10, true, 10, 10);
        UUID facture = facturePecGeneree(kine, d.pec());
        UUID declaration = declarationCreee(kine, "13");
        ajouter(kine, declaration, facture).andExpect(status().isOk()).andExpect(jsonPath("$.lignes", hasSize(1))).andExpect(jsonPath("$.lignes[0].factureId").value(facture.toString()))
                .andExpect(jsonPath("$.lignes[0].numeroAffiche").value("0001/2026")).andExpect(jsonPath("$.lignes[0].bureauCnam").value("13"))
                .andExpect(jsonPath("$.lignes[0].pecCode").value("13/2026/0001")).andExpect(jsonPath("$.lignes[0].nbSeances").value(10))
                .andExpect(jsonPath("$.resume.nbFactures").value(1)).andExpect(jsonPath("$.resume.totalTtcMillimes").value(115_000))
                .andExpect(jsonPath("$.resume.totalHtMillimes").value(107_477)).andExpect(jsonPath("$.resume.totalTvaMillimes").value(7_523));
    }
}
