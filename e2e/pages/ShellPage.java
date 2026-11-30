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

    public boolean menuAgendaPresent() {
        return present("menu-agenda");
    }

    public boolean menuCaissePresent() {
        return present("menu-caisse");
    }

    public boolean menuImpayesPresent() {
        return present("menu-impayes");
    }

    public CaissePage ouvrirCaisse() {
        cliquer("menu-caisse");
        return new CaissePage(driver).attendreCharge();
    }

    public ImpayesPage ouvrirImpayes() {
        cliquer("menu-impayes");
        return new ImpayesPage(driver).attendreCharge();
    }

    /** S7a : entrée « Déclarations » (KINE seulement, zone « Plus » en mobile). */
    public boolean menuDeclarationsPresent() {
        return present("menu-declarations");
    }

    /** S7a : pastille du nombre de factures en alerte, sur l'entrée « Déclarations » (barre haute ou feuille « Plus »). */
    public boolean pastilleDeclarationsPresente() {
        return present("menu-declarations-pastille");
    }

    public String pastilleDeclarations() {
        return texte("menu-declarations-pastille");
    }

    /** S7a, mobile : point d'alerte sur l'onglet « Plus » de la barre basse. */
    public boolean pointPlusPresent() {
        return present("menu-plus-pastille");
    }

    public boolean menuParametresPresent() {
        return present("menu-parametres");
    }

    public AgendaPage ouvrirAgenda() {
        cliquer("menu-agenda");
        return new AgendaPage(driver).attendreCharge();
    }

    public ParametresPage ouvrirParametres() {
        cliquer("menu-parametres");
        return new ParametresPage(driver).attendreCharge();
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

    /** Depuis S3, la page d'arrivée est l'agenda : son titre doit être dans la balise main. */
    public boolean mainContientAgenda() {
        attente.until(d -> !d.findElements(org.openqa.selenium.By.cssSelector("main [data-testid='agenda-titre']")).isEmpty());
        return true;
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

    /** Mobile (S-UI-1a) : ouvre la feuille « Plus » de la barre basse et attend ses entrées. */
    public ShellPage ouvrirPlus() {
        cliquer("menu-plus");
        visible("feuille-plus");
        return attendreFeuillePlusEntierementDansLaFenetre();
    }

    /**
     * Mobile : la feuille « Plus » GLISSE depuis le bas de la fenêtre ; « visible » ne dit pas qu'elle est arrivée, et un clic sur une de ses entrées
     * pendant le glissement est intercepté (D-199b : {@code PremiersPasMobileE2E}, clic sur « Aide » à 872 px sous une fenêtre de 844). On attend donc que
     * son bord bas soit DANS la fenêtre et que son haut ne bouge plus entre deux images.
     */
    public ShellPage attendreFeuillePlusEntierementDansLaFenetre() {
        attente.until(d -> Boolean.TRUE.equals(((org.openqa.selenium.JavascriptExecutor) d).executeAsyncScript(
                "const fin = arguments[arguments.length - 1];"
                        + "const f = document.querySelector(\"[data-testid='feuille-plus']\");"
                        + "if (!f) { fin(false); return; }"
                        + "const haut1 = f.getBoundingClientRect().top;"
                        + "requestAnimationFrame(() => requestAnimationFrame(() => {"
                        + "  const r = f.getBoundingClientRect();"
                        + "  fin(Math.abs(r.top - haut1) < 0.5 && r.bottom <= window.innerHeight + 0.5 && r.top >= 0);"
                        + "}));")));
        return this;
    }

    /** Clique une entrée de menu par son data-testid (barre haute, barre basse ou feuille « Plus »). */
    public void cliquerMenu(String testidMenu) {
        cliquer(testidMenu);
    }

    /** Mobile : attend que la feuille « Plus » soit refermée. */
    public ShellPage attendreFeuillePlusFermee() {
        attente.until(d -> d.findElements(tid("feuille-plus")).isEmpty());
        return this;
    }

    /** Mobile : la barre basse est la navigation affichée (jamais la barre haute). */
    public boolean barreBassePresente() {
        return present("menu-plus");
    }

    /** Mobile : la valeur de aria-current de l'entrée de menu (page pour l'entrée active, sinon null). */
    public String ariaCurrentDe(String testidMenu) {
        return visible(testidMenu).getAttribute("aria-current");
    }

    /** Route /accueil (S-UI-1a, D2) : atteinte par l'URL ou par le lien de marque, jamais par la garde de la route vide. */
    public ShellPage ouvrirAccueil() {
        cliquer("menu-accueil");
        attente.until(d -> chemin().startsWith("/accueil"));
        visible("accueil-titre");
        return this;
    }

    public AuditPage ouvrirAudit() {
        cliquer("menu-audit");
        return new AuditPage(driver).attendreCharge();
    }
}
