package pages;

import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;

/** Boîte « Ajouter des factures » (S7a lot 1) : factures proposées du bureau de la déclaration, cases à cocher, bornes. */
public class AjouterFacturesDialogPage extends BasePage {

    public AjouterFacturesDialogPage(WebDriver driver) {
        super(driver);
    }

    public AjouterFacturesDialogPage attendreOuvert() {
        visible("ajout-titre");
        attente.until(d -> !present("ajout-chargement"));
        return this;
    }

    public List<String> propositions() {
        return trouver("ajout-ligne-").stream().map(e -> e.getAttribute("data-testid").substring("ajout-ligne-".length())).toList();
    }

    public boolean autreBureauAffiche() { return present("ajout-autre-bureau"); }
    public String autreBureau() { return texte("ajout-autre-bureau"); }
    public boolean videAffiche() { return present("ajout-vide"); }

    public AjouterFacturesDialogPage cocher(String factureId) {
        clic("ajout-facture-" + factureId);
        return this;
    }

    public AjouterFacturesDialogPage toutSelectionner() {
        cliquer("ajout-tout");
        return this;
    }

    public String selection() { return texte("ajout-selection"); }
    public boolean confirmerActif() { return visible("ajout-confirmer").isEnabled(); }
    public boolean raisonAffichee() { return present("ajout-raison"); }

    public void confirmer() { cliquer("ajout-confirmer"); }
    public void abandonner() { cliquer("ajout-abandonner"); }

    public AjouterFacturesDialogPage attendreFerme() {
        attente.until(d -> !present("ajout-titre"));
        return this;
    }

    /**
     * L'entrée native d'une case Material est transparente (opacité 0) : Selenium la tient pour non affichée. On attend sa présence puis on la clique
     * par script (l'événement natif de la case est déclenché).
     */
    private void clic(String id) {
        org.openqa.selenium.WebElement e = attente.until(org.openqa.selenium.support.ui.ExpectedConditions.presenceOfElementLocated(tid(id)));
        ((JavascriptExecutor) driver).executeScript("arguments[0].click()", e);
    }

    /** Case cochée ? (lecture de la propriété de l'entrée native). */
    public boolean cochee(String factureId) {
        return Boolean.TRUE.equals(driver.findElement(tid("ajout-facture-" + factureId)).getDomProperty("checked"));
    }
}
