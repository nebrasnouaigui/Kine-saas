package pages;

import org.openqa.selenium.WebDriver;

/** Confirmation « Séance hors accord ». */
public class HorsAccordDialogPage extends BasePage {

    public HorsAccordDialogPage(WebDriver driver) {
        super(driver);
    }

    public HorsAccordDialogPage attendreOuvert() {
        visible("hors-accord-titre");
        return this;
    }

    public boolean ouvert() { return present("hors-accord-titre"); }
    public String titre() { return texte("hors-accord-titre"); }
    public String message() { return texte("hors-accord-message"); }

    public void confirmer() { cliquer("hors-accord-confirmer"); }
    public void annuler() { cliquer("hors-accord-annuler"); }

    public void attendreFerme() {
        attente.until(d -> !present("hors-accord-titre"));
    }
}
