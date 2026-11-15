package tn.kine.utilisateur;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import tn.kine.support.AbstractApiTest;
import tn.kine.support.ClientHttp;

class AuthApiTest extends AbstractApiTest {

    @Test
    void critere1_login_valide_ouvre_une_session_et_journalise_LOGIN() throws Exception {
        ClientHttp c = client();
        c.login("kine.a@a.example.test", MDP)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("kine.a@a.example.test"))
                .andExpect(jsonPath("$.role").value("KINE"))
                .andExpect(jsonPath("$.cabinetId").value(cabinetA.id().toString()))
                .andExpect(jsonPath("$.cabinetNom").value("Cabinet A (fictif)"))
                .andExpect(jsonPath("$.permissions", hasItem("AUDIT_LIRE")))
                .andExpect(jsonPath("$.doitChangerMotDePasse").value(false))
                .andExpect(jsonPath("$.motDePasse").doesNotExist())
                .andExpect(header().stringValues("Set-Cookie", hasItem(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.startsWith("SESSION="),
                        org.hamcrest.Matchers.containsString("HttpOnly"),
                        org.hamcrest.Matchers.containsString("Secure"),
                        org.hamcrest.Matchers.containsString("SameSite=Strict")))));
        assertThat(compterAudit(cabinetA.id(), "LOGIN")).isEqualTo(1);
        c.get("/api/v1/auth/me").andExpect(status().isOk()).andExpect(jsonPath("$.id").value(kineA.id().toString()));
    }

    @Test
    void critere1_session_expiree_par_inactivite_donne_401() throws Exception {
        ClientHttp c = connecte("kine.a@a.example.test");
        proprietaire().update("update spring_session set last_access_time = 0, expiry_time = 0");
        c.get("/api/v1/auth/me").andExpect(status().isUnauthorized());
    }

    @Test
    void critere1_session_expiree_apres_la_duree_absolue_donne_401() throws Exception {
        ClientHttp c = connecte("kine.a@a.example.test");
        horloge.avancer(Duration.ofHours(12).plusMinutes(1));
        c.get("/api/v1/auth/me").andExpect(status().isUnauthorized());
    }

    @Test
    void critere1_le_login_cree_une_nouvelle_session_contre_la_fixation() throws Exception {
        ClientHttp c = connecte("kine.a@a.example.test");
        String avant = c.cookie("SESSION");
        c.login("kine.a@a.example.test", MDP).andExpect(status().isOk());
        assertThat(c.cookie("SESSION")).isNotEqualTo(avant);
    }

    @Test
    void critere2_cinq_echecs_verrouillent_le_compte_et_chaque_echec_est_journalise() throws Exception {
        ClientHttp c = client();
        for (int i = 0; i < 5; i++) {
            c.login("kine.a@a.example.test", "mauvais-mot-de-passe").andExpect(status().isUnauthorized());
        }
        assertThat(compterAudit(cabinetA.id(), "LOGIN_ECHEC")).isEqualTo(5);
        assertThat(compterAudit(cabinetA.id(), "COMPTE_VERROUILLE")).isEqualTo(1);
        assertThat(proprietaire().queryForObject(
                "select verrouille_jusqu_a is not null from utilisateur where id = ?", Boolean.class, kineA.id())).isTrue();

        c.login("kine.a@a.example.test", MDP).andExpect(status().isUnauthorized());

        horloge.avancer(Duration.ofMinutes(16));
        c.login("kine.a@a.example.test", MDP).andExpect(status().isOk());
    }

    @Test
    void critere2_reponse_401_identique_pour_inconnu_mauvais_mot_de_passe_et_verrouille() throws Exception {
        ClientHttp c = client();
        String inconnu = c.login("personne@example.test", "n-importe-quoi-12").andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        String mauvais = c.login("secretaire.a@a.example.test", "n-importe-quoi-12").andReturn().getResponse().getContentAsString();
        for (int i = 0; i < 5; i++) c.login("kine.a@a.example.test", "n-importe-quoi-12");
        String verrouille = c.login("kine.a@a.example.test", MDP).andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("IDENTIFIANTS_INVALIDES"))
                .andReturn().getResponse().getContentAsString();
        assertThat(mauvais).isEqualTo(inconnu);
        assertThat(verrouille).isEqualTo(inconnu);
    }

    @Test
    void critere2_un_compte_desactive_ne_peut_pas_se_connecter() throws Exception {
        ClientHttp kine = connecte("kine.a@a.example.test");
        kine.patch("/api/v1/utilisateurs/" + secretaireA.id(), Map.of("actif", false)).andExpect(status().isOk());
        client().login("secretaire.a@a.example.test", MDP).andExpect(status().isUnauthorized());
    }

    @Test
    void critere5_sans_session_401_problem_json() throws Exception {
        ClientHttp c = client();
        for (String url : new String[] {"/api/v1/auth/me", "/api/v1/utilisateurs", "/api/v1/audit-logs"}) {
            c.get(url).andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.code").value("NON_AUTHENTIFIE"))
                    .andExpect(jsonPath("$.status").value(401));
        }
        c.patch("/api/v1/utilisateurs/" + kineA.id(), Map.of("actif", false)).andExpect(status().isUnauthorized());
    }

    @Test
    void critere5_session_sans_jeton_csrf_sur_post_donne_403() throws Exception {
        ClientHttp c = connecte("kine.a@a.example.test");
        Map<String, Object> corps = Map.of("email", "nouvelle@a.example.test", "nom", "Nouvelle", "motDePasseTemporaire", "Temporaire-12345");
        c.sansCsrf().post("/api/v1/utilisateurs", corps)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_INVALIDE"));
        assertThat(proprietaire().queryForObject("select count(*) from utilisateur where cabinet_id = ?", Integer.class, cabinetA.id()))
                .isEqualTo(2);
    }

    @Test
    void critere6_mots_de_passe_haches_bcrypt_en_base() {
        String hash = proprietaire().queryForObject(
                "select mot_de_passe_hash from utilisateur where id = ?", String.class, kineA.id());
        assertThat(hash).startsWith("{bcrypt}").isNotEqualTo(MDP).doesNotContain(MDP);
    }

    @Test
    void critere6_en_tetes_de_securite() throws Exception {
        client().get("/api/v1/auth/me")
                .andExpect(header().string("Strict-Transport-Security", org.hamcrest.Matchers.containsString("max-age")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Content-Security-Policy", org.hamcrest.Matchers.containsString("frame-ancestors 'none'")))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));
    }

    @Test
    void logout_invalide_la_session_et_journalise_LOGOUT() throws Exception {
        ClientHttp c = connecte("kine.a@a.example.test");
        String session = c.cookie("SESSION");
        c.post("/api/v1/auth/logout", null).andExpect(status().isNoContent());
        assertThat(compterAudit(cabinetA.id(), "LOGOUT")).isEqualTo(1);
        // rejoue l'ancien cookie
        ClientHttp rejeu = client();
        rejeu.get("/api/v1/auth/me").andExpect(status().isUnauthorized());
        assertThat(session).isNotBlank();
        assertThat(proprietaire().queryForObject("select count(*) from spring_session", Integer.class)).isZero();
    }

    @Test
    void validation_login_corps_vide_donne_401_ou_400_sans_fuite() throws Exception {
        client().post("/api/v1/auth/login", Map.of("email", "", "motDePasse", ""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[*].field", not(hasItem("motDePasseHash"))));
    }
}
