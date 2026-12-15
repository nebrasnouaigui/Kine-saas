package pages;

import org.openqa.selenium.WebDriver;

/** Écran /parametres : durée de séance par défaut du cabinet (KINE seulement) et fuseau (lecture seule). */
public class ParametresPage extends BasePage {

    public ParametresPage(WebDriver driver) {
        super(driver);
    }

    public ParametresPage ouvrir() {
        ouvrirUrl("/parametres");
        return attendreCharge();
    }

    public ParametresPage attendreCharge() {
        visible("parametres-titre");
        attente.until(d -> !visible("parametres-duree").getAttribute("value").isEmpty());
        return this;
    }

    public String duree() { return visible("parametres-duree").getAttribute("value"); }
    public String fuseau() { return texte("parametres-fuseau"); }
    public String aideDuree() { return texte("parametres-duree-aide"); }

    public ParametresPage saisirDuree(int minutes) {
        saisir("parametres-duree", String.valueOf(minutes));
        return this;
    }

    public ParametresPage enregistrer() {
        cliquer("parametres-enregistrer");
        return this;
    }

    public ParametresPage attendreEnregistre() {
        visible("parametres-message");
        return this;
    }

    /** Attend l'apparition de l'erreur (le rendu suit la réponse du serveur) : évite une course avec l'assertion. */
    public boolean erreurDureeAffichee() {
        try {
            visible("parametres-duree-erreur");
            return true;
        } catch (org.openqa.selenium.TimeoutException e) {
            return false;
        }
    }
    public boolean erreurAffichee() { return present("parametres-erreur"); }
}
