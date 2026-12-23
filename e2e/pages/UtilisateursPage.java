package pages;

import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

public class UtilisateursPage extends BasePage {

    public UtilisateursPage(WebDriver driver) {
        super(driver);
    }

    public UtilisateursPage attendreCharge() {
        visible("utilisateurs-table");
        attente.until(d -> !present("utilisateurs-chargement"));
        return this;
    }

    /** Ouvre la boîte de dialogue, remplit et soumet ; ne présume pas du résultat. */
    public UtilisateursPage soumettreCreation(String nom, String prenom, String email, String mdpTemporaire) {
        cliquer("utilisateur-creer");
        visible("creation-form");
        saisir("creation-nom", nom);
        saisir("creation-prenom", prenom);
        saisir("creation-email", email);
        saisir("creation-mdp", mdpTemporaire);
        cliquer("creation-submit");
        return this;
    }

    /** Création réussie : la boîte se ferme et la ligne apparaît. */
    public UtilisateursPage creerSecretaire(String nom, String prenom, String email, String mdpTemporaire) {
        soumettreCreation(nom, prenom, email, mdpTemporaire);
        attente.until(d -> !present("creation-form"));
        attendreLigne(email);
        return this;
    }

    public void attendreLigne(String email) {
        visible("utilisateur-" + email);
    }

    public boolean ligneAffichee(String email) {
        return present("utilisateur-" + email);
    }

    /** E-mails de toutes les lignes affichées (lignes de tableau uniquement). */
    public List<String> emails() {
        return driver.findElements(By.cssSelector("tr[data-testid^='utilisateur-']")).stream()
                .map(e -> e.getAttribute("data-testid").substring("utilisateur-".length())).toList();
    }

    public String statut(String email) {
        return texte("statut-" + email);
    }

    public void attendreStatutContient(String email, String fragment) {
        attente.ignoring(org.openqa.selenium.StaleElementReferenceException.class).until(d -> {
            List<WebElement> l = d.findElements(tid("statut-" + email));
            return !l.isEmpty() && l.get(0).getText().contains(fragment);
        });
    }

    public void basculerActivation(String email) {
        cliquer("toggle-" + email);
    }

    public void deverrouiller(String email) {
        cliquer("deverrouiller-" + email);
    }

    public boolean boutonDeverrouillerAffiche(String email) {
        return present("deverrouiller-" + email);
    }

    public boolean emailDejaUtiliseAffiche() {
        return present("creation-email-pris");
    }

    public boolean dialogueOuvert() {
        return present("creation-form");
    }

    public String erreurCreation() {
        return texte("creation-erreur");
    }
}
