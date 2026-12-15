package pages;

import java.time.Duration;
import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import support.Config;

/** Base des Page Objects : sélecteurs par data-testid uniquement, attentes explicites uniquement. */
public abstract class BasePage {
    protected final WebDriver driver;
    protected final WebDriverWait attente;

    protected BasePage(WebDriver driver) {
        this.driver = driver;
        this.attente = new WebDriverWait(driver, Duration.ofSeconds(15));
    }

    protected static By tid(String id) {
        return By.cssSelector("[data-testid='" + id + "']");
    }

    protected WebElement visible(String id) {
        return attente.until(ExpectedConditions.visibilityOfElementLocated(tid(id)));
    }

    protected boolean present(String id) {
        return !driver.findElements(tid(id)).isEmpty();
    }

    protected void cliquer(String id) {
        attente.until(ExpectedConditions.elementToBeClickable(tid(id))).click();
    }

    protected void saisir(String id, String texte) {
        WebElement e = visible(id);
        e.click();
        e.sendKeys(Keys.chord(Keys.CONTROL, "a"), texte);
    }

    public String texte(String id) {
        visible(id);
        // Angular peut recréer le noeud entre la recherche et la lecture : on relit tant que la référence est périmée.
        return attente.ignoring(org.openqa.selenium.StaleElementReferenceException.class).until(d -> d.findElement(tid(id)).getText());
    }

    /** Code stable d'un bloc d'erreur ou de statut (attribut `data-code`, S-UI-3a U3a.10) : ne dépend pas du texte affiché, donc de sa reformulation. */
    public String codeDe(String id) {
        visible(id);
        return attente.ignoring(org.openqa.selenium.StaleElementReferenceException.class).until(d -> d.findElement(tid(id)).getAttribute("data-code"));
    }

    public void ouvrirUrl(String chemin) {
        driver.get(Config.FRONT + chemin);
    }

    public void attendreUrlContient(String fragment) {
        attente.until(ExpectedConditions.urlContains(fragment));
    }

    public String chemin() {
        return java.net.URI.create(driver.getCurrentUrl()).getPath();
    }

    public List<WebElement> trouver(String idPrefixe) {
        return driver.findElements(By.cssSelector("[data-testid^='" + idPrefixe + "']"));
    }
}
