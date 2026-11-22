package tn.kine.cabinet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tn.kine.commun.montant.Millimes;
import tn.kine.facturation.FacturationTestBase;
import tn.kine.support.ClientHttp;

/**
 * S6a T1 : paramètres de facturation du cabinet (TVA, tarif par défaut, identifiant fiscal, adresse) et état du MODE ESSAI. Contrat 0.8.0.
 * Valeurs FICTIVES (identifiant fiscal « FICTIF-001 », adresse « Adresse fictive 1 »).
 */
class CabinetParametresFacturationApiTest extends FacturationTestBase {

    private static final String KINE_A_EMAIL = "kine.a@a.example.test";
    private static final String SECRETAIRE_A_EMAIL = "secretaire.a@a.example.test";

    private String detail(UUID cabinetId, String champ, String cle) {
        return proprietaire().queryForObject("select details->?->>? from audit_log where cabinet_id = ? and action = 'UPDATE_CABINET_PARAMETRES' order by occurred_at desc limit 1",
                String.class, champ, cle, cabinetId);
    }

    @Test
    void par_defaut_tva_a_700_tarif_identifiant_et_adresse_nuls_et_mode_essai_actif() throws Exception {
        for (String email : List.of(KINE_A_EMAIL, SECRETAIRE_A_EMAIL)) {
            connecte(email).get(PARAMETRES).andExpect(status().isOk())
                    .andExpect(jsonPath("$.tauxTvaBp").value(700))
                    .andExpect(jsonPath("$.tarifSeanceDefautMillimes").doesNotExist())
                    .andExpect(jsonPath("$.identifiantFiscal").isEmpty())
                    .andExpect(jsonPath("$.adresse").isEmpty())
                    .andExpect(jsonPath("$.facturationReelle").value(false))
                    .andExpect(jsonPath("$.dureeSeanceDefautMinutes").value(30));
        }
    }

    @Test
    void les_champs_nuls_sont_serialises_explicitement() throws Exception {
        String corps = texte(connecte(KINE_A_EMAIL).get(PARAMETRES).andExpect(status().isOk()));
        assertThat(corps).contains("\"tarifSeanceDefautMillimes\":null").contains("\"identifiantFiscal\":null").contains("\"adresse\":null");
    }

    @Test
    void la_secretaire_ne_peut_pas_modifier_les_parametres_de_facturation() throws Exception {
        connecte(SECRETAIRE_A_EMAIL).patch(PARAMETRES, Map.of("tauxTvaBp", 0)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
        connecte(KINE_A_EMAIL).get(PARAMETRES).andExpect(jsonPath("$.tauxTvaBp").value(700));
        assertThat(compterAudit(cabinetA.id(), "UPDATE_CABINET_PARAMETRES")).isZero();
    }

    @Test
    void le_kine_regle_la_tva_a_zero_puis_le_tarif_l_identifiant_et_l_adresse_chaque_changement_est_audite_avec_ancien_et_nouveau() throws Exception {
        ClientHttp kine = connecte(KINE_A_EMAIL);
        kine.patch(PARAMETRES, Map.of("tauxTvaBp", 0)).andExpect(status().isOk()).andExpect(jsonPath("$.tauxTvaBp").value(0));
        assertThat(detail(cabinetA.id(), "tauxTvaBp", "ancien")).isEqualTo("700");
        assertThat(detail(cabinetA.id(), "tauxTvaBp", "nouveau")).isEqualTo("0");

        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("tarifSeanceDefautMillimes", 26_500);
        corps.put("identifiantFiscal", "FICTIF-001");
        corps.put("adresse", "Adresse fictive 1");
        kine.patch(PARAMETRES, corps).andExpect(status().isOk())
                .andExpect(jsonPath("$.tarifSeanceDefautMillimes").value(26_500))
                .andExpect(jsonPath("$.identifiantFiscal").value("FICTIF-001"))
                .andExpect(jsonPath("$.adresse").value("Adresse fictive 1"))
                .andExpect(jsonPath("$.tauxTvaBp").value(0));
        assertThat(detail(cabinetA.id(), "tarifSeanceDefautMillimes", "ancien")).isNull();
        assertThat(detail(cabinetA.id(), "tarifSeanceDefautMillimes", "nouveau")).isEqualTo("26500");
        assertThat(detail(cabinetA.id(), "identifiantFiscal", "nouveau")).isEqualTo("FICTIF-001");
        assertThat(compterAudit(cabinetA.id(), "UPDATE_CABINET_PARAMETRES")).isEqualTo(2);
        kine.get(PARAMETRES).andExpect(jsonPath("$.tarifSeanceDefautMillimes").value(26_500)).andExpect(jsonPath("$.tauxTvaBp").value(0));
    }

    @Test
    void la_tva_revient_a_7_pour_cent_apres_zero_et_les_bornes_0_et_10000_sont_acceptees() throws Exception {
        ClientHttp kine = connecte(KINE_A_EMAIL);
        kine.patch(PARAMETRES, Map.of("tauxTvaBp", 10_000)).andExpect(status().isOk());
        kine.patch(PARAMETRES, Map.of("tauxTvaBp", 0)).andExpect(status().isOk());
        kine.patch(PARAMETRES, Map.of("tauxTvaBp", 700)).andExpect(status().isOk()).andExpect(jsonPath("$.tauxTvaBp").value(700));
    }

    @ParameterizedTest
    @ValueSource(longs = {1_000_000_000_000_000L, Millimes.MAX_TARIF + 1})
    void tarif_par_defaut_au_dessus_du_plafond_400_OUT_OF_RANGE_sans_rien_ecrire(long tarif) throws Exception {
        connecte(KINE_A_EMAIL).patch(PARAMETRES, Map.of("tarifSeanceDefautMillimes", tarif)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(1))
                .andExpect(jsonPath("$.errors[0].field").value("tarifSeanceDefautMillimes"))
                .andExpect(jsonPath("$.errors[0].code").value("OUT_OF_RANGE"));
        assertThat(compterAudit(cabinetA.id(), "UPDATE_CABINET_PARAMETRES")).isZero();
        assertThat(proprietaire().queryForObject("select tarif_seance_defaut_millimes from cabinet where id = ?", Long.class, cabinetA.id())).isNull();
    }

    @Test
    void tarif_par_defaut_egal_au_plafond_accepte() throws Exception {
        connecte(KINE_A_EMAIL).patch(PARAMETRES, Map.of("tarifSeanceDefautMillimes", Millimes.MAX_TARIF)).andExpect(status().isOk())
                .andExpect(jsonPath("$.tarifSeanceDefautMillimes").value(Millimes.MAX_TARIF));
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 10_001})
    void taux_de_tva_hors_bornes_400_OUT_OF_RANGE_sur_le_champ_sans_rien_ecrire(int taux) throws Exception {
        connecte(KINE_A_EMAIL).patch(PARAMETRES, Map.of("tauxTvaBp", taux)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors.length()").value(1))
                .andExpect(jsonPath("$.errors[0].field").value("tauxTvaBp"))
                .andExpect(jsonPath("$.errors[0].code").value("OUT_OF_RANGE"));
        assertThat(compterAudit(cabinetA.id(), "UPDATE_CABINET_PARAMETRES")).isZero();
        assertThat(proprietaire().queryForObject("select taux_tva_bp from cabinet where id = ?", Integer.class, cabinetA.id())).isEqualTo(700);
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1, -26_500})
    void tarif_par_defaut_nul_ou_negatif_400_OUT_OF_RANGE(long tarif) throws Exception {
        connecte(KINE_A_EMAIL).patch(PARAMETRES, Map.of("tarifSeanceDefautMillimes", tarif)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("tarifSeanceDefautMillimes"))
                .andExpect(jsonPath("$.errors[0].code").value("OUT_OF_RANGE"));
        assertThat(compterAudit(cabinetA.id(), "UPDATE_CABINET_PARAMETRES")).isZero();
    }

    @Test
    void identifiant_fiscal_au_dela_de_40_et_adresse_au_dela_de_200_400_INVALID_LENGTH_les_deux_erreurs_sont_rapportees_ensemble() throws Exception {
        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("identifiantFiscal", "F".repeat(41));
        corps.put("adresse", "A".repeat(201));
        corps.put("tauxTvaBp", 20_000);
        connecte(KINE_A_EMAIL).patch(PARAMETRES, corps).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(3))
                .andExpect(jsonPath("$.errors[?(@.field == 'identifiantFiscal')].code").value("INVALID_LENGTH"))
                .andExpect(jsonPath("$.errors[?(@.field == 'adresse')].code").value("INVALID_LENGTH"))
                .andExpect(jsonPath("$.errors[?(@.field == 'tauxTvaBp')].code").value("OUT_OF_RANGE"));
        assertThat(compterAudit(cabinetA.id(), "UPDATE_CABINET_PARAMETRES")).isZero();
    }

    @Test
    void longueurs_maximales_40_et_200_acceptees() throws Exception {
        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("identifiantFiscal", "F".repeat(40));
        corps.put("adresse", "A".repeat(200));
        connecte(KINE_A_EMAIL).patch(PARAMETRES, corps).andExpect(status().isOk());
    }

    @Test
    void une_chaine_blanche_efface_l_identifiant_fiscal_et_l_adresse() throws Exception {
        ClientHttp kine = connecte(KINE_A_EMAIL);
        kine.patch(PARAMETRES, Map.of("identifiantFiscal", "FICTIF-001", "adresse", "Adresse fictive 1")).andExpect(status().isOk());
        kine.patch(PARAMETRES, Map.of("identifiantFiscal", "  ", "adresse", "")).andExpect(status().isOk())
                .andExpect(jsonPath("$.identifiantFiscal").isEmpty()).andExpect(jsonPath("$.adresse").isEmpty());
        assertThat(detail(cabinetA.id(), "identifiantFiscal", "ancien")).isEqualTo("FICTIF-001");
        assertThat(detail(cabinetA.id(), "identifiantFiscal", "nouveau")).isNull();
    }

    @Test
    void corps_vide_ou_memes_valeurs_ne_changent_rien_et_n_ecrivent_pas_d_audit() throws Exception {
        ClientHttp kine = connecte(KINE_A_EMAIL);
        kine.patch(PARAMETRES, Map.of()).andExpect(status().isOk());
        kine.patch(PARAMETRES, Map.of("tauxTvaBp", 700)).andExpect(status().isOk());
        assertThat(compterAudit(cabinetA.id(), "UPDATE_CABINET_PARAMETRES")).isZero();
    }

    @Test
    void l_api_ne_peut_jamais_lever_le_mode_essai_meme_en_envoyant_facturationReelle() throws Exception {
        ClientHttp kine = connecte(KINE_A_EMAIL);
        kine.patch(PARAMETRES, Map.of("facturationReelle", true)).andExpect(status().isOk()).andExpect(jsonPath("$.facturationReelle").value(false));
        kine.get(PARAMETRES).andExpect(jsonPath("$.facturationReelle").value(false));
        assertThat(compter("select count(*) from validation_facturation")).isZero();
    }

    @Test
    void la_levee_par_l_exploitant_n_agit_que_sur_son_cabinet() throws Exception {
        leverModeEssai(cabinetA.id());
        connecte(KINE_A_EMAIL).get(PARAMETRES).andExpect(jsonPath("$.facturationReelle").value(true));
        connecte(SECRETAIRE_A_EMAIL).get(PARAMETRES).andExpect(jsonPath("$.facturationReelle").value(true));
        connecte("kine.b@b.example.test").get(PARAMETRES).andExpect(jsonPath("$.facturationReelle").value(false));
    }

    @Test
    void modifier_la_tva_du_cabinet_A_ne_change_pas_celle_du_cabinet_B() throws Exception {
        connecte(KINE_A_EMAIL).patch(PARAMETRES, Map.of("tauxTvaBp", 0, "tarifSeanceDefautMillimes", 26_500)).andExpect(status().isOk());
        connecte("kine.b@b.example.test").get(PARAMETRES).andExpect(jsonPath("$.tauxTvaBp").value(700))
                .andExpect(jsonPath("$.tarifSeanceDefautMillimes").doesNotExist());
        assertThat(compterAudit(cabinetB.id(), "UPDATE_CABINET_PARAMETRES")).isZero();
    }

    @Test
    void sans_session_401() throws Exception {
        ClientHttp anonyme = client();
        anonyme.get(PARAMETRES).andExpect(status().isUnauthorized());
        anonyme.patch(PARAMETRES, Map.of("tauxTvaBp", 0)).andExpect(status().isUnauthorized());
    }

    @Test
    void un_taux_de_tva_non_numerique_rejete_n_est_jamais_journalise() throws Exception {
        String rejetee = "Taux-Rejete-Zq9";
        List<String> logs = capturerLogs(() -> connecte(KINE_A_EMAIL).patch(PARAMETRES, Map.of("tauxTvaBp", rejetee)).andExpect(status().isBadRequest()));
        assertThat(logs).isNotEmpty();
        for (String ligne : logs) assertThat(ligne).doesNotContain(rejetee);
    }

    @Test
    void une_valeur_rejetee_n_est_jamais_journalisee() throws Exception {
        String rejetee = "Valeur-Rejetee-Unique-777";
        List<String> logs = capturerLogs(() -> connecte(KINE_A_EMAIL).patch(PARAMETRES, Map.of("adresse", rejetee + "A".repeat(200))));
        assertThat(logs).isNotEmpty();
        for (String ligne : logs) assertThat(ligne).doesNotContain(rejetee);
    }
}
