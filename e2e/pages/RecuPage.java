package pages;

import org.openqa.selenium.WebDriver;

/** Écran /recus/:id (S6a T4/T5) : reçu non fiscal d'un patient avec PEC, filigrane « Annulé » après annulation du paiement. */
public class RecuPage extends BasePage {

    public RecuPage(WebDriver driver) {
        super(driver);
    }

    public RecuPage ouvrir(String id) {
        ouvrirUrl("/recus/" + id);
        return attendreCharge();
    }

    public RecuPage attendreCharge() {
        visible("recu-document");
        attente.until(d -> !present("recu-chargement"));
        return this;
    }

    public RecuPage attendreErreur() { visible("recu-erreur"); return this; }
    public boolean documentAffiche() { return present("recu-document"); }
    public boolean erreurAffichee() { return present("recu-erreur"); }
    public String erreur() { return texte("recu-erreur"); }
    public String titre() { return texte("recu-titre"); }
    public String numero() { return texte("recu-numero"); }
    public String patient() { return texte("recu-patient"); }
    public String seance() { return texte("recu-seance"); }
    public String datePaiement() { return texte("recu-date-paiement"); }
    public String mode() { return texte("recu-mode"); }
    public String montant() { return texte("recu-montant"); }
    public String mention() { return texte("recu-mention"); }
    public boolean filigraneAnnulePresent() { return present("recu-filigrane-annule"); }
    public String filigraneAnnule() { return texte("recu-filigrane-annule"); }
    public boolean actionsPresentes() { return present("recu-actions"); }
    public boolean imprimerPresent() { return present("recu-imprimer"); }
    public void cliquerImprimer() { cliquer("recu-imprimer"); }
    public String texteComplet() { return driver.findElement(org.openqa.selenium.By.tagName("body")).getText(); }
    public boolean actionsAffichees() { return driver.findElement(tid("recu-actions")).isDisplayed(); }
    public boolean documentVisible() { return driver.findElement(tid("recu-document")).isDisplayed(); }
}
