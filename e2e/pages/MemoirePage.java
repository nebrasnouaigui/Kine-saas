package pages;

import java.util.List;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

/** Écran /pec/:id/memoire (S6b T1) : mémoire de séances imprimable. */
public class MemoirePage extends BasePage {

    public MemoirePage(WebDriver driver) {
        super(driver);
    }

    public MemoirePage ouvrir(String pecId) {
        ouvrirUrl("/pec/" + pecId + "/memoire");
        return attendreCharge();
    }

    /** Attend le document, l'erreur, ou un renvoi hors de la route (garde de permission). */
    public MemoirePage attendreCharge() {
        attente.until(d -> !present("memoire-chargement") && (present("memoire-document") || present("memoire-erreur") || !chemin().endsWith("/memoire")));
        return this;
    }

    /** Texte du seul document mémoire (cadre {@code memoire-document}) : comparable au même mémoire dans un lot. */
    public String texteDocument() { return visible("memoire-document").getText(); }

    public boolean documentAffiche() { return present("memoire-document"); }
    public boolean erreurAffichee() { return present("memoire-erreur"); }
    public String erreur() { return texte("memoire-erreur"); }
    public String titre() { return texte("memoire-titre"); }
    public String cabinet() { return texte("memoire-cabinet"); }
    public String patient() { return texte("memoire-patient"); }
    public String pecCode() { return texte("memoire-pec-code"); }
    public String praticien() { return texte("memoire-praticien"); }
    public String frequence() { return texte("memoire-frequence"); }
    public String nombre() { return texte("memoire-nombre"); }
    public String premiere() { return texte("memoire-premiere"); }
    public String derniere() { return texte("memoire-derniere"); }
    public String notice() { return texte("memoire-notice"); }
    public boolean horsAccordPresent() { return present("memoire-hors-accord"); }
    public String horsAccord() { return texte("memoire-hors-accord"); }
    public boolean videPresent() { return present("memoire-vide"); }
    public boolean imprimerPresent() { return present("memoire-imprimer"); }
    public boolean imprimerActif() { return visible("memoire-imprimer").isEnabled(); }
    public void cliquerImprimer() { cliquer("memoire-imprimer"); }
    public void retour() { cliquer("memoire-retour"); }

    /** Dates affichées (dd/MM/yyyy), dans l'ordre des lignes. */
    public List<String> dates() {
        return trouver("memoire-seance").stream().map(e -> e.findElements(org.openqa.selenium.By.tagName("td")).get(1).getText()).toList();
    }

    public List<String> numeros() {
        return trouver("memoire-seance").stream().map(e -> e.findElements(org.openqa.selenium.By.tagName("td")).get(0).getText()).toList();
    }

    /** Élément affiché ou non selon le média courant (utile avec le média print émulé). */
    public boolean visibleParId(String testid) {
        List<WebElement> l = driver.findElements(tid(testid));
        return !l.isEmpty() && l.get(0).isDisplayed();
    }
}
