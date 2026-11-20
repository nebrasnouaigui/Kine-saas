package pages;

import org.openqa.selenium.WebDriver;

/** Barre de navigation commune aux écrans connectés. */
public class ShellPage extends BasePage {

    public ShellPage(WebDriver driver) {
        super(driver);
    }

    public ShellPage attendreCharge() {
        visible("utilisateur-courant"); // la nav peut être vide (secrétaire) donc non visible : on attend le nom de l'utilisateur
        return this;
    }

    public void cliquerBascule() {
        cliquer("langue-bascule");
    }

    public boolean menuUtilisateursPresent() {
        return present("menu-utilisateurs");
    }

    public boolean menuAuditPresent() {
        return present("menu-audit");
    }

    public boolean boutonBasculeLanguePresent() {
        return present("langue-bascule");
    }

    /** EXCEPTION assumée aux data-testid : le repère d accessibilité est la balise <main> elle-même (pas de testid sur le shell). */
    public int nombreReperesMain() {
        return driver.findElements(org.openqa.selenium.By.tagName("main")).size();
    }

    public boolean mainContientLeContenu() {
        return !driver.findElements(org.openqa.selenium.By.cssSelector("main [data-testid='accueil-titre']")).isEmpty();
    }

    public String nomUtilisateurCourant() {
        return texte("utilisateur-courant");
    }

    public String titreAccueil() {
        return texte("accueil-titre");
    }

    public ConnexionPage deconnecter() {
        cliquer("deconnexion");
        attente.until(d -> chemin().startsWith("/connexion"));
        ConnexionPage c = new ConnexionPage(driver);
        c.attendreFormulaire();
        return c;
    }

    public UtilisateursPage ouvrirUtilisateurs() {
        cliquer("menu-utilisateurs");
        return new UtilisateursPage(driver).attendreCharge();
    }

    /** Clique sur le menu sans attendre l'écran (utile quand la session peut avoir expiré). */
    public void ouvrirUtilisateursSansAttente() {
        cliquer("menu-utilisateurs");
    }

    public AuditPage ouvrirAudit() {
        cliquer("menu-audit");
        return new AuditPage(driver).attendreCharge();
    }
}
