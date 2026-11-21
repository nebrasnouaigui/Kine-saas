package pages;

import org.openqa.selenium.WebDriver;

/** Dialogue « Accord de la CNAM ». */
public class AccordDialogPage extends BasePage {

    public AccordDialogPage(WebDriver driver) {
        super(driver);
    }

    public AccordDialogPage attendreOuvert() {
        visible("accord-titre");
        return this;
    }

    /** decision : ACCORDEE, REFUSEE ou EN_ATTENTE. */
    public AccordDialogPage choisir(String decision) {
        cliquer("accord-decision-" + decision);
        return this;
    }

    public AccordDialogPage saisirNombre(int n) {
        saisir("accord-nb", String.valueOf(n));
        return this;
    }

    public boolean champNombrePresent() { return present("accord-nb"); }
    public AccordDialogPage attendreErreurNombre() {
        visible("accord-nb-erreur");
        return this;
    }

    public boolean ouvert() { return present("accord-titre"); }
    public boolean erreurNombrePresente() { return present("accord-nb-erreur"); }
    public String erreurNombre() { return texte("accord-nb-erreur"); }

    public void valider() {
        cliquer("accord-valider");
    }

    public void attendreFerme() {
        attente.until(d -> !present("accord-titre"));
    }
}
