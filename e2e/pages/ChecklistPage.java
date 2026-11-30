package pages;

import java.util.List;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

/** Checklist « premiers pas » de l'accueil (S-UI-4a) et entrée « Aide » qui la réaffiche. Sélecteurs par data-testid uniquement. */
public class ChecklistPage extends BasePage {

    public ChecklistPage(WebDriver driver) {
        super(driver);
    }

    public ChecklistPage attendreAffichee() {
        visible("checklist");
        visible("checklist-progression");
        return this;
    }

    /** Attend que la lecture de GET /moi/premiers-pas soit terminée ET rendue (deux images), pour pouvoir affirmer l'ABSENCE de la checklist. */
    public ChecklistPage attendreLectureTerminee() {
        attente.until(d -> Boolean.TRUE.equals(((JavascriptExecutor) d).executeScript(
                "return performance.getEntriesByType('resource').some(e => e.name.includes('/moi/premiers-pas') && e.responseEnd > 0)")));
        ((JavascriptExecutor) driver).executeAsyncScript(
                "const fin = arguments[arguments.length - 1]; requestAnimationFrame(() => requestAnimationFrame(() => fin(true)));");
        return this;
    }

    public boolean affichee() {
        return present("checklist");
    }

    public String progression() {
        return texte("checklist-progression");
    }

    /** Valeurs de la barre native `progress` : {value, max}. */
    public String barre() {
        WebElement b = visible("checklist-barre");
        return b.getAttribute("value") + "/" + b.getAttribute("max");
    }

    /** Codes des étapes dans l'ordre affiché. */
    public List<String> codesEtapes() {
        return trouver("checklist-etape-").stream().map(e -> e.getAttribute("data-code")).toList();
    }

    public boolean etapeFaite(String code) {
        return "true".equals(visible("checklist-etape-" + code).getAttribute("data-fait"));
    }

    public String texteEtape(String code) {
        return texte("checklist-etape-" + code);
    }

    public boolean lienPresent(String code) {
        return present("checklist-lien-" + code);
    }

    public String demande(String code) {
        return texte("checklist-demande-" + code);
    }

    public boolean demandePresente(String code) {
        return present("checklist-demande-" + code);
    }

    public void ouvrirLien(String code) {
        cliquer("checklist-lien-" + code);
    }

    public String hrefLien(String code) {
        return visible("checklist-lien-" + code).getAttribute("href");
    }

    public ChecklistPage masquer() {
        scrollEtCliquer("checklist-masquer");
        attente.until(d -> d.findElements(tid("checklist")).isEmpty());
        return this;
    }

    /** Clique « Masquer » sans attendre la disparition de la carte (cas d'échec du serveur). */
    public ChecklistPage cliquerMasquerSansAttendre() {
        scrollEtCliquer("checklist-masquer");
        return this;
    }

    public String messageErreur() {
        return texte("checklist-erreur");
    }

    public boolean finAffichee() {
        return present("checklist-fin");
    }

    /** Barre haute (>= 768 px) : « Aide ». */
    public void aideBureau() {
        cliquer("menu-aide");
    }

    /** Mobile : icône d'aide de la barre haute fine. */
    public void aideMobileBarre() {
        cliquer("barre-aide");
    }

    /** Mobile : « Aide » dans la feuille « Plus ». */
    public void aideMobileFeuillePlus() {
        cliquer("menu-plus");
        visible("feuille-plus");
        new ShellPage(driver).attendreFeuillePlusEntierementDansLaFenetre(); // la feuille glisse : ne pas cliquer avant son arrivée (clic intercepté)
        cliquer("menu-aide");
    }

    public int hauteurDe(String testid) {
        return ((Number) ((JavascriptExecutor) driver).executeScript("return Math.round(arguments[0].getBoundingClientRect().height)", visible(testid))).intValue();
    }

    private void scrollEtCliquer(String id) {
        ((JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView({block:'center'})", visible(id));
        cliquer(id);
    }
}
