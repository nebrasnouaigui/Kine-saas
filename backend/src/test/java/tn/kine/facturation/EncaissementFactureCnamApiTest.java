package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/**
 * S6b T6 (dette D-69) : la créance d'une séance dit qu'elle est sur une facture CNAM ACTIVE ({@code factureCnam}, une référence de facture : numéro, statut,
 * essai) ; nulle sinon, y compris après l'avoir. Réponse minimisée (aucun nom d'assuré, aucun montant de la facture). Une seule requête pour une liste d'impayés.
 * Données fictives ; horloge fixée (2026-12-07 à Tunis).
 */
class EncaissementFactureCnamApiTest extends FacturePecTestBase {

    private ClientHttp kine;

    @BeforeEach
    void connecterKine() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kine = connecte(KINE_A);
    }

    @Test
    void la_creance_d_une_seance_facturee_indique_la_facture_cnam_active_et_pas_avant_ni_apres_l_avoir() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID enc = encaissementOuvert(kine, d.rdvs().get(0), 26_500L);
        kine.get(ENC + "/" + enc).andExpect(status().isOk()).andExpect(jsonPath("$.factureCnam").isEmpty());

        UUID facture = facturePecGeneree(kine, d.pec());
        kine.get(ENC + "/" + enc).andExpect(status().isOk()).andExpect(jsonPath("$.factureCnam.id").value(facture.toString()))
                .andExpect(jsonPath("$.factureCnam.numeroAffiche").value("E-0001/2026")).andExpect(jsonPath("$.factureCnam.statut").value("EMISE"))
                .andExpect(jsonPath("$.factureCnam.type").value("FACTURE")).andExpect(jsonPath("$.factureCnam.essai").value(true))
                .andExpect(jsonPath("$.facture").isEmpty()); // la facture de séance est un autre champ

        avoirPec(kine, facture, "AUTRE").andExpect(status().isCreated());
        kine.get(ENC + "/" + enc).andExpect(status().isOk()).andExpect(jsonPath("$.factureCnam").isEmpty());
    }

    @Test
    void une_seance_de_pec_non_facturee_ou_d_une_autre_pec_n_a_pas_de_facture_cnam() throws Exception {
        Dossier facturee = dossier(kine, "Amel", 10, true, 3, 3);
        Dossier autre = dossier(kine, "Hela", 10, true, 3, 3, "2027-03-01");
        UUID encAutre = encaissementOuvert(kine, autre.rdvs().get(0), 26_500L);
        UUID encFacturee = encaissementOuvert(kine, facturee.rdvs().get(0), 26_500L);
        facturePecGeneree(kine, facturee.pec());
        kine.get(ENC + "/" + encAutre).andExpect(jsonPath("$.factureCnam").isEmpty());
        kine.get(ENC + "/" + encFacturee).andExpect(jsonPath("$.factureCnam").isNotEmpty());
    }

    @Test
    void la_liste_des_impayes_porte_l_indication_et_la_reponse_est_minimisee() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        for (UUID rdv : d.rdvs()) encaissementOuvert(kine, rdv, 26_500L);
        facturePecGeneree(kine, d.pec());
        String corps = texte(kine.get(ENC + "?soldeRestant=true").andExpect(status().isOk()));
        assertThat(corps).contains("\"factureCnam\"").contains("E-0001/2026").doesNotContain("nomAssure").doesNotContain("affiliation").doesNotContain("praticienNom")
                .doesNotContain("115000");
    }

    @Test
    void la_facture_cnam_d_un_autre_cabinet_n_apparait_jamais() throws Exception {
        Dossier a = dossier(kine, "Amel", 10, true, 3, 3);
        facturePecGeneree(kine, a.pec());
        ClientHttp kineB = connecte(KINE_B);
        UUID patientB = patientCnam(kineB, "Hela");
        UUID pecB = pecCreee(kineB, pec(patientB, "13", 1));
        UUID rdvB = seanceEffectueeAvecPec(kineB, patientB, pecB, "2026-12-07", "09:00");
        UUID encB = encaissementOuvert(kineB, rdvB, 26_500L);
        kineB.get(ENC + "/" + encB).andExpect(status().isOk()).andExpect(jsonPath("$.factureCnam").isEmpty());
    }
}
