package pages;

import java.util.UUID;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.Select;

/** Écran /patients/nouveau et /patients/:id/modifier, avec le dialogue d'avertissement de doublon. */
public class PatientFormulairePage extends BasePage {

    public PatientFormulairePage(WebDriver driver) {
        super(driver);
    }

    public PatientFormulairePage attendreAffiche() {
        visible("patient-form");
        return this;
    }

    public PatientFormulairePage ouvrirCreation() {
        ouvrirUrl("/patients/nouveau");
        return attendreAffiche();
    }

    public String titre() {
        return texte("formulaire-titre");
    }

    public PatientFormulairePage nom(String v) { saisir("patient-nom", v); return this; }
    public PatientFormulairePage prenom(String v) { saisir("patient-prenom", v); return this; }
    public PatientFormulairePage telephone(String v) { saisir("patient-telephone", v); return this; }
    public PatientFormulairePage adresse(String v) { saisir("patient-adresse", v); return this; }
    public PatientFormulairePage numeroPiece(String v) { saisir("patient-numeroPiece", v); return this; }
    public PatientFormulairePage medecin(String v) { saisir("patient-medecinPrescripteur", v); return this; }
    public PatientFormulairePage pathologie(String v) { saisir("patient-pathologie", v); return this; }

    /** Valeur de l'option : CIN, PASSEPORT, ou chaîne vide pour « Aucune ». */
    public PatientFormulairePage typePiece(String valeur) {
        new Select(visible("patient-typePiece")).selectByValue(valeur);
        return this;
    }

    public PatientFormulairePage ouvrirBlocCnam() {
        boolean visibleDeja = !driver.findElements(tid("patient-numeroAffiliation")).isEmpty()
                && driver.findElement(tid("patient-numeroAffiliation")).isDisplayed();
        if (!visibleDeja) cliquer("bloc-cnam-titre");
        visible("patient-numeroAffiliation");
        // l'animation du panneau doit être terminée et le champ défilé dans la vue avant de cliquer
        attente.until(d -> "true".equals(driver.findElement(tid("bloc-cnam")).getDomAttribute("class") != null
                && driver.findElement(tid("bloc-cnam")).getDomAttribute("class").contains("mat-expanded") ? "true" : "false"));
        ((org.openqa.selenium.JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView({block:'center'})", driver.findElement(tid("patient-numeroAffiliation")));
        attente.until(org.openqa.selenium.support.ui.ExpectedConditions.elementToBeClickable(tid("patient-numeroAffiliation")));
        return this;
    }

    public PatientFormulairePage affiliation(String v) {
        ouvrirBlocCnam();
        // le libellé flottant du champ intercepte le clic natif juste après l'ouverture du panneau : on donne le focus par script
        org.openqa.selenium.WebElement champ = visible("patient-numeroAffiliation");
        ((org.openqa.selenium.JavascriptExecutor) driver).executeScript("arguments[0].focus()", champ);
        champ.sendKeys(v);
        return this;
    }

    /** Valeur : ASSURE_PRINCIPAL, AYANT_DROIT ou chaîne vide. */
    public PatientFormulairePage typeAssure(String valeur) {
        ouvrirBlocCnam();
        new Select(visible("patient-typeAssure")).selectByValue(valeur);
        return this;
    }

    public String valeurNom() {
        return visible("patient-nom").getAttribute("value");
    }

    public void enregistrer() {
        cliquer("formulaire-submit");
    }

    /** Enregistre et attend la fiche détail (succès sans avertissement). */
    public PatientDetailPage enregistrerEtAttendreFiche() {
        enregistrer();
        attente.until(d -> chemin().matches("/patients/[0-9a-f-]{36}"));
        return new PatientDetailPage(driver).attendreCharge();
    }

    public boolean erreurChampAffichee(String champ) {
        return present("erreur-" + champ);
    }

    public String erreurChamp(String champ) {
        return texte("erreur-" + champ);
    }

    public boolean erreurGeneraleAffichee() {
        return present("formulaire-erreur");
    }

    // ---- dialogue de doublon ----
    public boolean doublonAffiche() {
        return present("doublon-titre");
    }

    public PatientFormulairePage attendreDoublon() {
        visible("doublon-titre");
        return this;
    }

    public boolean doublonChampAffiche(String champ) {
        return present("doublon-champ-" + champ);
    }

    public int nombreFichesExistantes() {
        return driver.findElements(tid("doublon-existant")).size();
    }

    public PatientDetailPage ouvrirFicheExistante(UUID id) {
        cliquer("doublon-ouvrir-" + id);
        attente.until(d -> chemin().equals("/patients/" + id));
        return new PatientDetailPage(driver).attendreCharge();
    }

    public PatientDetailPage confirmerDoublon() {
        cliquer("doublon-confirmer");
        attente.until(d -> chemin().matches("/patients/[0-9a-f-]{36}"));
        return new PatientDetailPage(driver).attendreCharge();
    }

    public void annulerDoublon() {
        cliquer("doublon-annuler");
        attente.until(d -> !present("doublon-titre"));
    }
}
