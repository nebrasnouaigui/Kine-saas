package pages;

import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

/** Écran /declarations/:id (S7a lot 1) : titre, statut, résumé (valeurs du serveur), lignes, ajout, retrait, changement de bureau. */
public class DeclarationDetailPage extends BasePage {

    public DeclarationDetailPage(WebDriver driver) {
        super(driver);
    }

    public DeclarationDetailPage ouvrir(String id) {
        ouvrirUrl("/declarations/" + id);
        return attendreCharge();
    }

    public DeclarationDetailPage attendreCharge() {
        visible("declaration-titre");
        attente.until(d -> !present("declaration-chargement"));
        return this;
    }

    /** Attend l'état « introuvable » (404 uniforme) : jamais le détail. */
    public DeclarationDetailPage attendreIntrouvable() {
        visible("declaration-introuvable");
        return this;
    }

    public boolean introuvableAffiche() { return present("declaration-introuvable"); }
    public boolean titrePresent() { return present("declaration-titre"); }
    public String titre() { return texte("declaration-titre"); }
    public String statut() { return texte("declaration-statut"); }
    public String bureau() { return texte("declaration-bureau"); }
    public boolean avertissementBureauAffiche() { return present("declaration-avertissement-bureau"); }
    public String nbFactures() { return texte("declaration-resume-nb"); }
    public String ttc() { return texte("declaration-resume-ttc"); }
    public String ht() { return texte("declaration-resume-ht"); }
    public String tva() { return texte("declaration-resume-tva"); }
    public String compteur() { return texte("declaration-compteur"); }
    public boolean messageAffiche() { return present("declaration-message"); }
    public String message() { return texte("declaration-message"); }
    public boolean erreurAffichee() { return present("declaration-erreur"); }
    public boolean videAffiche() { return present("declaration-lignes-vide"); }
    public boolean figeeAffichee() { return present("declaration-figee"); }
    public boolean ajouterPresent() { return present("declaration-ajouter"); }
    public boolean changerBureauPresent() { return present("declaration-changer-bureau"); }
    public WebElement boutonAjouter() { return visible("declaration-ajouter"); }

    /** Factures listées (tableau en bureau, cartes en mobile). */
    public List<String> factures() {
        return driver.findElements(By.cssSelector("tr[data-testid^='declaration-ligne-'], li[data-testid^='declaration-carte-']")).stream()
                .map(e -> e.getAttribute("data-testid").replaceFirst("^declaration-(ligne|carte)-", "")).toList();
    }

    public String texteFacture(String factureId) {
        return driver.findElement(By.cssSelector("[data-testid='declaration-ligne-" + factureId + "'], [data-testid='declaration-carte-" + factureId + "']")).getText();
    }

    public boolean retirerPresent(String factureId) { return present("declaration-retirer-" + factureId); }
    public WebElement boutonRetirer(String factureId) { return visible("declaration-retirer-" + factureId); }

    public DeclarationDetailPage retirer(String factureId) {
        // mobile : la barre basse fixe peut recouvrir un bouton en bas d'écran (Selenium ne fait défiler que « au plus près ») : on centre d'abord
        ((org.openqa.selenium.JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView({block:'center'})", visible("declaration-retirer-" + factureId));
        cliquer("declaration-retirer-" + factureId);
        return this;
    }

    public AjouterFacturesDialogPage ajouter() {
        cliquer("declaration-ajouter");
        return new AjouterFacturesDialogPage(driver).attendreOuvert();
    }

    public BureauDeclarationDialogPage changerBureau() {
        cliquer("declaration-changer-bureau");
        return new BureauDeclarationDialogPage(driver).attendreOuvert();
    }

    /** Attend que le nombre de lignes affichées soit celui voulu (le rendu suit la réponse du serveur). */
    public DeclarationDetailPage attendreNombre(int n) {
        attente.until(d -> factures().size() == n);
        return this;
    }

    /** Identifiant de la déclaration lu dans l'URL /declarations/:id. */
    public String idDeLUrl() {
        String p = chemin();
        return p.substring(p.lastIndexOf('/') + 1);
    }
}
