package tn.kine.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tn.kine.onboarding.OnboardingService;
import tn.kine.support.AbstractApiTest;
import tn.kine.utilisateur.service.PolitiqueMotDePasse;

class DemoEtOnboardingTest extends AbstractApiTest {

    @Autowired OnboardingService onboarding;
    @Autowired DemoDataLoader demo;

    @Test
    void le_profil_demo_refuse_de_demarrer_en_prod() {
        for (String v : new String[] {"prod", "PROD", " Prod ", "production", "", "inconnu"}) {
            assertThatThrownBy(() -> DemoDataLoader.verifierEnvironnement(v)).isInstanceOf(IllegalStateException.class);
        }
        DemoDataLoader.verifierEnvironnement("demo");
        DemoDataLoader.verifierEnvironnement("dev");
    }

    @Test
    void le_jeu_demo_est_fictif_et_idempotent() {
        demo.charger();
        demo.charger();
        assertThat(proprietaire().queryForList("select email from utilisateur where cabinet_id = (select id from cabinet where nom = 'Cabinet Démo (données fictives)')", String.class))
                .containsExactlyInAnyOrder("kine@example.test", "secretaire@example.test");
    }

    @Test
    void onboarding_cree_cabinet_et_premier_kine_avec_mot_de_passe_temporaire_a_changer() throws Exception {
        String mdp = onboarding.onboarder("Cabinet Pilote (fictif)", "Africa/Tunis", "pilote@example.test", "Pilote", "Kine");
        assertThat(PolitiqueMotDePasse.verifier(mdp, "pilote@example.test")).isEmpty();
        client().login("pilote@example.test", mdp)
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.role").value("KINE"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.doitChangerMotDePasse").value(true));
    }
}
