package pages;

import org.openqa.selenium.WebDriver;

/** Dialogue « Générer la facture CNAM » (S6b T3) : résumé de ce qui sera facturé, confirmation. */
public class GenererFacturePecDialogPage extends BasePage {

    public GenererFacturePecDialogPage(WebDriver driver) {
        super(driver);
    }

    public GenererFacturePecDialogPage attendreOuvert() {
        visible("generer-titre");
        return this;
    }

    public String titre() { return texte("generer-titre"); }
    public String pec() { return texte("generer-pec"); }
    public String nb() { return texte("generer-nb"); }
    public String ht() { return texte("generer-ht"); }
    public String tva() { return texte("generer-tva"); }
    public String ttc() { return texte("generer-ttc"); }
    public boolean modeEssaiPresent() { return present("generer-mode-essai"); }
    public String modeEssai() { return texte("generer-mode-essai"); }
    public boolean avertissementRestantesPresent() { return present("generer-avertissement-restantes"); }
    public String aide() { return texte("generer-aide"); }
    public boolean erreurPresente() { return present("generer-erreur"); }
    public String erreur() { return texte("generer-erreur"); }

    /** Confirme et attend que la facture s'ouvre (route /factures-pec/:id). */
    public FacturePecPage confirmer() {
        cliquer("generer-confirmer");
        attendreUrlContient("/factures-pec/");
        return new FacturePecPage(driver).attendreCharge();
    }

    /** Confirme sans attendre l'ouverture (cas d'un refus : le dialogue se ferme et le panneau se relit). */
    public void confirmerSansAttendre() { cliquer("generer-confirmer"); }

    public void abandonner() { cliquer("generer-annuler"); }

    public GenererFacturePecDialogPage attendreFerme() {
        attente.until(d -> !present("generer-titre"));
        return this;
    }
}
