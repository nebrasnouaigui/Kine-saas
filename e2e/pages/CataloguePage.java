package pages;

import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;

/** Catalogue des composants `/ui` (S-UI-1b), visible seulement en DEV et DEMO. */
public class CataloguePage extends BasePage {
    public static final List<String> SECTIONS = List.of("nuances", "prochaine-action", "etapes", "deblocage", "etat-vide", "aide", "mise", "glossaire");

    public CataloguePage(WebDriver driver) {
        super(driver);
    }

    /** Ouvre `/ui` par chargement direct (la session par cookie survit au rechargement). */
    public CataloguePage ouvrir() {
        ouvrirUrl("/ui");
        visible("catalogue");
        return this;
    }

    public boolean sectionVisible(String nom) {
        return visible("catalogue-" + nom).isDisplayed();
    }

    /** Badges de la section des nuances : le code stable est lu dans `data-code` (le badge n'a pas de data-testid, voir statut-badge.component.ts). */
    public int nombreBadges() {
        return driver.findElements(By.cssSelector("[data-testid='catalogue-nuances'] [data-code]")).size();
    }

    public String motDuBadge(int i) {
        return driver.findElements(By.cssSelector("[data-testid='catalogue-nuances'] [data-code] .mot")).get(i).getText();
    }

    public boolean badgeAUneIcone(int i) {
        return !driver.findElements(By.cssSelector("[data-testid='catalogue-nuances'] [data-code]")).get(i).findElements(By.cssSelector("app-icone svg")).isEmpty();
    }

    public String texteDeblocage(String variante) {
        return texte("catalogue-deblocage-" + variante);
    }

    public int boutonsDeblocage(String variante) {
        return driver.findElements(By.cssSelector("[data-testid='catalogue-deblocage-" + variante + "'] [data-testid='deblocage-action']")).size();
    }

    public void ouvrirAide(String terme) {
        // À 390 px, Selenium amène l'élément au ras du bas de l'écran, sous la barre de navigation fixe : on le centre avant de cliquer (un humain défile).
        ((org.openqa.selenium.JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView({block: 'center'})", visible("aide-" + terme));
        cliquer("aide-" + terme);
        visible("feuille-aide");
    }

    public String titreAide() {
        return texte("feuille-aide-titre");
    }

    public void fermerAideParEchap() {
        driver.switchTo().activeElement().sendKeys(Keys.ESCAPE);
        attente.until(ExpectedConditions.invisibilityOfElementLocated(tid("feuille-aide")));
    }
}
