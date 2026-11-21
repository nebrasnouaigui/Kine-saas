package tn.kine.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.patient.service.PatientDemo;
import tn.kine.support.AbstractApiTest;
import tn.kine.support.ClientHttp;

/**
 * Plan S4 test 32 et section 5 : 9 PEC de démonstration (E1 à E9), compteurs lus par l'API (identiques quel que soit le jour), noms de bureau,
 * n° d'assuré chiffrés, E5 et E6 de n° différents, patients hors CNAM sans PEC, rechargement sans doublon, cabinet B sans PEC, E1 confirmable,
 * E9 (P09, SA7) sans séance rattachée au chargement puis rattachable (2 faites, aucune hors accord). Données FICTIVES.
 */
@ActiveProfiles("demo")
class DonneesDemoPecTest extends AbstractApiTest {

    private static final String MDP_DEMO = "Demo-Fictif-2026";

    @Autowired DemoDataLoader demo;

    private int compter(String sql, Object... args) {
        Integer n = proprietaire().queryForObject(sql, Integer.class, args);
        return n == null ? 0 : n;
    }

    private UUID cabinetA() { return proprietaire().queryForObject("select id from cabinet where nom = ?", UUID.class, DemoDataLoader.NOM_CABINET); }

    private UUID cabinetB() { return proprietaire().queryForObject("select id from cabinet where nom = ?", UUID.class, DemoDataLoader.NOM_CABINET_B); }

    private ClientHttp charger() throws Exception {
        horloge.fixer(instant("2026-12-02T10:30:00Z"));
        demo.charger();
        horloge.reinitialiser(); // la session HTTP expire sur l'horloge réelle : les données restent celles du mercredi fixé
        ClientHttp kine = client();
        kine.login("kine@example.test", MDP_DEMO).andExpect(status().isOk());
        return kine;
    }

    private UUID pec(String bureau, int numero) {
        return proprietaire().queryForObject("select id from prise_en_charge where bureau_cnam = ? and numero_ordre = ? and cabinet_id = ?", UUID.class,
                bureau, numero, cabinetA());
    }

    private ResultActions lire(ClientHttp kine, String bureau, int numero) throws Exception {
        return kine.get("/api/v1/pec/" + pec(bureau, numero)).andExpect(status().isOk());
    }

    private void verifier(ClientHttp kine, String bureau, int numero, int faites, int planifiees, Integer restantes, Integer aPlanifier, int horsAccord,
                          boolean alerte) throws Exception {
        ResultActions r = lire(kine, bureau, numero).andExpect(jsonPath("$.compteurs.faites").value(faites))
                .andExpect(jsonPath("$.compteurs.planifiees").value(planifiees)).andExpect(jsonPath("$.compteurs.horsAccord").value(horsAccord))
                .andExpect(jsonPath("$.compteurs.alerte").value(alerte));
        if (restantes == null) r.andExpect(jsonPath("$.compteurs.restantes").doesNotExist()).andExpect(jsonPath("$.compteurs.aPlanifier").doesNotExist());
        else r.andExpect(jsonPath("$.compteurs.restantes").value(restantes)).andExpect(jsonPath("$.compteurs.aPlanifier").value(aPlanifier));
    }

    @Test
    void neuf_pec_avec_les_compteurs_attendus_lus_par_l_api() throws Exception {
        ClientHttp kine = charger();
        assertThat(compter("select count(*) from prise_en_charge where cabinet_id = ?", cabinetA())).isEqualTo(9);
        verifier(kine, "13", 1, 3, 4, 5, 1, 0, false);       // E1 : REDUITE 8, à confirmer en démo
        verifier(kine, "13", 2, 8, 2, 2, 0, 0, true);        // E2 : alerte
        verifier(kine, "15", 1, 6, 1, 0, 0, 1, true);        // E3 : 1 hors accord
        verifier(kine, "81", 1, 2, 4, null, null, 0, false); // E4 : sans accord
        verifier(kine, "85", 1, 2, 4, 4, 0, 0, false);       // E5
        verifier(kine, "99", 1, 0, 0, null, null, 0, false); // E6
        verifier(kine, "55", 1, 0, 2, 0, 0, 1, true);        // E7 : REFUSEE, 1 hors accord
        verifier(kine, "13", 3, 3, 3, 5, 2, 0, false);       // E8
        verifier(kine, "14", 1, 0, 0, null, null, 0, false); // E9 : au chargement, aucune séance rattachée
        lire(kine, "13", 1).andExpect(jsonPath("$.statutAccord").value("REDUITE")).andExpect(jsonPath("$.statutCycle").value("BROUILLON"));
        lire(kine, "13", 2).andExpect(jsonPath("$.statutAccord").value("ACCORDEE")).andExpect(jsonPath("$.statutCycle").value("CONFIRMEE"));
        lire(kine, "55", 1).andExpect(jsonPath("$.statutAccord").value("REFUSEE"));
    }

    /** m-9 (revue S4) : l'année des PEC de démonstration vient de l'horloge, pas d'une constante (un mercredi de 2027 donne des PEC de 2027). */
    @Test
    void l_annee_des_pec_de_demo_derive_de_l_horloge() throws Exception {
        horloge.fixer(instant("2027-03-10T10:30:00Z"));
        demo.charger();
        horloge.reinitialiser();
        assertThat(compter("select count(*) from prise_en_charge where cabinet_id = ? and annee = 2027", cabinetA())).isEqualTo(9);
        assertThat(compter("select count(*) from prise_en_charge where annee = 2026")).isZero();
    }

    @Test
    void noms_de_bureau_par_l_api_et_seule_e6_porte_l_avertissement() throws Exception {
        ClientHttp kine = charger();
        lire(kine, "13", 1).andExpect(jsonPath("$.bureauCnamNom").value("Ben Arous")).andExpect(jsonPath("$.avertissements").isEmpty());
        lire(kine, "15", 1).andExpect(jsonPath("$.bureauCnamNom").value("Elmourouj")).andExpect(jsonPath("$.avertissements").isEmpty());
        lire(kine, "81", 1).andExpect(jsonPath("$.bureauCnamNom").value("Tunis 1")).andExpect(jsonPath("$.avertissements").isEmpty());
        lire(kine, "85", 1).andExpect(jsonPath("$.bureauCnamNom").value("Tunis 3"));
        lire(kine, "55", 1).andExpect(jsonPath("$.bureauCnamNom").value("Sfax Ville"));
        lire(kine, "14", 1).andExpect(jsonPath("$.bureauCnamNom").value("Hammem Lif"));
        lire(kine, "99", 1).andExpect(jsonPath("$.bureauCnamNom").doesNotExist()).andExpect(jsonPath("$.avertissements[0]").value("BUREAU_CNAM_INCONNU"));
    }

    @Test
    void numeros_d_assure_chiffres_e5_et_e6_differents_et_patients_hors_cnam_sans_pec() throws Exception {
        charger();
        for (String colonne : List.of("affiliation_racine_chiffree", "affiliation_cle_chiffree")) {
            assertThat(compter("select count(*) from prise_en_charge where cabinet_id = ? and " + colonne + " not like 'v2:%'", cabinetA())).isZero();
        }
        assertThat(compter("select count(distinct affiliation_bidx) from prise_en_charge where cabinet_id = ?", cabinetA())).isEqualTo(9);
        UUID p07 = PatientDemo.idDe("P07");
        List<String> bidx = proprietaire().queryForList("select affiliation_bidx from prise_en_charge where patient_id = ?", String.class, p07);
        assertThat(bidx).hasSize(2).doesNotHaveDuplicates();
        for (String hors : List.of("P08", "P10", "P11", "P13", "P15", "P16", "P20")) {
            assertThat(compter("select count(*) from prise_en_charge where patient_id = ?", PatientDemo.idDe(hors))).as(hors).isZero();
        }
        assertThat(compter("select count(*) from prise_en_charge where cabinet_id = ?", cabinetB())).isZero();
    }

    @Test
    void le_rechargement_ne_cree_aucun_doublon_et_les_compteurs_ne_dependent_pas_du_jour() throws Exception {
        charger();
        demo.charger();
        assertThat(compter("select count(*) from prise_en_charge")).isEqualTo(9);
        assertThat(compter("select count(*) from rendez_vous where hors_accord")).isEqualTo(2);
        assertThat(compter("select count(*) from rendez_vous where pec_id is not null")).isEqualTo(7 + 10 + 8 + 6 + 6 + 3 + 6);
    }

    @Test
    void e1_est_confirmable_en_demo_sans_accord_modifie_et_e9_se_rattache_a_sa7_sans_hors_accord() throws Exception {
        ClientHttp kine = charger();
        UUID e1 = pec("13", 1);
        kine.post("/api/v1/pec/" + e1 + "/confirmation", Map.of("version", 0)).andExpect(status().isOk()).andExpect(jsonPath("$.statutCycle").value("CONFIRMEE"))
                .andExpect(jsonPath("$.statutAccord").value("REDUITE"));
        // E9 : SA7 (P09) n'est pas rattachée au chargement ; elle se rattache après coup
        UUID p09 = PatientDemo.idDe("P09");
        assertThat(compter("select count(*) from rendez_vous where patient_id = ? and pec_id is not null", p09)).isZero();
        UUID serie = proprietaire().queryForObject("select id from serie_seances where patient_id = ?", UUID.class, p09);
        UUID e9 = pec("14", 1);
        kine.post("/api/v1/pec/" + e9 + "/rattachements", Map.of("serieId", serie.toString())).andExpect(status().isOk())
                .andExpect(jsonPath("$.compteurs.faites").value(2)).andExpect(jsonPath("$.compteurs.planifiees").value(2))
                .andExpect(jsonPath("$.compteurs.horsAccord").value(0)).andExpect(jsonPath("$.compteurs.restantes").doesNotExist());
        assertThat(compter("select count(*) from rendez_vous where patient_id = ? and hors_accord", p09)).isZero();
    }

    @Test
    void le_journal_de_demo_porte_des_lignes_create_pec_et_read_pec_avec_patient_id() throws Exception {
        charger();
        assertThat(compter("select count(*) from audit_log where action = 'CREATE_PEC' and patient_id is not null and request_id like 'demo-%'")).isGreaterThanOrEqualTo(1);
        assertThat(compter("select count(*) from audit_log where action = 'READ_PEC' and patient_id is not null and request_id like 'demo-%'")).isGreaterThanOrEqualTo(2);
    }
}
