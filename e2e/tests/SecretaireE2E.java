package tests;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.Cookie;
import org.openqa.selenium.WebDriver;
import pages.AccesRefusePage;
import pages.ChangerMotDePassePage;
import pages.ConnexionPage;
import pages.ShellPage;
import pages.UtilisateursPage;
import support.ApiClient;
import support.Config;
import support.Db;
import support.E2EBase;
import support.Fixtures;

/** S1 critère 3 (création de secrétaire, droits limités), mot de passe temporaire, désactivation, e-mail déjà utilisé. */
class SecretaireE2E extends E2EBase {

    @Test
    @DisplayName("Critère 3 : le kiné crée une SECRETAIRE, elle peut se connecter et ne voit ni l'écran utilisateurs ni le journal")
    void critere3_creation_secretaire_connexion_et_menus_absents() {
        String email = Fixtures.emailUnique("secretaire-ui");
        ShellPage kine = new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO);
        UtilisateursPage users = kine.ouvrirUtilisateurs();
        users.creerSecretaire("Fictive", "Ui", email, Config.MDP_TEMPORAIRE);
        assertThat(users.statut(email)).contains("Actif");
        attente().until(d -> Db.compterAudit(Config.KINE_A, "CREATE_UTILISATEUR") >= 1);
        kine.deconnecter();

        // première connexion de la secrétaire : mot de passe temporaire, changement forcé (redirection)
        ConnexionPage connexion = new ConnexionPage(driver);
        connexion.soumettre(email, Config.MDP_TEMPORAIRE);
        attente().until(d -> connexion.chemin().startsWith("/changer-mot-de-passe"));
        ChangerMotDePassePage changer = new ChangerMotDePassePage(driver).attendreAffichee();
        assertThat(changer.messageObligatoireAffiche()).isTrue();
        // tant que le mot de passe n'est pas changé, aucun menu
        assertThat(new ShellPage(driver).attendreCharge().menuUtilisateursPresent()).isFalse();
        ShellPage secretaire = changer.changer(Config.MDP_TEMPORAIRE, Config.MDP_SECRETAIRE_FINAL);

        assertThat(secretaire.menuUtilisateursPresent()).as("menu Utilisateurs").isFalse();
        assertThat(secretaire.menuAuditPresent()).as("menu Journal d'accès").isFalse();

        // accès direct par URL : refusé par la garde ; depuis S-UI-3a (U3a.7) la page « Accès réservé » est affichée (plus de retour silencieux à l'agenda)
        secretaire.ouvrirUrl("/utilisateurs");
        AccesRefusePage refuse = new AccesRefusePage(driver).attendreAffichee();
        assertThat(refuse.titre()).isEqualTo("Cette partie est réservée au kiné");
        assertThat(refuse.lienAgendaPresent()).isTrue();
        secretaire.ouvrirUrl("/audit");
        new AccesRefusePage(driver).attendreAffichee();
        assertThat(new ShellPage(driver).attendreCharge().menuAuditPresent()).isFalse();
    }

    @Test
    @DisplayName("Critère 3 (API) : la secrétaire reçoit 403 ACCES_REFUSE sur /utilisateurs et /audit-logs ; 403 MOT_DE_PASSE_A_CHANGER avant changement")
    void critere3_api_403_pour_la_secretaire_et_mot_de_passe_a_changer() {
        Fixtures.Secretaire s = Fixtures.creerSecretaire(Fixtures.kineA());
        ApiClient api = new ApiClient().connecte(s.email(), s.mdp());

        // mot de passe temporaire : tout est bloqué sauf /auth/me, /auth/mot-de-passe, /auth/logout
        ApiClient.Reponse bloque = api.get("/api/v1/utilisateurs");
        assertThat(bloque.statut()).isEqualTo(403);
        assertThat(bloque.code()).isEqualTo("MOT_DE_PASSE_A_CHANGER");
        assertThat(api.get("/api/v1/audit-logs").code()).isEqualTo("MOT_DE_PASSE_A_CHANGER");
        ApiClient.Reponse moi = api.get("/api/v1/auth/me");
        assertThat(moi.statut()).isEqualTo(200);
        assertThat(moi.json().path("doitChangerMotDePasse").asBoolean()).isTrue();
        assertThat(moi.json().path("role").asText()).isEqualTo("SECRETAIRE");

        // refus d'un nouveau mot de passe trop court, puis changement valide
        ApiClient.Reponse court = api.ecrire("PUT", "/api/v1/auth/mot-de-passe", Map.of("ancien", s.mdp(), "nouveau", "court"));
        assertThat(court.statut()).isEqualTo(400);
        assertThat(api.ecrire("PUT", "/api/v1/auth/mot-de-passe", Map.of("ancien", s.mdp(), "nouveau", Config.MDP_SECRETAIRE_FINAL))
                .statut()).isEqualTo(204);

        // après changement : droits limités de la secrétaire
        ApiClient.Reponse users = api.get("/api/v1/utilisateurs");
        assertThat(users.statut()).isEqualTo(403);
        assertThat(users.code()).isEqualTo("ACCES_REFUSE");
        ApiClient.Reponse audit = api.get("/api/v1/audit-logs");
        assertThat(audit.statut()).isEqualTo(403);
        assertThat(audit.code()).isEqualTo("ACCES_REFUSE");
        assertThat(api.ecrire("POST", "/api/v1/utilisateurs", Map.of("email", Fixtures.emailUnique("x"), "nom", "X", "role", "SECRETAIRE",
                "motDePasseTemporaire", Config.MDP_TEMPORAIRE)).statut()).isEqualTo(403);
        assertThat(api.get("/api/v1/auth/me").json().path("permissions").toString()).doesNotContain("UTILISATEUR_GERER", "AUDIT_LIRE");
    }

    @Test
    @DisplayName("Désactivation : la session ouverte de la secrétaire est invalidée immédiatement et elle ne peut plus se connecter")
    void desactivation_invalide_la_session_de_la_secretaire() {
        ApiClient kineApi = Fixtures.kineA();
        Fixtures.Secretaire s = Fixtures.creerSecretaireActive(kineApi);

        // la secrétaire est connectée dans un second navigateur
        WebDriver autre = nouveauNavigateur();
        new ConnexionPage(autre).ouvrir().seConnecter(s.email(), s.mdp());
        assertThat(new ApiClient().login(s.email(), s.mdp()).statut()).isEqualTo(200);

        // le kiné la désactive dans l'écran Utilisateurs
        UtilisateursPage users = new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO).ouvrirUtilisateurs();
        users.attendreLigne(s.email());
        users.basculerActivation(s.email());
        users.attendreStatutContient(s.email(), "Désactivé");

        // son navigateur : la session ne marche plus, retour à la connexion
        autre.navigate().refresh();
        attente(autre).until(d -> new ShellPage(d).chemin().startsWith("/connexion"));
        ApiClient.Reponse apresDesactivation = new ApiClient().login(s.email(), s.mdp());
        assertThat(apresDesactivation.statut()).isEqualTo(401);

        // réactivation : elle peut se reconnecter
        users.basculerActivation(s.email());
        users.attendreStatutContient(s.email(), "Actif");
        assertThat(new ApiClient().login(s.email(), s.mdp()).statut()).isEqualTo(200);
    }

    @Test
    @DisplayName("Désactivation (API) : la session existante répond 401 à l'appel suivant")
    void desactivation_api_session_existante_401() {
        ApiClient kine = Fixtures.kineA();
        Fixtures.Secretaire s = Fixtures.creerSecretaireActive(kine);
        ApiClient secretaire = new ApiClient().connecte(s.email(), s.mdp());
        assertThat(secretaire.get("/api/v1/auth/me").statut()).isEqualTo(200);

        ApiClient.Reponse r = kine.ecrire("PATCH", "/api/v1/utilisateurs/" + s.id(), Map.of("actif", false));
        assertThat(r.statut()).isEqualTo(200);

        assertThat(secretaire.get("/api/v1/auth/me").statut()).isEqualTo(401);
    }

    @Test
    @DisplayName("Erreur de création : e-mail déjà utilisé, message affiché et boîte de dialogue conservée")
    void erreur_creation_email_deja_utilise() {
        UtilisateursPage users = new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO).ouvrirUtilisateurs();
        users.soumettreCreation("Doublon", "Fictif", Config.SECRETAIRE_A, Config.MDP_TEMPORAIRE);
        attente().until(d -> users.emailDejaUtiliseAffiche());
        assertThat(users.dialogueOuvert()).isTrue();
        assertThat(users.emails().stream().filter(Config.SECRETAIRE_A::equals).count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Sécurité : un nom contenant du HTML est affiché comme du texte (pas d'injection dans l'écran Utilisateurs)")
    void nom_avec_html_affiche_comme_texte() {
        String email = Fixtures.emailUnique("xss");
        UtilisateursPage users = new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO).ouvrirUtilisateurs();
        users.creerSecretaire("<img src=x onerror=document.title='pwned'>", "Test", email, Config.MDP_TEMPORAIRE);
        assertThat(driver.getTitle()).doesNotContain("pwned");
        assertThat(driver.findElements(org.openqa.selenium.By.cssSelector("img[src='x']"))).isEmpty();
        assertThat(users.ligneAffichee(email)).isTrue();
    }

    @Test
    @DisplayName("Erreur de création : mot de passe temporaire trop court refusé par l'API (400, champ en erreur)")
    void erreur_creation_mot_de_passe_trop_court_api() {
        ApiClient kine = Fixtures.kineA();
        ApiClient.Reponse r = kine.ecrire("POST", "/api/v1/utilisateurs", Map.of("email", Fixtures.emailUnique("court"), "nom", "Court",
                "role", "SECRETAIRE", "motDePasseTemporaire", "court"));
        assertThat(r.statut()).isEqualTo(400);
        assertThat(r.code()).isEqualTo("VALIDATION_ERROR");
    }

    @Test
    @DisplayName("Le cookie de session est conservé après le changement de mot de passe (session courante mise à jour)")
    void mot_de_passe_change_la_session_continue() {
        Fixtures.Secretaire s = Fixtures.creerSecretaire(Fixtures.kineA());
        ConnexionPage connexion = new ConnexionPage(driver).ouvrir();
        connexion.soumettre(s.email(), s.mdp());
        attente().until(d -> connexion.chemin().startsWith("/changer-mot-de-passe"));
        Cookie avant = driver.manage().getCookieNamed("SESSION");
        new ChangerMotDePassePage(driver).attendreAffichee().changer(s.mdp(), Config.MDP_SECRETAIRE_FINAL);
        assertThat(driver.manage().getCookieNamed("SESSION")).isNotNull();
        assertThat(avant).isNotNull();
        assertThat(new ApiClient().login(s.email(), Config.MDP_SECRETAIRE_FINAL).statut()).isEqualTo(200);
        assertThat(new ApiClient().login(s.email(), s.mdp()).statut()).as("ancien mot de passe temporaire").isEqualTo(401);
    }
}
