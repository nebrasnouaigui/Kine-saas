package pages;

import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

/** Base des dialogues de l'agenda : saisie fiable des champs date et heure natifs (le format dépend de la langue du navigateur). */
abstract class ChampsAgendaPage extends BasePage {

    protected ChampsAgendaPage(WebDriver driver) {
        super(driver);
    }

    /** Pose la valeur ISO (yyyy-MM-dd ou HH:mm) d'un champ date ou heure et déclenche les événements que lit Angular. */
    protected void definirValeur(String testid, String valeurIso) {
        WebElement champ = visible(testid);
        ((JavascriptExecutor) driver).executeScript(
                "const e = arguments[0];"
                        + "Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set.call(e, arguments[1]);"
                        + "e.dispatchEvent(new Event('input', { bubbles: true }));"
                        + "e.dispatchEvent(new Event('change', { bubbles: true }));"
                        + "e.dispatchEvent(new Event('blur', { bubbles: true }));",
                champ, valeurIso);
    }

    public String valeurChamp(String testid) {
        return visible(testid).getAttribute("value");
    }
}
