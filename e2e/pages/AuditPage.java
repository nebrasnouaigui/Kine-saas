package pages;

import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

public class AuditPage extends BasePage {

    public AuditPage(WebDriver driver) {
        super(driver);
    }

    public AuditPage attendreCharge() {
        visible("audit-filtres");
        // La première réponse de l'API a abouti : soit des lignes, soit le message « aucun évènement ».
        attente.until(d -> !lignes().isEmpty() || present("audit-vide"));
        return this;
    }

    /** Lecture atomique en un seul script : insensible au rafraîchissement du tableau pendant la lecture. */
    @SuppressWarnings("unchecked")
    public List<String> lignes() {
        return (List<String>) ((org.openqa.selenium.JavascriptExecutor) driver).executeScript(
                "return Array.from(document.querySelectorAll(\"[data-testid='audit-ligne']\")).map(e => e.innerText);");
    }

    /** Ouvre le journal filtré sur un patient (même URL que le lien « Qui a consulté ce dossier »). */
    public AuditPage ouvrirPourPatient(java.util.UUID patientId) {
        ouvrirUrl("/audit?patientId=" + patientId);
        return attendreCharge();
    }

    public boolean erreurAffichee() {
        return present("audit-erreur");
    }

    public boolean filtrePatientAffiche() {
        return present("audit-patient-filtre");
    }

    public void retirerFiltrePatient() {
        cliquer("audit-patient-filtre-retirer");
        attente.until(d -> !present("audit-patient-filtre"));
    }

    public int nombrePatientsIndisponibles() {
        return driver.findElements(tid("audit-patient-indisponible")).size();
    }

    public int nombreLignes() {
        return lignes().size();
    }

    /** Un input type=date n'est pas saisissable de façon portable : on pose la valeur ISO et on notifie Angular. */
    private void poserDate(String id, String iso) {
        WebElement e = visible(id);
        ((org.openqa.selenium.JavascriptExecutor) driver).executeScript(
                "arguments[0].value = arguments[1]; arguments[0].dispatchEvent(new Event('input', {bubbles: true}));", e, iso);
    }

    public void filtrerDates(String from, String to) {
        poserDate("audit-from", from);
        poserDate("audit-to", to);
        cliquer("audit-filtrer");
    }

    /** Sélection par la recherche au clavier de mat-select (les mat-option n'ont pas de data-testid). */
    public void filtrerAction(String libelle) {
        WebElement select = visible("audit-action");
        select.click();
        // EXCEPTION assumée aux data-testid : les mat-option du panneau n'en portent pas (à ajouter côté front).
        attente.until(org.openqa.selenium.support.ui.ExpectedConditions.elementToBeClickable(
                By.xpath("//mat-option[normalize-space(.)='" + libelle + "']"))).click();
        attente.until(d -> d.findElements(By.cssSelector(".cdk-overlay-backdrop-showing")).isEmpty());
        cliquer("audit-filtrer");
    }

    public void attendreNombreLignes(int attendu) {
        attente.until(d -> nombreLignes() == attendu);
    }

    public void attendreAucunEvenement() {
        attente.until(d -> present("audit-vide"));
    }

    public boolean aucunEvenementAffiche() {
        return present("audit-vide");
    }

    public String erreur() {
        return texte("audit-erreur");
    }

    private WebElement bouton(String classe) {
        return visible("audit-paginator").findElement(By.cssSelector("button." + classe));
    }

    public String libellePagination() {
        return visible("audit-paginator").findElement(By.cssSelector(".mat-mdc-paginator-range-label")).getText();
    }

    public void pageSuivante() {
        attente.until(d -> bouton("mat-mdc-paginator-navigation-next").isEnabled());
        bouton("mat-mdc-paginator-navigation-next").click();
    }

    public boolean pageSuivanteActive() {
        return bouton("mat-mdc-paginator-navigation-next").isEnabled();
    }
}
