package pages;

import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

/**
 * Dialogue des gestes IRRÉVERSIBLES de la déclaration (S7a lot 2) : Confirmer, Déposer (jour du dépôt), Terminer. Un seul composant pour les trois gestes ;
 * le titre et le libellé du bouton disent le geste. Sélecteurs par data-testid uniquement.
 */
public class GesteDeclarationDialogPage extends BasePage {

    public GesteDeclarationDialogPage(WebDriver driver) {
        super(driver);
    }

    public GesteDeclarationDialogPage attendreOuvert() {
        visible("geste-titre");
        visible("geste-confirmer");
        return this;
    }

    public GesteDeclarationDialogPage attendreFerme() {
        attente.until(d -> !present("geste-titre"));
        return this;
    }

    public boolean ouvert() { return present("geste-titre"); }
    public String titre() { return texte("geste-titre"); }
    public String explication() { return texte("geste-explication"); }
    public String irreversible() { return texte("geste-irreversible"); }
    public boolean codePresent() { return present("geste-code"); }
    public String code() { return texte("geste-code"); }
    public String libelleConfirmer() { return texte("geste-confirmer"); }
    public String libelleAnnuler() { return texte("geste-annuler"); }
    public WebElement boutonConfirmer() { return visible("geste-confirmer"); }
    public WebElement boutonAnnuler() { return visible("geste-annuler"); }
    public boolean confirmerActif() { return visible("geste-confirmer").isEnabled(); }

    public void confirmer() { cliquer("geste-confirmer"); }
    public void annuler() { cliquer("geste-annuler"); }

    // ---- jour du dépôt ----------------------------------------------------------------------------------------------------------------------

    public boolean dateAffichee() { return present("geste-date"); }
    /** Valeur du champ date, au format de l'API (yyyy-MM-dd). */
    public String date() { return visible("geste-date").getDomProperty("value"); }
    public String dateMin() { return visible("geste-date").getDomAttribute("min"); }
    public String dateMax() { return visible("geste-date").getDomAttribute("max"); }
    public String aideDate() { return texte("geste-date-aide"); }
    public boolean erreurDateAffichee() { return present("geste-date-erreur"); }
    public String erreurDate() { return texte("geste-date-erreur"); }

    /**
     * Pose un jour (yyyy-MM-dd) dans le champ natif {@code type="date"} : la saisie au clavier dépend de la langue du navigateur, on affecte donc la valeur
     * par le setter natif puis on déclenche {@code input} et {@code change} (le formulaire Angular les écoute).
     */
    public GesteDeclarationDialogPage poserDate(String jourIso) {
        WebElement champ = visible("geste-date");
        ((JavascriptExecutor) driver).executeScript(
                "const e = arguments[0];"
                        + "Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set.call(e, arguments[1]);"
                        + "e.dispatchEvent(new Event('input', {bubbles: true})); e.dispatchEvent(new Event('change', {bubbles: true}));",
                champ, jourIso);
        attente.until(d -> jourIso.equals(date()));
        return this;
    }

    // ---- refus du serveur, dans le dialogue -------------------------------------------------------------------------------------------------

    public GesteDeclarationDialogPage attendreErreur() {
        visible("geste-erreur");
        return this;
    }

    public boolean erreurAffichee() { return present("geste-erreur"); }
    public String texteErreur() { return texte("geste-erreur"); }
    public String codeErreur() { return codeDe("geste-erreur"); }

    /** Identifiants des factures listées par DECLARATION_INCOMPLETE. */
    public List<String> facturesIncompletes() {
        return driver.findElements(By.cssSelector("li[data-testid^='geste-incomplete-']")).stream()
                .map(e -> e.getAttribute("data-testid").substring("geste-incomplete-".length())).toList();
    }

    public String texteIncomplete(String factureId) { return texte("geste-incomplete-" + factureId); }
}
