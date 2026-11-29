package pages;

import org.openqa.selenium.WebDriver;

/** Boîte « Nouvelle déclaration » / « Changer le bureau » (S7a lot 1) : le sélecteur de bureau CNAM est celui de la PEC (S4-18). */
public class BureauDeclarationDialogPage extends BasePage {

    public BureauDeclarationDialogPage(WebDriver driver) {
        super(driver);
    }

    public BureauDeclarationDialogPage attendreOuvert() {
        visible("bureau-dialog-titre");
        return this;
    }

    public String titre() { return texte("bureau-dialog-titre"); }

    /** Bureau de la liste (tape la recherche, attend l'option, la choisit). */
    public BureauDeclarationDialogPage choisirDeLaListe(String recherche, String code) {
        saisir("bureau-cnam-input", recherche);
        visible("bureau-cnam-option-" + code);
        cliquer("bureau-cnam-option-" + code);
        return this;
    }

    /** Code saisi librement (hors liste : avertissement non bloquant). */
    public BureauDeclarationDialogPage saisirLibre(String code) {
        saisir("bureau-cnam-input", code);
        return this;
    }

    public void confirmer() { cliquer("bureau-dialog-confirmer"); }
    public void abandonner() { cliquer("bureau-dialog-abandonner"); }
    public boolean erreurChampAffichee() { return present("bureau-dialog-erreur"); }
    public boolean erreurMetierAffichee() { return present("bureau-dialog-erreur-metier"); }
    public String codeErreurMetier() { return codeDe("bureau-dialog-erreur-metier"); }

    public BureauDeclarationDialogPage attendreFerme() {
        attente.until(d -> !present("bureau-dialog-titre"));
        return this;
    }
}
