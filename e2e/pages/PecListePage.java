package pages;

import java.util.List;
import java.util.UUID;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;

/** Bloc « Prises en charge CNAM » de la fiche patient (/patients/:id). Les compteurs d'une ligne sont lus DANS la ligne (testids répétés). */
public class PecListePage extends BasePage {

    public PecListePage(WebDriver driver) {
        super(driver);
    }

    public PecListePage ouvrir(UUID patientId) {
        ouvrirUrl("/patients/" + patientId);
        return attendreCharge();
    }

    public PecListePage attendreCharge() {
        visible("pec-liste");
        attente.until(d -> !present("pec-liste-chargement") && (present("pec-aucune") || present("pec-liste-erreur") || !lignes().isEmpty()));
        return this;
    }

    public List<String> lignes() {
        return trouver("pec-ligne-").stream().map(e -> e.getAttribute("data-testid").substring("pec-ligne-".length())).toList();
    }

    public boolean aucune() { return present("pec-aucune"); }
    public boolean erreurAffichee() { return present("pec-liste-erreur"); }
    public boolean creerDisponible() { return present("pec-creer"); }
    public String textePec() { return texte("pec-liste"); }

    public PecFormulairePage creer() {
        cliquer("pec-creer");
        return new PecFormulairePage(driver).attendreCharge();
    }

    public PecDetailPage ouvrir(String pecId) {
        cliquer("pec-ouvrir-" + pecId);
        return new PecDetailPage(driver).attendreCharge();
    }

    public String code(String pecId) { return texte("pec-code-" + pecId); }
    public String bureau(String pecId) { return texte("pec-bureau-" + pecId); }

    private By dans(String pecId, String testid) {
        return By.cssSelector("[data-testid='pec-ligne-" + pecId + "'] [data-testid='" + testid + "']");
    }

    public String champ(String pecId, String testid) {
        return attente.until(ExpectedConditions.visibilityOfElementLocated(dans(pecId, testid))).getText();
    }

    public boolean champPresent(String pecId, String testid) { return !driver.findElements(dans(pecId, testid)).isEmpty(); }

    public String cycle(String pecId) { return champ(pecId, "pec-cycle"); }
    public String accord(String pecId) { return champ(pecId, "pec-accord"); }
    public String faites(String pecId) { return champ(pecId, "pec-faites"); }
    public String planifiees(String pecId) { return champ(pecId, "pec-planifiees"); }
    public String restantes(String pecId) { return champ(pecId, "pec-restantes"); }
    public String autorisees(String pecId) { return champ(pecId, "pec-autorisees"); }
    public boolean aPlanifierPresent(String pecId) { return champPresent(pecId, "pec-aPlanifier"); }
    public String aPlanifier(String pecId) { return champ(pecId, "pec-aPlanifier"); }
    public boolean alerteAffichee(String pecId) { return champPresent(pecId, "pec-alerte"); }
    public boolean horsAccordAffiche(String pecId) { return champPresent(pecId, "pec-horsAccord"); }

    /** Compteurs, alertes et dépassements affichés dans la page : 0 pour un patient hors CNAM. */
    public int nombreCompteursEtAlertes() {
        return driver.findElements(By.cssSelector("[data-testid='pec-compteurs'], [data-testid='pec-alerte'], [data-testid='pec-depassement']")).size();
    }
}
