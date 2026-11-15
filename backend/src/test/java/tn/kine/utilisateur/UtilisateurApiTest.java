package tn.kine.utilisateur;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import org.junit.jupiter.api.Test;
import tn.kine.support.AbstractApiTest;
import tn.kine.support.ClientHttp;

class UtilisateurApiTest extends AbstractApiTest {

    static Map<String, Object> nouvelle(String email, String mdp) {
        return Map.of("email", email, "nom", "Nouvelle", "prenom", "Secretaire", "motDePasseTemporaire", mdp);
    }

    @Test
    void critere3_le_kine_cree_une_secretaire_qui_se_connecte_sans_acces_aux_ecrans_d_administration() throws Exception {
        ClientHttp kine = connecte("kine.a@a.example.test");
        kine.post("/api/v1/utilisateurs", nouvelle("nouvelle@a.example.test", "Temporaire-12345"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("SECRETAIRE"))
                .andExpect(jsonPath("$.actif").value(true))
                .andExpect(jsonPath("$.motDePasseTemporaire").doesNotExist());
        assertThat(compterAudit(cabinetA.id(), "CREATE_UTILISATEUR")).isEqualTo(1);

        ClientHttp sec = client();
        sec.login("nouvelle@a.example.test", "Temporaire-12345").andExpect(status().isOk())
                .andExpect(jsonPath("$.doitChangerMotDePasse").value(true))
                .andExpect(jsonPath("$.role").value("SECRETAIRE"));

        // tant que le mot de passe temporaire n'est pas changé : tout est refusé sauf me / mot-de-passe / logout
        sec.get("/api/v1/utilisateurs").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MOT_DE_PASSE_A_CHANGER"));
        sec.get("/api/v1/auth/me").andExpect(status().isOk());

        sec.put("/api/v1/auth/mot-de-passe", Map.of("ancien", "Temporaire-12345", "nouveau", "court"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        sec.put("/api/v1/auth/mot-de-passe", Map.of("ancien", "faux-ancien-mot-de-passe", "nouveau", "Nouveau-mdp-12345"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("ancien"));
        sec.put("/api/v1/auth/mot-de-passe", Map.of("ancien", "Temporaire-12345", "nouveau", "Temporaire-12345"))
                .andExpect(status().isBadRequest());
        sec.put("/api/v1/auth/mot-de-passe", Map.of("ancien", "Temporaire-12345", "nouveau", "nouvelle@a.example.test"))
                .andExpect(status().isBadRequest());
        sec.put("/api/v1/auth/mot-de-passe", Map.of("ancien", "Temporaire-12345", "nouveau", "Nouveau-mdp-12345"))
                .andExpect(status().isNoContent());
        sec.get("/api/v1/auth/me").andExpect(jsonPath("$.doitChangerMotDePasse").value(false));

        sec.get("/api/v1/utilisateurs").andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
        sec.get("/api/v1/audit-logs").andExpect(status().isForbidden());
        sec.post("/api/v1/utilisateurs", nouvelle("autre@a.example.test", "Temporaire-12345")).andExpect(status().isForbidden());

        client().login("nouvelle@a.example.test", "Temporaire-12345").andExpect(status().isUnauthorized());
        client().login("nouvelle@a.example.test", "Nouveau-mdp-12345").andExpect(status().isOk());
    }

    @Test
    void creation_validations_et_doublon() throws Exception {
        ClientHttp kine = connecte("kine.a@a.example.test");
        kine.post("/api/v1/utilisateurs", nouvelle("x@a.example.test", "court"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("motDePasseTemporaire"));
        kine.post("/api/v1/utilisateurs", nouvelle("pas-un-email", "Temporaire-12345")).andExpect(status().isBadRequest());
        kine.post("/api/v1/utilisateurs", Map.of("email", "k@a.example.test", "nom", "K", "role", "KINE",
                "motDePasseTemporaire", "Temporaire-12345")).andExpect(status().isBadRequest());
        // e-mail déjà utilisé, y compris par un autre cabinet, sans tenir compte de la casse
        kine.post("/api/v1/utilisateurs", nouvelle("KINE.B@b.example.test", "Temporaire-12345"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("EMAIL_DEJA_UTILISE"));
    }

    @Test
    void critere4_isolation_un_utilisateur_de_A_ne_voit_ni_ne_modifie_rien_de_B() throws Exception {
        ClientHttp kine = connecte("kine.a@a.example.test");
        kine.get("/api/v1/utilisateurs").andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].email", containsInAnyOrder("kine.a@a.example.test", "secretaire.a@a.example.test")));
        kine.patch("/api/v1/utilisateurs/" + kineB.id(), Map.of("actif", false))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE"));
        kine.patch("/api/v1/utilisateurs/" + secretaireB.id(), Map.of("deverrouiller", true)).andExpect(status().isNotFound());
        assertThat(proprietaire().queryForObject("select actif from utilisateur where id = ?", Boolean.class, kineB.id())).isTrue();
    }

    @Test
    void desactivation_invalide_la_session_existante_puis_reactivation() throws Exception {
        ClientHttp kine = connecte("kine.a@a.example.test");
        ClientHttp sec = connecte("secretaire.a@a.example.test");
        sec.get("/api/v1/auth/me").andExpect(status().isOk());

        kine.patch("/api/v1/utilisateurs/" + secretaireA.id(), Map.of("actif", false))
                .andExpect(status().isOk()).andExpect(jsonPath("$.actif").value(false));
        sec.get("/api/v1/auth/me").andExpect(status().isUnauthorized());
        assertThat(compterAudit(cabinetA.id(), "UPDATE_UTILISATEUR")).isEqualTo(1);

        kine.patch("/api/v1/utilisateurs/" + secretaireA.id(), Map.of("actif", true)).andExpect(status().isOk());
        client().login("secretaire.a@a.example.test", MDP).andExpect(status().isOk());
    }

    @Test
    void le_kine_ne_peut_pas_se_desactiver_lui_meme() throws Exception {
        ClientHttp kine = connecte("kine.a@a.example.test");
        kine.patch("/api/v1/utilisateurs/" + kineA.id(), Map.of("actif", false))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].code").value("AUTO_DESACTIVATION_INTERDITE"));
    }

    @Test
    void deverrouillage_par_le_kine() throws Exception {
        ClientHttp kine = connecte("kine.a@a.example.test");
        for (int i = 0; i < 5; i++) client().login("secretaire.a@a.example.test", "mauvais-mot-de-passe");
        client().login("secretaire.a@a.example.test", MDP).andExpect(status().isUnauthorized());
        kine.get("/api/v1/utilisateurs").andExpect(jsonPath("$[?(@.email=='secretaire.a@a.example.test')].verrouilleJusqua").isNotEmpty());

        kine.patch("/api/v1/utilisateurs/" + secretaireA.id(), Map.of("deverrouiller", true))
                .andExpect(status().isOk()).andExpect(jsonPath("$.verrouilleJusqua").isEmpty());
        client().login("secretaire.a@a.example.test", MDP).andExpect(status().isOk());
    }

    @Test
    void b2_cinq_anciens_faux_verrouillent_le_compte_revoquent_la_session_et_sont_audites() throws Exception {
        ClientHttp kine = connecte("kine.a@a.example.test");
        for (int i = 0; i < 5; i++) {
            kine.put("/api/v1/auth/mot-de-passe", Map.of("ancien", "faux-ancien-mdp-123", "nouveau", "Nouveau-mdp-12345"))
                    .andExpect(i < 4 ? status().isBadRequest() : status().is4xxClientError());
        }
        // le compteur et l'audit ont été commités malgré l'exception métier
        assertThat(compterAudit(cabinetA.id(), "LOGIN_ECHEC")).isEqualTo(5);
        assertThat(compterAudit(cabinetA.id(), "COMPTE_VERROUILLE")).isEqualTo(1);
        // la session est révoquée et le bon ancien mot de passe est refusé tant que le verrou dure
        kine.get("/api/v1/auth/me").andExpect(status().isUnauthorized());
        client().login("kine.a@a.example.test", MDP).andExpect(status().isUnauthorized());
    }
}
