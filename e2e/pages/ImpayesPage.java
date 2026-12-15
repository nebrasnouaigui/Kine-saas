package pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;

/** Écran /impayes (S6a T7) : créances au solde non nul, filtre par patient. */
public class ImpayesPage extends BasePage {

    public ImpayesPage(WebDriver driver) {
        super(driver);
    }

    public ImpayesPage ouvrir(String requete) {
        ouvrirUrl("/impayes" + (requete == null ? "" : "?" + requete));
        return attendreCharge();
    }

    public ImpayesPage attendreCharge() {
        visible("impayes-titre");
        attente.until(d -> !present("impayes-chargement") && (present("impayes-vide") || present("impayes-erreur") || !trouver("impayes-ligne-").isEmpty()));
        return this;
    }

    public boolean ligne(String encaissementId) { return present("impayes-ligne-" + encaissementId); }
    public String texteLigne(String encaissementId) { return texte("impayes-ligne-" + encaissementId); }
    public String reste(String encaissementId) { return texte("impayes-reste-" + encaissementId); }
    public String solde(String encaissementId) { return texte("impayes-solde-" + encaissementId); }
    public boolean regularisation(String encaissementId) { return present("impayes-regularisation-" + encaissementId); }
    public boolean videAffiche() { return present("impayes-vide"); }
    public boolean erreurAffichee() { return present("impayes-erreur"); }
    public boolean filtreAffiche() { return present("impayes-filtre"); }
    public int nombreLignes() { return driver.findElements(By.cssSelector("li[data-testid^='impayes-ligne-']")).size(); }
    public String texteComplet() { return driver.findElement(By.tagName("body")).getText(); }

    public EncaissementDetailPage ouvrirDetail(String encaissementId) {
        cliquer("impayes-ouvrir-" + encaissementId);
        attendreUrlContient("/encaissements/");
        return new EncaissementDetailPage(driver).attendreCharge();
    }

    public ImpayesPage tousLesPatients() {
        cliquer("impayes-tous");
        attente.until(d -> !present("impayes-filtre"));
        return attendreCharge();
    }
}
