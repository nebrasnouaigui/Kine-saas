package tn.kine.commun.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import tn.kine.commun.config.ConfigController.ConfigPublique;
import tn.kine.commun.config.ConfigController.Environnement;
import tn.kine.support.AbstractApiTest;
import tn.kine.utilisateur.domain.Role;

class ConfigApiTest extends AbstractApiTest {

    @Test
    void prod_donne_donnees_reelles_les_autres_environnements_donnees_fictives() {
        assertThat(ConfigController.calculer("prod", false)).isEqualTo(new ConfigPublique(Environnement.PROD, false));
        assertThat(ConfigController.calculer("PROD", false)).isEqualTo(new ConfigPublique(Environnement.PROD, false));
        assertThat(ConfigController.calculer("demo", false)).isEqualTo(new ConfigPublique(Environnement.DEMO, true));
        assertThat(ConfigController.calculer("dev", true)).isEqualTo(new ConfigPublique(Environnement.DEMO, true));
        assertThat(ConfigController.calculer("dev", false)).isEqualTo(new ConfigPublique(Environnement.DEV, true));
        assertThat(ConfigController.calculer("test", false)).isEqualTo(new ConfigPublique(Environnement.DEV, true));
        assertThat(ConfigController.calculer("inconnu", false).donneesFictives()).isTrue();
        assertThat(ConfigController.calculer("", false).donneesFictives()).isTrue();
    }

    @Test
    void get_config_est_public_no_store_et_ne_renvoie_que_environnement_et_donneesFictives() throws Exception {
        client().get("/api/v1/config").andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.environnement").value("DEV"))
                .andExpect(jsonPath("$.donneesFictives").value(true))
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void get_config_reste_accessible_avec_mot_de_passe_temporaire() throws Exception {
        utilisateurs.creerPourAdministration(cabinetA.id(), Role.SECRETAIRE, "temp.a@a.example.test", "Temp", "A", MDP, true);
        var c = client();
        c.login("temp.a@a.example.test", MDP).andExpect(status().isOk());
        c.get("/api/v1/config").andExpect(status().isOk());
        c.get("/api/v1/utilisateurs").andExpect(status().isForbidden());
    }
}
