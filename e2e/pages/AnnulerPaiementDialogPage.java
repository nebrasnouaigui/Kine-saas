package pages;

import org.openqa.selenium.WebDriver;

/** Dialogue « Annuler le paiement » (S6a T5) : confirmation obligatoire, rien n'est supprimé. */
public class AnnulerPaiementDialogPage extends BasePage {

    public AnnulerPaiementDialogPage(WebDriver driver) {
        super(driver);
    }

    public AnnulerPaiementDialogPage attendreOuvert() { visible("annulation-titre"); return this; }
    public boolean ouvert() { return present("annulation-titre"); }
    public String titre() { return texte("annulation-titre"); }
    public String montant() { return texte("annulation-montant"); }
    public String mode() { return texte("annulation-mode"); }
    public String aide() { return texte("annulation-aide"); }
    public boolean erreurAffichee() { return present("annulation-erreur"); }
    public String erreur() { return texte("annulation-erreur"); }
    public void confirmer() { cliquer("annulation-confirmer"); }
    public void abandonner() { cliquer("annulation-abandonner"); }
    public AnnulerPaiementDialogPage attendreFerme() { attente.until(d -> !present("annulation-titre")); return this; }
}
