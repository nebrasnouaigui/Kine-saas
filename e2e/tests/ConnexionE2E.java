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

/** S1 critère 1 (connexion valide), cas d'erreur de connexion, déconnexion, bandeau DONNÉES FICTIVES, cookies. */
class ConnexionE2E extends E2EBase {

    @Test
    @DisplayName("Critère 1 : identifiants valides, je suis connecté, une session à durée limitée est ouverte et LOGIN est dans le journal")
    void critere1_connexion_valide_session_limitee_et_LOGIN_journalise() {
        long avant = Db.compterAudit(Config.KINE_A, "LOGIN");

        ShellPage shell = new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO);

        // depuis S3 la page d'arrivée est l'agenda (accueilParDefautGuard) ; l'ancien écran d'accueil n'est plus affiché aux utilisateurs qui lisent l'agenda
        attente().until(d -> shell.chemin().startsWith("/agenda"));
        assertThat(shell.texte("agenda-titre")).isEqualTo("Agenda");
        assertThat(shell.nomUtilisateurCourant()).contains("Kiné");
        assertThat(shell.menuUtilisateursPresent()).isTrue();
        assertThat(shell.menuAuditPresent()).isTrue();
        attente().until(d -> Db.compterAudit(Config.KINE_A, "LOGIN") == avant + 1);

        // session à durée limitée : 30 minutes d'inactivité (spring.session.timeout) en base
        Cookie session = driver.manage().getCookieNamed("SESSION");
        assertThat(session).as("cookie SESSION posé dans le navigateur").isNotNull();
        assertThat(Db.dureeInactiviteSecondes(session.getValue())).isEqualTo(1800);
    }

    @Test
    @DisplayName("Critère 1 (erreur) : mauvais mot de passe, message d'échec affiché, pas de session, LOGIN_ECHEC journalisé")
    void critere1_erreur_mauvais_mot_de_passe() {
        long avant = Db.compterAudit(Config.KINE_A, "LOGIN_ECHEC");
        ConnexionPage page = new ConnexionPage(driver).ouvrir().soumettre(Config.KINE_A, "Mauvais-Mot-De-Passe-1");

        assertThat(page.messageErreur()).contains("Identifiants invalides");
        assertThat(page.chemin()).startsWith("/connexion");
        assertThat(driver.manage().getCookieNamed("SESSION")).isNull();
        attente().until(d -> Db.compterAudit(Config.KINE_A, "LOGIN_ECHEC") == avant + 1);
        // le compteur du kiné de démonstration est remis à zéro par une connexion valide (évite un verrou résiduel)
        new ApiClient().connecte(Config.KINE_A, Config.MDP_DEMO);
    }

    @Test
    @DisplayName("Critère 1 (erreur) : même message pour un e-mail inconnu et pour un mauvais mot de passe (UI et API)")
    void critere1_message_identique_email_inconnu_et_mauvais_mot_de_passe() {
        ConnexionPage page = new ConnexionPage(driver).ouvrir().soumettre("inconnu-fictif@example.test", "Mauvais-Mot-De-Passe-1");
        String messageInconnu = page.messageErreur();

        page.ouvrir().soumettre(Config.KINE_A, "Mauvais-Mot-De-Passe-1");
        String messageMauvaisMdp = page.messageErreur();
        assertThat(messageInconnu).isEqualTo(messageMauvaisMdp);

        ApiClient.Reponse inconnu = new ApiClient().login("inconnu-fictif@example.test", "Mauvais-Mot-De-Passe-1");
        ApiClient.Reponse mauvais = new ApiClient().login(Config.KINE_A, "Mauvais-Mot-De-Passe-1");
        assertThat(inconnu.statut()).isEqualTo(401);
        assertThat(mauvais.statut()).isEqualTo(401);
        assertThat(inconnu.corps()).as("corps de réponse identique (hors identifiant de requête)")
                .isEqualTo(mauvais.corps());
        new ApiClient().connecte(Config.KINE_A, Config.MDP_DEMO); // remet le compteur du kiné de démo à zéro
    }

    @Test
    @DisplayName("Bandeau DONNÉES FICTIVES visible sur la page de connexion")
    void bandeau_donnees_fictives_sur_la_page_de_connexion() {
        ConnexionPage page = new ConnexionPage(driver).ouvrir();
        assertThat(page.bandeauFictifAffiche()).isTrue();
        assertThat(page.bandeauFictifTexte()).isEqualTo("DONNÉES FICTIVES");
        assertThat(new ApiClient().get("/api/v1/config").json().path("donneesFictives").asBoolean()).isTrue();
    }

    @Test
    @DisplayName("Déconnexion : retour à la connexion, LOGOUT journalisé, l'ancienne session ne marche plus")
    void deconnexion_invalide_la_session_et_journalise_LOGOUT() {
        long avant = Db.compterAudit(Config.KINE_A, "LOGOUT");
        ShellPage shell = new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO);
        Cookie ancienne = driver.manage().getCookieNamed("SESSION");
        assertThat(ancienne).isNotNull();

        shell.deconnecter();

        attente().until(d -> Db.compterAudit(Config.KINE_A, "LOGOUT") == avant + 1);
        assertThat(Db.compterSessions(ancienne.getValue())).as("session supprimée en base").isZero();
        ApiClient rejoue = new ApiClient();
        rejoue.poserCookie("SESSION", ancienne.getValue());
        assertThat(rejoue.get("/api/v1/auth/me").statut()).as("rejeu de l'ancien cookie").isEqualTo(401);
        // le bouton Précédent ne doit pas redonner accès à une page protégée
        driver.navigate().back();
        driver.get(Config.FRONT + "/utilisateurs");
        attente().until(d -> new ShellPage(d).chemin().startsWith("/connexion"));
    }

    @Test
    @DisplayName("Cookies réels : SESSION HttpOnly+Secure+SameSite=Strict ; XSRF-TOKEN Secure+SameSite=Strict, lisible par le front")
    void cookies_session_et_xsrf_attributs_reels() {
        // 1. Tels que servis par Tomcat (direct) et par le proxy du front : en-têtes Set-Cookie bruts
        for (String base : new String[] {Config.BACK, Config.FRONT_API}) {
            ApiClient api = new ApiClient(base);
            ApiClient.Reponse config = api.get("/api/v1/config");
            String xsrf = config.setCookies().stream().filter(c -> c.startsWith("XSRF-TOKEN=")).findFirst().orElseThrow();
            assertThat(xsrf).as("Set-Cookie XSRF sur " + base).contains("Secure").contains("SameSite=Strict").contains("Path=/")
                    .doesNotContain("HttpOnly");
            ApiClient.Reponse login = api.loginSansDemarrage(Config.KINE_A, Config.MDP_DEMO);
            assertThat(login.statut()).isEqualTo(200);
            String session = login.setCookies().stream().filter(c -> c.startsWith("SESSION=")).findFirst().orElseThrow();
            assertThat(session).as("Set-Cookie SESSION sur " + base).contains("HttpOnly").contains("Secure").contains("SameSite=Strict")
                    .contains("Path=/");
        }
        // 2. Côté navigateur : le cookie de session n'est pas lisible en JavaScript, le jeton CSRF l'est
        new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO);
        Cookie session = driver.manage().getCookieNamed("SESSION");
        Cookie xsrf = driver.manage().getCookieNamed("XSRF-TOKEN");
        assertThat(session).isNotNull();
        assertThat(session.isHttpOnly()).isTrue();
        assertThat(session.isSecure()).isTrue();
        assertThat(session.getSameSite()).isEqualTo("Strict");
        assertThat(xsrf).isNotNull();
        assertThat(xsrf.isHttpOnly()).isFalse();
        assertThat(xsrf.isSecure()).isTrue();
        assertThat(xsrf.getSameSite()).isEqualTo("Strict");
        String documentCookie = (String) ((org.openqa.selenium.JavascriptExecutor) driver).executeScript("return document.cookie");
        assertThat(documentCookie).doesNotContain("SESSION=").contains("XSRF-TOKEN=");
        new ApiClient().connecte(Config.KINE_A, Config.MDP_DEMO);
    }

    @Test
    @DisplayName("En-têtes de sécurité servis par le back (CSP, X-Frame-Options, nosniff, Referrer-Policy)")
    void entetes_de_securite() {
        ApiClient.Reponse r = new ApiClient(Config.BACK).get("/api/v1/config");
        assertThat(r.entete("Content-Security-Policy")).contains("default-src 'self'").contains("frame-ancestors 'none'");
        assertThat(r.entete("X-Frame-Options")).isEqualToIgnoringCase("DENY");
        assertThat(r.entete("X-Content-Type-Options")).isEqualToIgnoringCase("nosniff");
        assertThat(r.entete("Referrer-Policy")).isEqualToIgnoringCase("no-referrer");
        assertThat(Map.of("cache", r.entete("Cache-Control"))).containsEntry("cache", "no-store");
    }
}
