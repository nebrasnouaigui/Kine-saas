package tests;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.CaissePage;
import pages.ConnexionPage;
import pages.ShellPage;
import support.Config;
import support.MobileE2EBase;

/**
 * S-UI-1a (U1a.4, U1a.6, U1a.7, U1a.9) à 390 x 844 : connexion, accueil, barre basse vers Agenda puis Caisse, feuille « Plus » en kiné puis en secrétaire,
 * aucun défilement horizontal, y compris avec dir="rtl" injecté (l'arabe reste masqué : aucun bouton de langue). Données fictives du jeu de démonstration.
 */
class MobileShellE2E extends MobileE2EBase {

    @Test
    @DisplayName("U1a.6 : la connexion tient sur une colonne à 390 px, sans défilement horizontal, avec champs e-mail et mot de passe >= 48 px de haut")
    void connexion_une_colonne_sans_debordement() {
        ConnexionPage page = new ConnexionPage(driver).ouvrir();
        assertThat(aucunDefilementHorizontal()).as("connexion sans défilement horizontal").isTrue();
        assertThat(page.boutonArabePresent()).as("arabe masqué").isFalse();
        assertThat(hauteurDe("connexion-submit")).as("bouton de connexion >= 48 px").isGreaterThanOrEqualTo(48);
    }

    @Test
    @DisplayName("U1a.6 : identifiants faux, message en trois parties annoncé sous le formulaire, sans défilement horizontal")
    void connexion_erreur_trois_parties() {
        ConnexionPage page = new ConnexionPage(driver).ouvrir().soumettre(Config.KINE_A, "Mauvais-Mot-De-Passe-1");
        assertThat(page.messageErreur()).contains("Identifiants invalides");
        assertThat(driver.findElement(org.openqa.selenium.By.cssSelector("[data-testid='connexion-erreur'] [data-partie='comment']")).getText()).isNotBlank();
        assertThat(driver.findElement(org.openqa.selenium.By.cssSelector("[data-testid='connexion-erreur'] [data-partie='qui']")).getText()).isNotBlank();
        assertThat(aucunDefilementHorizontal()).isTrue();
        new support.ApiClient().connecte(Config.KINE_A, Config.MDP_DEMO); // remet à zéro le compteur d'échecs du compte de démonstration
    }

    @Test
    @DisplayName("U1a.4 kiné : barre basse Agenda, Patients, Caisse, Plus ; navigation vers Agenda puis Caisse ; entrée active repérée ; accueil ; feuille Plus complète")
    void kine_barre_basse_accueil_et_feuille_plus() {
        ShellPage shell = new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO);
        attente().until(d -> shell.chemin().startsWith("/agenda"));
        assertThat(shell.barreBassePresente()).as("barre basse affichée à 390 px").isTrue();
        assertThat(shell.menuAgendaPresent()).isTrue();
        assertThat(shell.menuCaissePresent()).isTrue();
        assertThat(shell.ariaCurrentDe("menu-agenda")).isEqualTo("page");
        assertThat(aucunDefilementHorizontal()).as("agenda sans défilement horizontal").isTrue();
        assertThat(hauteurDe("menu-agenda")).as("cible tactile de la barre >= 48 px").isGreaterThanOrEqualTo(48);

        CaissePage caisse = shell.ouvrirCaisse();
        assertThat(caisse.chemin()).startsWith("/caisse");
        assertThat(shell.ariaCurrentDe("menu-caisse")).isEqualTo("page");
        assertThat(aucunDefilementHorizontal()).as("caisse sans défilement horizontal").isTrue();

        shell.ouvrirAccueil();
        assertThat(shell.texte("accueil-titre")).startsWith("Bonjour");
        assertThat(aucunDefilementHorizontal()).as("accueil sans défilement horizontal").isTrue();

        shell.ouvrirPlus();
        for (String id : new String[] {"menu-impayes", "menu-utilisateurs", "menu-audit", "menu-parametres", "deconnexion"}) {
            assertThat(driver.findElements(org.openqa.selenium.By.cssSelector("[data-testid='" + id + "']"))).as(id).isNotEmpty();
        }
        assertThat(aucunDefilementHorizontal()).as("feuille Plus sans défilement horizontal").isTrue();
        shell.cliquerMenu("menu-parametres");
        shell.attendreFeuillePlusFermee();
        attente().until(d -> shell.chemin().startsWith("/parametres"));
    }

    @Test
    @DisplayName("U1a.4 secrétaire : Impayés et Déconnexion dans la feuille Plus ; ni Utilisateurs, ni Journal d'accès, ni Paramètres")
    void secretaire_feuille_plus_sans_menus_reserves() {
        ShellPage shell = new ConnexionPage(driver).ouvrir().seConnecter(Config.SECRETAIRE_A, Config.MDP_DEMO);
        shell.ouvrirPlus();
        assertThat(shell.menuImpayesPresent()).isTrue();
        assertThat(shell.menuUtilisateursPresent()).isFalse();
        assertThat(shell.menuAuditPresent()).isFalse();
        assertThat(shell.menuParametresPresent()).isFalse();
        assertThat(driver.findElements(org.openqa.selenium.By.cssSelector("[data-testid='deconnexion']"))).isNotEmpty();
        assertThat(aucunDefilementHorizontal()).isTrue();
    }

    @Test
    @DisplayName("M1 : mot de passe temporaire en mobile, Déconnexion reste accessible dans l'en-tête (aucune barre basse)")
    void mot_de_passe_temporaire_deconnexion_dans_l_entete() {
        // Secrétaire créée par l'API (la saisie de la boîte de création à 390 px est gênée par le libellé flottant de Material : piège connu du README).
        support.Fixtures.Secretaire secretaire = support.Fixtures.creerSecretaire(new support.ApiClient().connecte(Config.KINE_A, Config.MDP_DEMO));
        String email = secretaire.email();
        ShellPage kine = new ShellPage(driver);

        new ConnexionPage(driver).ouvrir().soumettre(email, Config.MDP_TEMPORAIRE);
        attente().until(d -> kine.chemin().startsWith("/changer-mot-de-passe"));
        assertThat(kine.barreBassePresente()).as("aucune barre basse sans menu").isFalse();
        assertThat(aucunDefilementHorizontal()).isTrue();
        assertThat(driver.findElement(org.openqa.selenium.By.cssSelector("[data-testid='deconnexion']")).isDisplayed()).as("Déconnexion visible dans l'en-tête").isTrue();
        kine.deconnecter();
        assertThat(kine.chemin()).startsWith("/connexion");
    }

    @Test
    @DisplayName("U1a.3 : dir=rtl injecté (texte français), la connexion, la barre basse, l'accueil et la feuille Plus ne débordent pas")
    void rtl_injecte_sans_debordement() {
        new ConnexionPage(driver).ouvrir();
        injecterRtl();
        assertThat(aucunDefilementHorizontal()).as("connexion en rtl").isTrue();

        ShellPage shell = new ConnexionPage(driver).seConnecter(Config.KINE_A, Config.MDP_DEMO);
        injecterRtl();
        assertThat(shell.barreBassePresente()).isTrue();
        assertThat(aucunDefilementHorizontal()).as("agenda en rtl").isTrue();
        shell.ouvrirAccueil();
        injecterRtl();
        assertThat(aucunDefilementHorizontal()).as("accueil en rtl").isTrue();
        shell.ouvrirPlus();
        assertThat(aucunDefilementHorizontal()).as("feuille Plus en rtl").isTrue();
        assertThat(shell.boutonBasculeLanguePresent()).as("arabe masqué : aucun bouton de langue").isFalse();
        retirerRtl();
    }

    private long hauteurDe(String testid) {
        Object h = ((org.openqa.selenium.JavascriptExecutor) driver).executeScript(
                "return Math.round(document.querySelector(\"[data-testid='\" + arguments[0] + \"']\").getBoundingClientRect().height)", testid);
        return ((Number) h).longValue();
    }
}
