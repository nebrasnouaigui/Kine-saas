package pages;

import org.openqa.selenium.WebDriver;

/** Panneau « montant non payé » de la fiche patient (S6a T7). */
public class SoldePanneauPage extends BasePage {

    public SoldePanneauPage(WebDriver driver) {
        super(driver);
    }

    /** Panneau affiché avec ses valeurs (ou son erreur). */
    public SoldePanneauPage attendreCharge() {
        visible("solde-panneau");
        attente.until(d -> present("solde-total") || present("solde-erreur"));
        return this;
    }

    public boolean panneauPresent() { return present("solde-panneau"); }
    public boolean erreurAffichee() { return present("solde-erreur"); }
    public String total() { return texte("solde-total"); }
    public String impayes() { return texte("solde-impayes"); }
    public String aEncaisser() { return texte("solde-a-encaisser"); }
    public boolean aRegulariserAffiche() { return present("solde-a-regulariser"); }
    public String aRegulariser() { return texte("solde-a-regulariser"); }
    public boolean aucunAffiche() { return present("solde-aucun"); }
    public boolean voirImpayesPresent() { return present("solde-voir-impayes"); }

    public ImpayesPage voirImpayes() {
        cliquer("solde-voir-impayes");
        attendreUrlContient("/impayes");
        return new ImpayesPage(driver).attendreCharge();
    }
}
