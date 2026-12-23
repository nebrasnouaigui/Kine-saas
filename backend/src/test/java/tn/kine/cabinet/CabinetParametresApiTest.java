package tn.kine.cabinet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tn.kine.support.AbstractApiTest;
import tn.kine.support.ClientHttp;

/** Test 17 du plan S3 : GET et PATCH /cabinet/parametres (durée par défaut), permissions, audit et isolation des cabinets. */
class CabinetParametresApiTest extends AbstractApiTest {

    private static final String URL = "/api/v1/cabinet/parametres";

    private String detail(java.util.UUID cabinetId, String champ, String cle) {
        return proprietaire().queryForObject("select details->?->>? from audit_log where cabinet_id = ? and action = 'UPDATE_CABINET_PARAMETRES'",
                String.class, champ, cle, cabinetId);
    }

    @Test
    void la_secretaire_lit_la_duree_et_le_fuseau_de_son_cabinet() throws Exception {
        connecte("secretaire.a@a.example.test").get(URL).andExpect(status().isOk())
                .andExpect(jsonPath("$.fuseau").value("Africa/Tunis"))
                .andExpect(jsonPath("$.dureeSeanceDefautMinutes").value(30));
    }

    @Test
    void la_secretaire_ne_peut_pas_modifier_les_parametres() throws Exception {
        connecte("secretaire.a@a.example.test").patch(URL, Map.of("dureeSeanceDefautMinutes", 45))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
        connecte("kine.a@a.example.test").get(URL).andExpect(jsonPath("$.dureeSeanceDefautMinutes").value(30));
        assertThat(compterAudit(cabinetA.id(), "UPDATE_CABINET_PARAMETRES")).isZero();
    }

    @Test
    void le_kine_modifie_la_duree_et_l_ancienne_et_la_nouvelle_valeur_sont_auditees() throws Exception {
        ClientHttp kine = connecte("kine.a@a.example.test");
        kine.patch(URL, Map.of("dureeSeanceDefautMinutes", 45)).andExpect(status().isOk())
                .andExpect(jsonPath("$.dureeSeanceDefautMinutes").value(45)).andExpect(jsonPath("$.fuseau").value("Africa/Tunis"));
        kine.get(URL).andExpect(jsonPath("$.dureeSeanceDefautMinutes").value(45));
        assertThat(compterAudit(cabinetA.id(), "UPDATE_CABINET_PARAMETRES")).isEqualTo(1);
        assertThat(detail(cabinetA.id(), "dureeSeanceDefautMinutes", "ancien")).isEqualTo("30");
        assertThat(detail(cabinetA.id(), "dureeSeanceDefautMinutes", "nouveau")).isEqualTo("45");
        assertThat(proprietaire().queryForObject("select ressource_type from audit_log where action = 'UPDATE_CABINET_PARAMETRES'", String.class))
                .isEqualTo("CABINET");
    }

    @Test
    void corps_vide_ou_meme_valeur_ne_change_rien_et_n_ecrit_pas_d_audit() throws Exception {
        ClientHttp kine = connecte("kine.a@a.example.test");
        kine.patch(URL, Map.of()).andExpect(status().isOk()).andExpect(jsonPath("$.dureeSeanceDefautMinutes").value(30));
        kine.patch(URL, Map.of("dureeSeanceDefautMinutes", 30)).andExpect(status().isOk());
        assertThat(compterAudit(cabinetA.id(), "UPDATE_CABINET_PARAMETRES")).isZero();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -10, 4, 481})
    void duree_par_defaut_hors_bornes_400_OUT_OF_RANGE_sur_le_champ(int minutes) throws Exception {
        connecte("kine.a@a.example.test").patch(URL, Map.of("dureeSeanceDefautMinutes", minutes)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors.length()").value(1))
                .andExpect(jsonPath("$.errors[0].field").value("dureeSeanceDefautMinutes"))
                .andExpect(jsonPath("$.errors[0].code").value("OUT_OF_RANGE"));
        assertThat(compterAudit(cabinetA.id(), "UPDATE_CABINET_PARAMETRES")).isZero();
    }

    @Test
    void bornes_5_et_480_acceptees() throws Exception {
        ClientHttp kine = connecte("kine.a@a.example.test");
        kine.patch(URL, Map.of("dureeSeanceDefautMinutes", 5)).andExpect(status().isOk());
        kine.patch(URL, Map.of("dureeSeanceDefautMinutes", 480)).andExpect(status().isOk());
    }

    @Test
    void sans_session_401() throws Exception {
        ClientHttp anonyme = client();
        anonyme.get(URL).andExpect(status().isUnauthorized()); // pose aussi le cookie CSRF, comme le navigateur
        anonyme.patch(URL, Map.of("dureeSeanceDefautMinutes", 45)).andExpect(status().isUnauthorized());
    }

    @Test
    void modifier_la_duree_du_cabinet_A_ne_change_pas_celle_du_cabinet_B() throws Exception {
        connecte("kine.a@a.example.test").patch(URL, Map.of("dureeSeanceDefautMinutes", 50)).andExpect(status().isOk());
        connecte("kine.b@b.example.test").get(URL).andExpect(jsonPath("$.dureeSeanceDefautMinutes").value(30));
        connecte("secretaire.b@b.example.test").get(URL).andExpect(jsonPath("$.dureeSeanceDefautMinutes").value(30));
        assertThat(compterAudit(cabinetB.id(), "UPDATE_CABINET_PARAMETRES")).isZero();
    }
}
