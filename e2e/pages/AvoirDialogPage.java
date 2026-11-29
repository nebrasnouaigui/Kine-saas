package pages;

import org.openqa.selenium.WebDriver;

/** Dialogue « Annuler la facture par un avoir » (S6a T3) : motif dans une liste fermée. */
public class AvoirDialogPage extends BasePage {

    public AvoirDialogPage(WebDriver driver) {
        super(driver);
    }

    public AvoirDialogPage attendreOuvert() {
        visible("avoir-titre");
        return this;
    }

    public String titre() { return texte("avoir-titre"); }
    public String numero() { return texte("avoir-numero"); }
    public String aide() { return texte("avoir-aide"); }
    public boolean motifPresent(String motif) { return present("avoir-motif-" + motif); }
    public AvoirDialogPage choisirMotif(String motif) { cliquer("avoir-motif-" + motif); return this; }
    public boolean motifCoche(String motif) { return visible("avoir-motif-" + motif).isSelected(); }
    public boolean motifErreurAffichee() { return present("avoir-motif-erreur"); }
    public AvoirDialogPage attendreMotifErreur() { visible("avoir-motif-erreur"); return this; }
    public String motifErreur() { return texte("avoir-motif-erreur"); }
    public boolean erreurAffichee() { return present("avoir-erreur"); }
    public String erreur() { return texte("avoir-erreur"); }
    /** S7a : attend le message de déblocage de l'erreur métier (par exemple l'avoir refusé sur une facture dans un brouillon de déclaration). */
    public AvoirDialogPage attendreErreur() { visible("avoir-erreur"); return this; }
    public String codeErreur() { return codeDe("avoir-erreur"); }
    public String raisonErreur() { visible("avoir-erreur"); return driver.findElement(tid("avoir-erreur")).getAttribute("data-raison"); }
    public String texteErreur() { return texte("avoir-erreur"); }
    public boolean lienDeblocagePresent() { return present("deblocage-action"); }
    public void suivreLienDeblocage() { cliquer("deblocage-action"); }
    public void confirmer() { cliquer("avoir-confirmer"); }
    public void abandonner() { cliquer("avoir-annuler"); }

    public AvoirDialogPage attendreFerme() {
        attente.until(d -> !present("avoir-titre"));
        return this;
    }
}
