package pages;

import java.util.List;
import org.openqa.selenium.WebDriver;

/** Écran /declarations (S7a lot 1) : liste des déclarations, « Nouvelle déclaration » (boîte du bureau puis ouverture). */
public class DeclarationsListePage extends BasePage {

    public DeclarationsListePage(WebDriver driver) {
        super(driver);
    }

    public DeclarationsListePage ouvrir() {
        ouvrirUrl("/declarations");
        return attendreCharge();
    }

    public DeclarationsListePage attendreCharge() {
        visible("declarations-titre");
        attente.until(d -> !present("declarations-chargement"));
        return this;
    }

    public boolean videAffiche() { return present("declarations-vide"); }
    public boolean erreurAffichee() { return present("declarations-erreur"); }

    public List<String> declarations() {
        return driver.findElements(org.openqa.selenium.By.cssSelector("li[data-testid^='declaration-ligne-']")).stream()
                .map(e -> e.getAttribute("data-testid").substring("declaration-ligne-".length())).toList();
    }

    public String texteLigne(String id) { return driver.findElement(tid("declaration-ligne-" + id)).getText(); }
    public String statutLigne(String id) { return driver.findElement(tid("declaration-ligne-" + id)).getAttribute("data-code"); }

    public BureauDeclarationDialogPage nouvelle() {
        cliquer("declarations-nouvelle");
        return new BureauDeclarationDialogPage(driver).attendreOuvert();
    }

    public DeclarationDetailPage ouvrirDeclaration(String id) {
        cliquer("declaration-ouvrir-" + id);
        return new DeclarationDetailPage(driver).attendreCharge();
    }

    public void versADeclarer() { cliquer("declarations-a-declarer"); }
}
