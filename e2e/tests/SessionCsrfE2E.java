package tests;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.Cookie;
import pages.ConnexionPage;
import pages.ShellPage;
import support.ApiClient;
import support.Config;
import support.Db;
import support.E2EBase;
import support.Fixtures;

/** S1 critère 5 (401 et redirection, session expirée) et intégration CSRF réelle front/back (risque n°1). */
class SessionCsrfE2E extends E2EBase {

    @Test
    @DisplayName("Critère 5 : sans session, l'API protégée répond 401 problem+json et l'écran redirige vers la connexion")
    void critere5_sans_session_401_et_redirection_vers_la_connexion() {
        ApiClient anonyme = new ApiClient().demarrer();
        for (String chemin : new String[] {"/api/v1/auth/me", "/api/v1/utilisateurs", "/api/v1/audit-logs"}) {
            ApiClient.Reponse r = anonyme.get(chemin);
            assertThat(r.statut()).as(chemin).isEqualTo(401);
            assertThat(r.entete("Content-Type")).contains("application/problem+json");
            assertThat(r.code()).isEqualTo("NON_AUTHENTIFIE");
        }
        for (String route : new String[] {"/", "/utilisateurs", "/audit"}) {
            ShellPage page = new ShellPage(driver);
            page.ouvrirUrl(route);
            page.attendreUrlContient("/connexion");
        }
    }

    @Test
    @DisplayName("Critère 5 : session expirée (inactivité), l'appel suivant reçoit 401 et l'écran redirige vers la connexion")
    void critere5_session_expiree_par_inactivite_redirige_vers_la_connexion() {
        ShellPage shell = new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO);
        Cookie session = driver.manage().getCookieNamed("SESSION");
        assertThat(session).isNotNull();

        Db.expirerInactivite(session.getValue());

        // l'utilisateur clique sur un menu : l'appel API échoue en 401, le front redirige
        shell.ouvrirUtilisateursSansAttente();
        shell.attendreUrlContient("/connexion");
        ConnexionPage connexion = new ConnexionPage(driver);
        connexion.attendreFormulaire();
        // et pas de retour arrière possible sur l'état connecté : un rechargement reste sur la connexion
        driver.navigate().refresh();
        connexion.attendreFormulaire();
        ApiClient rejoue = new ApiClient();
        rejoue.poserCookie("SESSION", session.getValue());
        assertThat(rejoue.get("/api/v1/auth/me").statut()).isEqualTo(401);
    }

    @Test
    @DisplayName("Critère 5 : session plus vieille que la durée absolue (12 h), même active, 401 et redirection")
    void critere5_duree_absolue_de_session_depassee() {
        ShellPage shell = new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO);
        Cookie session = driver.manage().getCookieNamed("SESSION");
        Db.vieillirCreation(session.getValue());
        shell.ouvrirUtilisateursSansAttente();
        shell.attendreUrlContient("/connexion");
    }

    @Test
    @DisplayName("CSRF réel : après /config puis /auth/me, une écriture avec le cookie XSRF-TOKEN et l'en-tête X-XSRF-TOKEN passe")
    void csrf_ecriture_avec_cookie_et_entete_passe() {
        ApiClient kine = new ApiClient().demarrer();
        assertThat(kine.cookie("XSRF-TOKEN")).as("cookie posé dès le premier GET anonyme").isNotBlank();
        assertThat(kine.loginSansDemarrage(Config.KINE_A, Config.MDP_DEMO).statut()).isEqualTo(200);
        assertThat(kine.cookie("XSRF-TOKEN")).isNotBlank();

        ApiClient.Reponse r = kine.ecrire("POST", "/api/v1/utilisateurs", Map.of("email", Fixtures.emailUnique("csrf-ok"), "nom", "Csrf",
                "role", "SECRETAIRE", "motDePasseTemporaire", Config.MDP_TEMPORAIRE));
        assertThat(r.statut()).isEqualTo(201);

        // idem pour le changement de mot de passe (écriture PUT)
        Fixtures.Secretaire s = Fixtures.creerSecretaire(kine);
        ApiClient sec = new ApiClient().connecte(s.email(), s.mdp());
        assertThat(sec.ecrire("PUT", "/api/v1/auth/mot-de-passe", Map.of("ancien", s.mdp(), "nouveau", Config.MDP_SECRETAIRE_FINAL))
                .statut()).isEqualTo(204);
    }

    @Test
    @DisplayName("CSRF réel : écriture sans en-tête, ou avec un mauvais jeton, refusée en 403 CSRF_INVALIDE ; le login est exempté")
    void csrf_ecriture_sans_entete_refusee_et_login_exempte() {
        ApiClient kine = Fixtures.kineA();
        Map<String, Object> corps = Map.of("email", Fixtures.emailUnique("csrf-ko"), "nom", "Csrf", "role", "SECRETAIRE",
                "motDePasseTemporaire", Config.MDP_TEMPORAIRE);

        ApiClient.Reponse sans = kine.ecrireSansCsrf("POST", "/api/v1/utilisateurs", corps);
        assertThat(sans.statut()).isEqualTo(403);
        assertThat(sans.code()).isEqualTo("CSRF_INVALIDE");
        ApiClient.Reponse faux = kine.ecrireAvecJeton("POST", "/api/v1/utilisateurs", corps, "jeton-invalide-fictif");
        assertThat(faux.statut()).isEqualTo(403);
        assertThat(faux.code()).isEqualTo("CSRF_INVALIDE");
        assertThat(kine.ecrireSansCsrf("POST", "/api/v1/auth/logout", null).statut()).as("logout sans CSRF").isEqualTo(403);
        assertThat(kine.get("/api/v1/auth/me").statut()).as("la session survit au refus CSRF").isEqualTo(200);

        // login exempté : ni cookie XSRF ni en-tête (aucun GET préalable)
        ApiClient neuf = new ApiClient();
        assertThat(neuf.cookie("XSRF-TOKEN")).isNull();
        assertThat(neuf.loginSansDemarrage(Config.KINE_A, Config.MDP_DEMO).statut()).isEqualTo(200);
    }

    @Test
    @DisplayName("CSRF réel dans le navigateur : le cookie XSRF-TOKEN existe avant la connexion et l'écriture par l'écran réussit")
    void csrf_navigateur_cookie_avant_connexion_et_ecriture_par_l_ecran() {
        new ConnexionPage(driver).ouvrir();
        assertThat(driver.manage().getCookieNamed("XSRF-TOKEN")).as("posé par GET /config au démarrage").isNotNull();
        String email = Fixtures.emailUnique("csrf-ui");
        new ConnexionPage(driver).seConnecter(Config.KINE_A, Config.MDP_DEMO).ouvrirUtilisateurs()
                .creerSecretaire("Csrf", "Ui", email, Config.MDP_TEMPORAIRE);
        assertThat(new ApiClient().login(email, Config.MDP_TEMPORAIRE).statut()).isEqualTo(200);
    }
}
