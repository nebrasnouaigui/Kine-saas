package tn.kine.rendezvous;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.ClientHttp;

/**
 * Isolation entre cabinets de l'agenda (plan S3 test 10), dans les deux sens et pour la secrétaire ET le kiné de l'intrus. La réponse à un
 * rendez-vous d'un autre cabinet est IDENTIQUE à celle d'un identifiant inexistant. Données FICTIVES.
 */
class AgendaIsolationTest extends AgendaTestBase {

    private static String neutre(ResultActions r) throws Exception {
        return texte(r).replaceAll("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}", "<id>");
    }

    @ParameterizedTest
    @ValueSource(strings = {SECRETAIRE_B, KINE_B})
    void le_cabinet_B_ne_voit_aucun_rendez_vous_du_cabinet_A_et_ne_peut_ni_les_modifier_ni_changer_leur_statut(String intrus) throws Exception {
        ClientHttp a = connecte(SECRETAIRE_A);
        UUID rdv = rendezVousUnique(a, patient(a, "Amel"), "2026-12-07", "09:00", null);
        ClientHttp b = connecte(intrus);

        liste(b, "2026-12-01", "2026-12-31").andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        liste(b, "2026-12-01", "2026-12-31", "&praticienId=" + kineA.id()).andExpect(jsonPath("$", hasSize(0)));
        liste(a, "2026-12-01", "2026-12-31").andExpect(jsonPath("$", hasSize(1)));

        UUID inexistant = UUID.randomUUID();
        String attenduPatch = neutre(b.patch(RDV + "/" + inexistant, Map.of("dureeMinutes", 45, "version", 0)).andExpect(status().isNotFound()));
        String attenduStatut = neutre(b.put(RDV + "/" + inexistant + "/statut", Map.of("statut", "ANNULE", "version", 0)).andExpect(status().isNotFound()));
        assertThat(neutre(b.patch(RDV + "/" + rdv, Map.of("dureeMinutes", 45, "version", 0)).andExpect(status().isNotFound()))).isEqualTo(attenduPatch);
        assertThat(neutre(b.put(RDV + "/" + rdv + "/statut", Map.of("statut", "ANNULE", "version", 0)).andExpect(status().isNotFound()))).isEqualTo(attenduStatut);
        assertThat(sql("select statut from rendez_vous where id = ?", rdv)).isEqualTo("PLANIFIE");
        assertThat(compter("select count(*) from rendez_vous where id = ? and version = 0", rdv)).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {SECRETAIRE_A, KINE_A})
    void sens_inverse_le_cabinet_A_ne_touche_pas_au_rendez_vous_du_cabinet_B(String intrus) throws Exception {
        ClientHttp b = connecte(SECRETAIRE_B);
        UUID rdv = rendezVousUnique(b, patient(b, "Leila"), "2026-12-07", "09:00", null);
        ClientHttp a = connecte(intrus);
        liste(a, "2026-12-01", "2026-12-31").andExpect(jsonPath("$", hasSize(0)));
        a.patch(RDV + "/" + rdv, Map.of("dureeMinutes", 45, "version", 0)).andExpect(status().isNotFound());
        a.put(RDV + "/" + rdv + "/statut", Map.of("statut", "ANNULE", "version", 0)).andExpect(status().isNotFound());
        assertThat(sql("select statut from rendez_vous where id = ?", rdv)).isEqualTo("PLANIFIE");
    }

    @ParameterizedTest
    @ValueSource(strings = {SECRETAIRE_B, KINE_B})
    void creer_une_serie_avec_le_patient_d_un_autre_cabinet_donne_404_et_rien_n_est_cree(String intrus) throws Exception {
        ClientHttp a = connecte(SECRETAIRE_A);
        UUID patientA = patient(a, "Amel");
        ClientHttp b = connecte(intrus);
        b.post(SERIES, serie(patientA, 3, LUN_MER_VEN, "09:00", "2026-12-07")).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE"));
        b.post(SERIES + "/simulation", serie(patientA, 3, LUN_MER_VEN, "09:00", "2026-12-07")).andExpect(status().isNotFound());
        assertThat(nombreSeries()).isZero();
        assertThat(nombreRendezVous()).isZero();
    }

    @Test
    void les_memes_heures_dans_A_et_B_ne_sont_jamais_en_conflit() throws Exception {
        ClientHttp a = connecte(SECRETAIRE_A);
        ClientHttp b = connecte(SECRETAIRE_B);
        serieCreee(a, serie(patient(a, "Amel"), 5, LUN_MER_VEN, "09:00", "2026-12-07"));
        serieCreee(b, serie(patient(b, "Leila"), 5, LUN_MER_VEN, "09:00", "2026-12-07"));
        assertThat(compter("select count(*) from rendez_vous where cabinet_id = ?", cabinetA.id())).isEqualTo(5);
        assertThat(compter("select count(*) from rendez_vous where cabinet_id = ?", cabinetB.id())).isEqualTo(5);
        liste(a, "2026-12-07", "2026-12-31").andExpect(jsonPath("$", hasSize(5)));
        liste(b, "2026-12-07", "2026-12-31").andExpect(jsonPath("$", hasSize(5))).andExpect(jsonPath("$[0].praticien.id").value(kineB.id().toString()));
    }

    @Test
    void le_praticien_d_un_autre_cabinet_est_refuse_a_la_creation_et_la_liste_des_praticiens_est_cloisonnee() throws Exception {
        ClientHttp a = connecte(SECRETAIRE_A);
        Map<String, Object> corps = serie(patient(a, "Amel"), 1, LUN_MER_VEN, "09:00", "2026-12-07");
        corps.put("praticienId", kineB.id().toString());
        a.post(SERIES, corps).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].code").value("PRATICIEN_INVALIDE"));
        a.get("/api/v1/praticiens").andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].id").value(kineA.id().toString()));
    }

    @Test
    void l_audit_de_chaque_cabinet_reste_dans_son_cabinet() throws Exception {
        ClientHttp a = connecte(SECRETAIRE_A);
        serieCreee(a, serie(patient(a, "Amel"), 2, LUN_MER_VEN, "09:00", "2026-12-07"));
        liste(a, "2026-12-07", "2026-12-31");
        assertThat(compterAudit(cabinetA.id(), "CREATE_SERIE")).isEqualTo(1);
        assertThat(compterAudit(cabinetA.id(), "LIST_RDV")).isEqualTo(1);
        assertThat(compterAudit(cabinetB.id(), "CREATE_SERIE")).isZero();
        assertThat(compterAudit(cabinetB.id(), "LIST_RDV")).isZero();
    }
}
