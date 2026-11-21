package tn.kine.priseencharge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/** Plan S4, tests 5, 14, 19 et 40 : accord, confirmation (décision du CEO), réouverture, figement, verrou DEPOSEE, qualité figée. Données fictives. */
class PecCycleApiTest extends PecTestBase {

    private UUID nouvelle(ClientHttp kine) throws Exception {
        return pecCreee(kine, pec(patientCnam(kine, "Amel"), "13", 1));
    }

    private Map<String, Object> modif(ClientHttp kine, UUID id, Object... clesValeurs) throws Exception {
        return remplacement(kine, id, clesValeurs);
    }

    // ---- test 5 (S4-2) : accord ----

    @Test
    void accord_huit_sur_dix_donne_reduite_sans_ecraser_les_prescrites_et_audit_accord() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID id = nouvelle(kine);
        accord(kine, id, "ACCORDEE", 8).andExpect(status().isOk()).andExpect(jsonPath("$.statutAccord").value("REDUITE"))
                .andExpect(jsonPath("$.nbAutorisees").value(8)).andExpect(jsonPath("$.nbPrescrites").value(10))
                .andExpect(jsonPath("$.compteurs.autorisees").value(8)).andExpect(jsonPath("$.compteurs.restantes").value(8))
                .andExpect(jsonPath("$.statutCycle").value("BROUILLON"));
        assertThat(compter("select count(*) from audit_log where action = 'UPDATE_PEC' and details->>'operation' = 'ACCORD' and patient_id is not null"))
                .isEqualTo(1);
    }

    @Test
    void accord_complet_refuse_et_en_attente() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID id = nouvelle(kine);
        accord(kine, id, "ACCORDEE", 10).andExpect(status().isOk()).andExpect(jsonPath("$.statutAccord").value("ACCORDEE"));
        accord(kine, id, "REFUSEE", null).andExpect(status().isOk()).andExpect(jsonPath("$.statutAccord").value("REFUSEE")).andExpect(jsonPath("$.nbAutorisees").value(0));
        accord(kine, id, "EN_ATTENTE", null).andExpect(status().isOk()).andExpect(jsonPath("$.statutAccord").value("EN_ATTENTE"))
                .andExpect(jsonPath("$.compteurs.restantes").doesNotExist());
    }

    @Test
    void accordee_exige_un_nombre_et_les_bornes_sont_controlees() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID id = nouvelle(kine);
        accord(kine, id, "ACCORDEE", null).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("nbAutorisees"))
                .andExpect(jsonPath("$.errors[0].code").value("REQUIRED"));
        accord(kine, id, "ACCORDEE", 201).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("nbAutorisees"));
        accord(kine, id, "ACCORDEE", 0).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("nbAutorisees"));
        kine.post(PEC + "/" + id + "/accord", Map.of("decision", "PEUT_ETRE", "version", 0)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("decision")).andExpect(jsonPath("$.errors[0].code").value("INVALID_FORMAT"));
    }

    @Test
    void version_perimee_409_version_conflict() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID id = nouvelle(kine);
        kine.post(PEC + "/" + id + "/accord", Map.of("decision", "REFUSEE", "version", 99)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));
        kine.post(PEC + "/" + id + "/confirmation", Map.of("version", 99)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));
        kine.put(PEC + "/" + id, modif(kine, id, "referenceOrdonnance", "X", "version", 99)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));
    }

    // ---- test 14 (S4-12) : confirmation, décision du CEO ----

    @Test
    void brouillon_complete_sans_accord_est_confirmee_et_l_accord_reste_en_attente() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID id = nouvelle(kine);
        confirmer(kine, id).andExpect(status().isOk()).andExpect(jsonPath("$.statutCycle").value("CONFIRMEE"))
                .andExpect(jsonPath("$.statutAccord").value("EN_ATTENTE"));
        assertThat(sql("select statut_cycle from prise_en_charge where id = ?", id)).isEqualTo("CONFIRMEE");
        assertThat(compter("select count(*) from prise_en_charge where id = ? and confirmee_le is not null and confirmee_par = ?", id, kineA.id())).isEqualTo(1);
        assertThat(compter("select count(*) from audit_log where details->>'operation' = 'CONFIRMATION'")).isEqualTo(1);
    }

    @Test
    void confirmation_incomplete_409_avec_les_champs_manquants() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patient(kine, "Amel");
        Map<String, Object> vide = pec(patient);
        vide.remove("affiliationRacine");
        vide.remove("affiliationCle");
        vide.remove("tarifCnamMillimes");
        vide.put("nbPrescrites", 0);
        UUID id = pecCreee(kine, vide);
        lirePec(kine, id).andExpect(jsonPath("$.champsManquantsPourConfirmer.length()").value(4));
        confirmer(kine, id).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PEC_INCOMPLETE"))
                .andExpect(jsonPath("$.champsManquants[0]").value("affiliationRacine")).andExpect(jsonPath("$.champsManquants[1]").value("affiliationCle"))
                .andExpect(jsonPath("$.champsManquants[2]").value("nbPrescrites")).andExpect(jsonPath("$.champsManquants[3]").value("tarifCnamMillimes"));
        assertThat(sql("select statut_cycle from prise_en_charge where id = ?", id)).isEqualTo("BROUILLON");
        kine.put(PEC + "/" + id, modif(kine, id, "affiliationRacine", "99000002", "affiliationCle", "34", "nbPrescrites", 6, "tarifCnamMillimes", 11_500))
                .andExpect(status().isOk()).andExpect(jsonPath("$.champsManquantsPourConfirmer").isEmpty());
        confirmer(kine, id).andExpect(status().isOk());
    }

    @Test
    void racine_seule_ou_cle_seule_ne_suffit_pas() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        Map<String, Object> seuleRacine = pec(patient(kine, "Amel"), "13", 1);
        seuleRacine.remove("affiliationCle");
        UUID a = pecCreee(kine, seuleRacine);
        confirmer(kine, a).andExpect(status().isConflict()).andExpect(jsonPath("$.champsManquants.length()").value(1))
                .andExpect(jsonPath("$.champsManquants[0]").value("affiliationCle"));
        Map<String, Object> seuleCle = pec(patient(kine, "Sami"), "13", 2);
        seuleCle.remove("affiliationRacine");
        UUID b = pecCreee(kine, seuleCle);
        confirmer(kine, b).andExpect(status().isConflict()).andExpect(jsonPath("$.champsManquants[0]").value("affiliationRacine"));
    }

    @Test
    void accord_refuse_la_pec_ne_se_confirme_pas() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID id = nouvelle(kine);
        accord(kine, id, "REFUSEE", null).andExpect(status().isOk());
        confirmer(kine, id).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PEC_REFUSEE"));
    }

    @Test
    void apres_confirmation_tarif_et_prescrites_sont_figes_mais_accord_et_autorisees_restent_libres() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID id = nouvelle(kine);
        confirmer(kine, id).andExpect(status().isOk());
        kine.put(PEC + "/" + id, modif(kine, id, "tarifCnamMillimes", 12_000)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PEC_FIGEE"))
                .andExpect(jsonPath("$.champsManquants[0]").value("tarifCnamMillimes"));
        kine.put(PEC + "/" + id, modif(kine, id, "nbPrescrites", 12, "tarifCnamMillimes", 12_000)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.champsManquants.length()").value(2));
        // valeurs identiques : rien ne change, donc rien n'est refusé
        kine.put(PEC + "/" + id, modif(kine, id, "nbPrescrites", 10, "tarifCnamMillimes", 11_500)).andExpect(status().isOk());
        // champs libres
        kine.put(PEC + "/" + id, modif(kine, id, "frequenceParSemaine", 3, "referenceOrdonnance", "ORD-FICTIVE-1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.frequenceParSemaine").value(3)).andExpect(jsonPath("$.referenceOrdonnance").value("ORD-FICTIVE-1"));
        accord(kine, id, "ACCORDEE", 8).andExpect(status().isOk()).andExpect(jsonPath("$.statutAccord").value("REDUITE"))
                .andExpect(jsonPath("$.statutCycle").value("CONFIRMEE"));
        accord(kine, id, "ACCORDEE", 9).andExpect(status().isOk()).andExpect(jsonPath("$.nbAutorisees").value(9));
    }

    @Test
    void accord_refuse_sur_une_pec_confirmee_elle_reste_confirmee_et_ne_se_reconfirme_qu_apres_reouverture() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID id = nouvelle(kine);
        confirmer(kine, id).andExpect(status().isOk());
        accord(kine, id, "REFUSEE", null).andExpect(status().isOk()).andExpect(jsonPath("$.statutCycle").value("CONFIRMEE"))
                .andExpect(jsonPath("$.statutAccord").value("REFUSEE"));
        confirmer(kine, id).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TRANSITION_INTERDITE"));
        rouvrir(kine, id).andExpect(status().isOk()).andExpect(jsonPath("$.statutCycle").value("BROUILLON"));
        confirmer(kine, id).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PEC_REFUSEE"));
    }

    @Test
    void reouverture_libere_les_champs_et_est_auditee_confirmer_deux_fois_409() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID id = nouvelle(kine);
        confirmer(kine, id).andExpect(status().isOk());
        confirmer(kine, id).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TRANSITION_INTERDITE"));
        rouvrir(kine, id).andExpect(status().isOk()).andExpect(jsonPath("$.statutCycle").value("BROUILLON"));
        kine.put(PEC + "/" + id, modif(kine, id, "tarifCnamMillimes", 12_000)).andExpect(status().isOk()).andExpect(jsonPath("$.tarifCnamMillimes").value(12_000));
        rouvrir(kine, id).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TRANSITION_INTERDITE")); // déjà BROUILLON
        assertThat(compter("select count(*) from audit_log where details->>'operation' = 'REOUVERTURE'")).isEqualTo(1);
        assertThat(compter("select count(*) from audit_log where details->>'operation' = 'CHAMPS'")).isEqualTo(1);
    }

    @Test
    void pec_au_bureau_inconnu_complete_se_confirme_avec_l_avertissement() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID id = pecCreee(kine, pec(patientCnam(kine, "Amel"), "99", 1));
        confirmer(kine, id).andExpect(status().isOk()).andExpect(jsonPath("$.statutCycle").value("CONFIRMEE"))
                .andExpect(jsonPath("$.avertissements[0]").value("BUREAU_CNAM_INCONNU"));
    }

    // ---- test 40 (S4-20) : qualité figée ----

    @Test
    void la_qualite_est_figee_apres_confirmation_et_libre_apres_reouverture() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID id = pecCreee(kine, avec(pec(patientCnam(kine, "Amel"), "13", 1), "qualite", "ASSURE"));
        confirmer(kine, id).andExpect(status().isOk());
        kine.put(PEC + "/" + id, modif(kine, id, "qualite", "CONJOINT")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PEC_FIGEE"))
                .andExpect(jsonPath("$.champsManquants[0]").value("qualite"));
        rouvrir(kine, id).andExpect(status().isOk());
        kine.put(PEC + "/" + id, modif(kine, id, "qualite", "CONJOINT")).andExpect(status().isOk()).andExpect(jsonPath("$.qualite").value("CONJOINT"));
    }

    // ---- test 19 (S4-17) : DEPOSEE et REMBOURSEE ne se posent pas par l'API ----

    @Test
    void put_avec_statut_cycle_deposee_ne_change_pas_le_cycle() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID id = nouvelle(kine);
        kine.put(PEC + "/" + id, modif(kine, id, "statutCycle", "DEPOSEE", "referenceOrdonnance", "ORD-1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.statutCycle").value("BROUILLON"));
        assertThat(sql("select statut_cycle from prise_en_charge where id = ?", id)).isEqualTo("BROUILLON");
    }

    @Test
    void une_pec_deposee_en_sql_refuse_accord_modification_confirmation_et_reouverture() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID id = nouvelle(kine);
        proprietaire().update("update prise_en_charge set statut_cycle = 'DEPOSEE' where id = ?", id);
        accord(kine, id, "ACCORDEE", 8).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PEC_VERROUILLEE"));
        kine.put(PEC + "/" + id, modif(kine, id, "referenceOrdonnance", "X")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PEC_VERROUILLEE"));
        rouvrir(kine, id).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PEC_VERROUILLEE"));
        confirmer(kine, id).andExpect(status().isConflict());
        assertThat(sql("select statut_accord from prise_en_charge where id = ?", id)).isEqualTo("EN_ATTENTE");
    }

    @Test
    void la_lecture_d_une_pec_inconnue_404() throws Exception {
        lirePec(connecte(KINE_A), UUID.randomUUID()).andExpect(status().isNotFound());
    }
}
