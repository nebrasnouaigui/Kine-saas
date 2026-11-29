package pages;

import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

/** Écran /declarations/a-declarer (S7a lot 1) : factures CNAM émises pas encore déclarées, regroupées par bureau. */
public class ADeclarerPage extends BasePage {

    public ADeclarerPage(WebDriver driver) {
        super(driver);
    }

    public ADeclarerPage ouvrir() {
        ouvrirUrl("/declarations/a-declarer");
        return attendreCharge();
    }

    public ADeclarerPage attendreCharge() {
        visible("a-declarer-titre");
        attente.until(d -> !present("a-declarer-chargement"));
        return this;
    }

    /** Codes des bureaux affichés, dans l'ordre de la page. */
    public List<String> bureaux() {
        return trouver("a-declarer-bureau-").stream().map(e -> e.getAttribute("data-testid").substring("a-declarer-bureau-".length())).toList();
    }

    /** Identifiants des factures listées dans un bureau. */
    public List<String> facturesDuBureau(String bureau) {
        return driver.findElement(tid("a-declarer-bureau-" + bureau)).findElements(By.cssSelector("[data-testid^='a-declarer-ligne-']")).stream()
                .map(e -> e.getAttribute("data-testid").substring("a-declarer-ligne-".length())).toList();
    }

    public List<String> toutesLesFactures() {
        return trouver("a-declarer-ligne-").stream().map(e -> e.getAttribute("data-testid").substring("a-declarer-ligne-".length())).toList();
    }

    public boolean enAlerte(String factureId) {
        return "true".equals(driver.findElement(tid("a-declarer-ligne-" + factureId)).getAttribute("data-alerte"));
    }

    public String texteLigne(String factureId) {
        return driver.findElement(tid("a-declarer-ligne-" + factureId)).getText();
    }

    public boolean ligneAffichee(String factureId) { return present("a-declarer-ligne-" + factureId); }
    public String resume() { return texte("a-declarer-resume"); }
    public boolean resumePresent() { return present("a-declarer-resume"); }
    public boolean modeEssaiAffiche() { return present("a-declarer-mode-essai"); }
    public boolean essaiIgnoreesPresent() { return present("a-declarer-essai-ignorees"); }
    public String essaiIgnorees() { return texte("a-declarer-essai-ignorees"); }
    public boolean videAffiche() { return present("a-declarer-vide"); }
    public boolean boutonPreparerPresent(String bureau) { return present("a-declarer-creer-" + bureau); }

    public WebElement boutonPreparer(String bureau) { return visible("a-declarer-creer-" + bureau); }

    /** Un clic : le brouillon du bureau est créé puis ouvert. */
    public DeclarationDetailPage preparer(String bureau) {
        cliquer("a-declarer-creer-" + bureau);
        return new DeclarationDetailPage(driver).attendreCharge();
    }
}
