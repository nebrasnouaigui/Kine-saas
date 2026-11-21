package tn.kine.referentiel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.AbstractApiTest;

/** Plan S4, test 28 : GET /referentiels/centres-cnam. 57 bureaux observés (V4_1) plus le bureau fictif 97 ajouté par la migration de test V9002. */
class ReferentielApiTest extends AbstractApiTest {

    private static final String URL = "/api/v1/referentiels/centres-cnam";

    private static String corps(ResultActions r) throws Exception {
        return r.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    }

    @Test
    void la_liste_est_triee_par_code_avec_les_quatre_champs_et_no_store() throws Exception {
        ResultActions r = connecte("kine.a@a.example.test").get(URL).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")));
        String json = corps(r);
        List<Map<String, Object>> liste = JsonPath.read(json, "$");
        assertThat(liste).hasSize(58); // 57 observés + 97 (V9002)
        List<String> codes = JsonPath.read(json, "$[*].code");
        assertThat(codes).isSorted().doesNotHaveDuplicates();
        assertThat(liste.get(0).keySet()).containsExactlyInAnyOrder("code", "nom", "codePostal", "actif");
        assertThat(liste).filteredOn(m -> "13".equals(m.get("code"))).singleElement().satisfies(m -> {
            assertThat(m.get("nom")).isEqualTo("Ben Arous");
            assertThat(m.get("codePostal")).isEqualTo("2013");
            assertThat(m.get("actif")).isEqualTo(true);
        });
        assertThat(json).doesNotContain("\"fax\"").doesNotContain("\"telephone\"").doesNotContain("\"cabinetId\""); // « Sfax » est un nom légitime
    }

    @Test
    void un_bureau_desactive_reste_dans_la_liste_avec_actif_faux() throws Exception {
        String json = corps(connecte("kine.a@a.example.test").get(URL).andExpect(status().isOk()));
        List<Boolean> actif = JsonPath.read(json, "$[?(@.code=='27')].actif");
        assertThat(actif).containsExactly(false);
    }

    @Test
    void meme_reponse_pour_les_cabinets_a_et_b_et_la_secretaire_lit_aussi() throws Exception {
        String a = corps(connecte("kine.a@a.example.test").get(URL).andExpect(status().isOk()));
        String b = corps(connecte("kine.b@b.example.test").get(URL).andExpect(status().isOk()));
        String sec = corps(connecte("secretaire.a@a.example.test").get(URL).andExpect(status().isOk()));
        assertThat(b).isEqualTo(a);
        assertThat(sec).isEqualTo(a);
    }

    @Test
    void la_lecture_n_ecrit_aucune_ligne_d_audit() throws Exception {
        var client = connecte("kine.a@a.example.test");
        int avant = compterToutAudit();
        client.get(URL).andExpect(status().isOk());
        assertThat(compterToutAudit()).isEqualTo(avant);
    }

    @Test
    void sans_session_401() throws Exception {
        client().get(URL).andExpect(status().isUnauthorized());
    }

    private int compterToutAudit() {
        Integer n = proprietaire().queryForObject("select count(*) from audit_log", Integer.class);
        return n == null ? 0 : n;
    }
}
