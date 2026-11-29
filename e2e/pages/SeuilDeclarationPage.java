package pages;

import org.openqa.selenium.WebDriver;

/** Champ « seuil d'alerte de déclaration » de /parametres (S7a lot 1, KINE seulement). */
public class SeuilDeclarationPage extends BasePage {

    public SeuilDeclarationPage(WebDriver driver) {
        super(driver);
    }

    public SeuilDeclarationPage ouvrir() {
        ouvrirUrl("/parametres");
        visible("parametres-titre");
        attente.until(d -> !visible("parametres-seuil-declaration").getAttribute("value").isEmpty());
        return this;
    }

    public String seuil() { return visible("parametres-seuil-declaration").getAttribute("value"); }
    public boolean champPresent() { return present("parametres-seuil-declaration"); }
    public String aide() { return texte("parametres-seuil-declaration-aide"); }

    public SeuilDeclarationPage saisirSeuil(int valeur) {
        saisir("parametres-seuil-declaration", String.valueOf(valeur));
        return this;
    }

    public SeuilDeclarationPage enregistrer() {
        cliquer("parametres-enregistrer");
        return this;
    }

    public SeuilDeclarationPage attendreEnregistre() {
        visible("parametres-message");
        return this;
    }

    public SeuilDeclarationPage attendreErreurChamp() {
        visible("parametres-seuil-declaration-erreur");
        return this;
    }

    public boolean messageEnregistreAffiche() { return present("parametres-message"); }
}
