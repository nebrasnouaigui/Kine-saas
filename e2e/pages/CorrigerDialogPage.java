package pages;

import org.openqa.selenium.WebDriver;

/** Dialogue « Corriger l'encaissement » (S6a T8) : re-fige la part CNAM, tarif facultatif. */
public class CorrigerDialogPage extends BasePage {

    public CorrigerDialogPage(WebDriver driver) {
        super(driver);
    }

    public CorrigerDialogPage attendreOuvert() { visible("correction-titre"); return this; }
    public boolean ouvert() { return present("correction-titre"); }
    public String aide() { return texte("correction-aide"); }
    public CorrigerDialogPage saisirTarif(String dt) { saisir("correction-tarif", dt); return this; }
    public boolean tarifErreurAffichee() { return present("correction-tarif-erreur"); }
    public CorrigerDialogPage attendreTarifErreur() { visible("correction-tarif-erreur"); return this; }
    public boolean erreurAffichee() { return present("correction-erreur"); }
    public String erreur() { return texte("correction-erreur"); }
    public CorrigerDialogPage attendreErreur() { visible("correction-erreur"); return this; }
    public void confirmer() { cliquer("correction-confirmer"); }
    public void abandonner() { cliquer("correction-abandonner"); }
    public CorrigerDialogPage attendreFerme() { attente.until(d -> !present("correction-titre")); return this; }
}
