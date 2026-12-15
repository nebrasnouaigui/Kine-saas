package pages;

import org.openqa.selenium.WebDriver;

/** Dialogue « Modifier la durée de cette séance » (durée par séance). */
public class DureeDialogPage extends BasePage {

    public DureeDialogPage(WebDriver driver) {
        super(driver);
    }

    public DureeDialogPage attendreOuvert() {
        visible("duree-titre");
        return this;
    }

    public String aide() { return texte("duree-aide"); }
    public DureeDialogPage choisirRapide(int minutes) { cliquer("duree-rapide-" + minutes); return this; }
    public DureeDialogPage saisirDuree(int minutes) { saisir("duree-valeur", String.valueOf(minutes)); return this; }
    public String valeur() { return visible("duree-valeur").getAttribute("value"); }
    public void valider() { cliquer("duree-valider"); }
    public boolean erreurChampAffichee() { return present("duree-valeur-erreur"); }
    public String erreurChamp() { return texte("duree-valeur-erreur"); }
    public boolean erreurAffichee() { return present("duree-erreur"); }
    public String erreur() { return texte("duree-erreur"); }

    public void attendreFerme() {
        attente.until(d -> !present("duree-titre"));
    }
}
