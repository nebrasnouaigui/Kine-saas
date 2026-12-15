package pages;

import java.time.LocalDate;
import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

/** Écran /caisse (S6a T6) : totaux par mode et général d'un jour, lignes, annulations en négatif. */
public class CaissePage extends BasePage {

    public CaissePage(WebDriver driver) {
        super(driver);
    }

    public CaissePage ouvrir() {
        ouvrirUrl("/caisse");
        return attendreCharge();
    }

    /** Titre, chargement terminé, et soit le résultat, soit l'erreur. */
    public CaissePage attendreCharge() {
        visible("caisse-titre");
        attente.until(d -> !present("caisse-chargement") && (present("caisse-total-general") || present("caisse-erreur")));
        return this;
    }

    public String dateAffichee() { return texte("caisse-date-affichee"); }
    public String valeurDate() { return visible("caisse-date").getAttribute("value"); }
    public String total(String mode) { return texte("caisse-total-" + mode); }
    public String totalGeneral() { return texte("caisse-total-general"); }
    public boolean videAffiche() { return present("caisse-vide"); }
    public boolean erreurAffichee() { return present("caisse-erreur"); }
    public String erreur() { return texte("caisse-erreur"); }
    public boolean dateErreurAffichee() { return present("caisse-date-erreur"); }
    public boolean ligne(String paiementId) { return present("caisse-ligne-" + paiementId); }
    public String texteLigne(String paiementId) { return texte("caisse-ligne-" + paiementId); }
    public List<WebElement> lignes() { return driver.findElements(By.cssSelector("li[data-testid^='caisse-ligne-']")); }
    public String texteComplet() { return driver.findElement(By.tagName("body")).getText(); }

    private void attendreChangementDe(String avant) {
        attente.until(d -> {
            try { return !dateAffichee().equals(avant); } catch (RuntimeException e) { return false; }
        });
        attendreCharge();
    }

    public CaissePage precedent() { String a = dateAffichee(); cliquer("caisse-precedent"); attendreChangementDe(a); return this; }
    public CaissePage suivant() { String a = dateAffichee(); cliquer("caisse-suivant"); attendreChangementDe(a); return this; }
    public CaissePage aujourdhui() { cliquer("caisse-aujourdhui"); attendreCharge(); return this; }

    /** Pose une date par le champ date natif (valeur ISO) et déclenche « change » ; attend la valeur puis la fin du chargement. */
    public CaissePage choisirDate(LocalDate jour) {
        WebElement champ = visible("caisse-date");
        ((JavascriptExecutor) driver).executeScript(
                "arguments[0].value = arguments[1]; arguments[0].dispatchEvent(new Event('change', {bubbles: true}));", champ, jour.toString());
        attente.until(d -> present("caisse-date-erreur") || (jour.toString().equals(valeurDate()) && present("caisse-total-general") && !present("caisse-chargement")));
        return this;
    }
}
