package tn.kine.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;
import tn.kine.patient.service.PatientDemo;
import tn.kine.support.AbstractApiTest;
import tn.kine.support.ClientHttp;

/**
 * Plan S6a section 9 : jeu de démonstration FICTIF de l'encaissement (horloge fixée au mercredi 2026-12-02, « hier » = 2026-12-01). Cinq reçus dont un ANNULE
 * (numéros 1 à 5 sans trou), suite d'essai 1 à 6 sans trou (4 factures émises, 1 annulée, 1 avoir), AUCUN compteur de la suite réelle, caisse d'hier et
 * d'aujourd'hui, soldes par patient lus par l'API, cabinet B vide, rechargement sans doublon.
 */
@ActiveProfiles("demo")
class DonneesDemoEncaissementTest extends AbstractApiTest {

    private static final String MDP_DEMO = "Demo-Fictif-2026";
    private static final String HIER = "2026-12-01";
    private static final String AUJOURDHUI = "2026-12-02";

    @Autowired DemoDataLoader demo;

    private int compter(String sql, Object... args) {
        Integer n = proprietaire().queryForObject(sql, Integer.class, args);
        return n == null ? 0 : n;
    }

    private UUID cabinetDemoA() { return proprietaire().queryForObject("select id from cabinet where nom = ?", UUID.class, DemoDataLoader.NOM_CABINET); }

    private UUID cabinetDemoB() { return proprietaire().queryForObject("select id from cabinet where nom = ?", UUID.class, DemoDataLoader.NOM_CABINET_B); }

    private ClientHttp charger() throws Exception {
        horloge.fixer(instant("2026-12-02T10:30:00Z"));
        demo.charger();
        horloge.reinitialiser(); // la session HTTP expire sur l'horloge réelle : les données restent celles du mercredi fixé
        ClientHttp kine = client();
        kine.login("kine@example.test", MDP_DEMO).andExpect(status().isOk());
        return kine;
    }

    private void solde(ClientHttp kine, String patient, long nonPaye, int impayes, int aEncaisser) throws Exception {
        kine.get("/api/v1/patients/" + PatientDemo.idDe(patient) + "/solde").andExpect(status().isOk())
                .andExpect(jsonPath("$.totalNonPayeMillimes").value(nonPaye)).andExpect(jsonPath("$.encaissementsImpayes").value(impayes))
                .andExpect(jsonPath("$.seancesAEncaisser").value(aEncaisser)).andExpect(jsonPath("$.encaissementsARegulariser").value(0));
    }

    @Test
    void cinq_recus_dont_un_annule_numeros_1_a_5_sans_trou_et_aucun_reste_hors_pec() throws Exception {
        charger();
        UUID a = cabinetDemoA();
        assertThat(proprietaire().queryForList("select numero from recu where cabinet_id = ? order by numero", Integer.class, a)).containsExactly(1, 2, 3, 4, 5);
        assertThat(compter("select count(*) from recu where cabinet_id = ? and statut = 'ANNULE'", a)).isEqualTo(1);
        assertThat(compter("select count(*) from recu r join paiement_patient p on p.id = r.paiement_id join encaissement e on e.id = p.encaissement_id"
                + " where e.cabinet_id = ? and e.pec_id is null", a)).as("un reçu n'existe que pour un patient avec PEC").isZero();
        assertThat(compter("select dernier_numero from compteur_numerotation where cabinet_id = ? and type = 'RECU'", a)).isEqualTo(5);
    }

    @Test
    void suite_d_essai_1_a_6_sans_trou_4_factures_1_annulee_1_avoir_et_aucun_compteur_de_la_suite_reelle() throws Exception {
        charger();
        UUID a = cabinetDemoA();
        assertThat(proprietaire().queryForList("select numero from facture where cabinet_id = ? and essai order by numero", Integer.class, a)).containsExactly(1, 2, 3, 4, 5, 6);
        assertThat(compter("select count(*) from facture where cabinet_id = ? and not essai", a)).isZero();
        assertThat(compter("select count(*) from facture where cabinet_id = ? and type = 'FACTURE' and statut = 'EMISE'", a)).isEqualTo(4);
        assertThat(compter("select count(*) from facture where cabinet_id = ? and type = 'FACTURE' and statut = 'ANNULEE'", a)).isEqualTo(1);
        assertThat(compter("select count(*) from facture where cabinet_id = ? and type = 'AVOIR'", a)).isEqualTo(1);
        assertThat(compter("select count(*) from compteur_numerotation where cabinet_id = ? and type = 'FACTURE'", a)).isZero();
        assertThat(compter("select dernier_numero from compteur_numerotation where cabinet_id = ? and type = 'FACTURE_ESSAI'", a)).isEqualTo(6);
        assertThat(compter("select count(*) from validation_facturation where cabinet_id = ?", a)).as("mode essai : aucune validation").isZero();
        assertThat(proprietaire().queryForObject("select numero from facture where cabinet_id = ? and type = 'AVOIR'", Integer.class, a)).isEqualTo(6);
    }

    @Test
    void caisse_d_hier_et_d_aujourd_hui_lues_par_l_api() throws Exception {
        ClientHttp kine = charger();
        kine.get("/api/v1/caisse?date=" + HIER).andExpect(status().isOk()).andExpect(jsonPath("$.totauxParMode.ESPECES").value(41_500))
                .andExpect(jsonPath("$.totauxParMode.CHEQUE").value(11_500)).andExpect(jsonPath("$.totauxParMode.VIREMENT").value(11_500))
                .andExpect(jsonPath("$.totalGeneralMillimes").value(64_500));
        kine.get("/api/v1/caisse?date=" + AUJOURDHUI).andExpect(status().isOk()).andExpect(jsonPath("$.totauxParMode.ESPECES").value(10_000))
                .andExpect(jsonPath("$.totauxParMode.CHEQUE").value(5_000)).andExpect(jsonPath("$.totauxParMode.VIREMENT").value(11_500))
                .andExpect(jsonPath("$.totalGeneralMillimes").value(26_500));
    }

    @Test
    void soldes_des_patients_de_demonstration_lus_par_l_api() throws Exception {
        ClientHttp kine = charger();
        solde(kine, "P01", 5_000, 1, 1);
        solde(kine, "P08", 0, 0, 1);
        solde(kine, "P09", 11_500, 1, 0);
        solde(kine, "P18", 25_000, 2, 0);
        kine.get("/api/v1/patients/" + PatientDemo.idDe("P05") + "/solde").andExpect(jsonPath("$.totalNonPayeMillimes").value(26_500));
    }

    @Test
    void la_seance_hors_accord_de_p05_est_a_part_cnam_nulle_au_tarif_complet_document_facture_sans_paiement() throws Exception {
        ClientHttp kine = charger();
        assertThat(compter("select count(*) from encaissement e where e.cabinet_id = ? and e.hors_accord and e.part_cnam_millimes = 0 and e.reste_a_charge_millimes = 26500"
                + " and e.patient_id = ?", cabinetDemoA(), PatientDemo.idDe("P05"))).isEqualTo(1);
        List<String> encaissementsP05 = proprietaire().queryForList("select id::text from encaissement where patient_id = ?", String.class, PatientDemo.idDe("P05"));
        kine.get("/api/v1/encaissements/" + encaissementsP05.get(0)).andExpect(jsonPath("$.typeDocument").value("FACTURE")).andExpect(jsonPath("$.paiements.length()").value(0))
                .andExpect(jsonPath("$.facture").isEmpty());
    }

    @Test
    void le_cabinet_b_est_vide_et_le_rechargement_ne_duplique_rien() throws Exception {
        charger();
        UUID a = cabinetDemoA();
        int paiements = compter("select count(*) from paiement_patient where cabinet_id = ?", a);
        int encaissements = compter("select count(*) from encaissement where cabinet_id = ?", a);
        demo.charger();
        assertThat(compter("select count(*) from paiement_patient where cabinet_id = ?", a)).isEqualTo(paiements);
        assertThat(compter("select count(*) from encaissement where cabinet_id = ?", a)).isEqualTo(encaissements).isEqualTo(11);
        UUID b = cabinetDemoB();
        for (String table : List.of("encaissement", "paiement_patient", "recu", "facture", "compteur_numerotation")) {
            assertThat(compter("select count(*) from " + table + " where cabinet_id = ?", b)).as(table).isZero();
        }
    }

    @Test
    void les_parametres_de_facturation_de_demonstration_sont_fictifs_et_le_mode_essai_reste_actif() throws Exception {
        ClientHttp kine = charger();
        kine.get("/api/v1/cabinet/parametres").andExpect(jsonPath("$.tarifSeanceDefautMillimes").value(26_500)).andExpect(jsonPath("$.tauxTvaBp").value(700))
                .andExpect(jsonPath("$.facturationReelle").value(false));
        assertThat(proprietaire().queryForObject("select identifiant_fiscal from cabinet where id = ?", String.class, cabinetDemoA())).startsWith("FICTIF");
    }
}
