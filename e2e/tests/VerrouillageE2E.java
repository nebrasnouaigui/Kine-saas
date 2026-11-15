package tests;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.ConnexionPage;
import pages.ShellPage;
import pages.UtilisateursPage;
import support.ApiClient;
import support.Config;
import support.Db;
import support.E2EBase;
import support.Fixtures;

/** S1 critère 2 : verrouillage après 5 échecs, chaque échec journalisé. Compte dédié créé pour le test. */
class VerrouillageE2E extends E2EBase {

    @Test
    @DisplayName("Critère 2 : 5 mauvais mots de passe, compte temporairement verrouillé et chaque échec est journalisé")
    void critere2_cinq_echecs_verrouillent_le_compte_et_chaque_echec_est_journalise() {
        ApiClient kine = Fixtures.kineA();
        Fixtures.Secretaire s = Fixtures.creerSecretaireActive(kine);
        ConnexionPage page = new ConnexionPage(driver).ouvrir();

        for (int i = 1; i <= 5; i++) {
            page.soumettre(s.email(), "Mauvais-Mot-De-Passe-" + i);
            final long attendu = i;
            attente().until(d -> Db.compterAudit(s.email(), "LOGIN_ECHEC") == attendu);
            assertThat(page.messageErreur()).contains("Identifiants invalides");
        }

        assertThat(Db.compterAudit(s.email(), "LOGIN_ECHEC")).isEqualTo(5);
        assertThat(Db.compterAudit(s.email(), "COMPTE_VERROUILLE")).isEqualTo(1);
        // le verrou est temporaire (environ 15 minutes) : visible côté API du kiné
        var verrou = Fixtures.kineA().get("/api/v1/utilisateurs").json();
        java.time.Instant jusqua = null;
        for (var n : verrou) if (s.email().equals(n.path("email").asText())) jusqua = java.time.Instant.parse(n.path("verrouilleJusqua").asText());
        assertThat(jusqua).as("verrouilleJusqua renseigné").isNotNull();
        assertThat(java.time.Duration.between(java.time.Instant.now(), jusqua)).isBetween(java.time.Duration.ofMinutes(10), java.time.Duration.ofMinutes(16));

        // 6e tentative avec le BON mot de passe : refusée, même message que pour un mauvais mot de passe (pas d'indice)
        String messageEchec = page.messageErreur();
        page.soumettre(s.email(), s.mdp());
        attente().until(d -> Db.compterAudit(s.email(), "LOGIN_ECHEC") == 6);
        assertThat(page.chemin()).startsWith("/connexion");
        assertThat(page.messageErreur()).isEqualTo(messageEchec);
        assertThat(driver.manage().getCookieNamed("SESSION")).isNull();
        ApiClient.Reponse api = new ApiClient().login(s.email(), s.mdp());
        assertThat(api.statut()).isEqualTo(401);
    }

    @Test
    @DisplayName("Critère 2 (suite) : le kiné voit le compte verrouillé, le déverrouille, et la secrétaire peut se reconnecter")
    void critere2_le_kine_deverrouille_le_compte() {
        ApiClient kineApi = Fixtures.kineA();
        Fixtures.Secretaire s = Fixtures.creerSecretaireActive(kineApi);
        ApiClient anonyme = new ApiClient();
        for (int i = 0; i < 5; i++) assertThat(anonyme.login(s.email(), "Mauvais-" + i + "-Mot-De-Passe").statut()).isEqualTo(401);

        ShellPage shell = new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO);
        UtilisateursPage users = shell.ouvrirUtilisateurs();
        users.attendreLigne(s.email());
        users.attendreStatutContient(s.email(), "verrouillé");
        assertThat(users.boutonDeverrouillerAffiche(s.email())).isTrue();

        users.deverrouiller(s.email());
        attente().until(d -> !users.boutonDeverrouillerAffiche(s.email()));

        assertThat(new ApiClient().login(s.email(), s.mdp()).statut()).isEqualTo(200);
    }
}
