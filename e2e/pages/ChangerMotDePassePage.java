package pages;

import org.openqa.selenium.WebDriver;

public class ChangerMotDePassePage extends BasePage {

    public ChangerMotDePassePage(WebDriver driver) {
        super(driver);
    }

    public ChangerMotDePassePage attendreAffichee() {
        visible("mdp-form");
        return this;
    }

    public boolean messageObligatoireAffiche() {
        return present("mdp-obligatoire");
    }

    public ChangerMotDePassePage soumettre(String ancien, String nouveau) {
        saisir("mdp-ancien", ancien);
        saisir("mdp-nouveau", nouveau);
        cliquer("mdp-submit");
        return this;
    }

    /** Changement réussi : redirection vers l'accueil. */
    public ShellPage changer(String ancien, String nouveau) {
        soumettre(ancien, nouveau);
        attente.until(d -> !chemin().startsWith("/changer-mot-de-passe"));
        return new ShellPage(driver).attendreCharge();
    }

    public String messageErreur() {
        return texte("mdp-erreur");
    }
}
