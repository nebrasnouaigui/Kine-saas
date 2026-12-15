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

    /**
     * Mobile : la barre basse fixe peut recouvrir un bouton en bas de page (Selenium ne fait défiler que « au plus près ») : on centre d'abord la cible,
     * puis on clique (même remède que pour « Retirer »).
     */
    private void cliquerCentre(String id) {
        centrer(visible(id));
        cliquer(id);
    }

    private void centrer(WebElement e) {
        ((org.openqa.selenium.JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView({block:'center'})", e);
    }

    // ---- lot 2 : gestes, stepper, documents, fichier ----------------------------------------------------------------------------------------

    public boolean confirmerPresent() { return present("declaration-confirmer"); }
    public boolean deposerPresent() { return present("declaration-deposer"); }
    public boolean terminerPresent() { return present("declaration-terminer"); }
    public WebElement boutonConfirmer() { return visible("declaration-confirmer"); }
    public WebElement boutonDeposer() { return visible("declaration-deposer"); }
    public WebElement boutonTerminer() { return visible("declaration-terminer"); }

    /** Nombre de boutons PRINCIPAUX (confirmer, déposer, terminer, ajouter hors groupe « Autres actions ») : UN seul bouton principal par état. */
    public long boutonsPrincipaux() {
        return driver.findElements(By.cssSelector("[data-testid='prochaine-action'] button.principal")).size();
    }

    public boolean autresActionsPresent() { return present("autres-actions"); }

    /** Mobile : le groupe « Autres actions » est un {@code <details>} replié ; le clic tombe sur son résumé et le déplie. */
    public DeclarationDetailPage deplierAutresActions() {
        WebElement d = visible("autres-actions");
        if (!"true".equals(d.getDomProperty("open"))) {
            centrer(d);
            d.click();
        }
        attente.until(x -> "true".equals(visible("autres-actions").getDomProperty("open")));
        return this;
    }

    /** Le bouton « Ajouter des factures » est-il VISIBLE (affiché), et pas seulement présent dans le DOM (mobile : replié dans « Autres actions ») ? */
    public boolean ajouterVisible() {
        return driver.findElements(tid("declaration-ajouter")).stream().anyMatch(WebElement::isDisplayed);
    }

    public GesteDeclarationDialogPage ouvrirConfirmer() {
        cliquerCentre("declaration-confirmer");
        return new GesteDeclarationDialogPage(driver).attendreOuvert();
    }

    public GesteDeclarationDialogPage ouvrirDeposer() {
        cliquerCentre("declaration-deposer");
        return new GesteDeclarationDialogPage(driver).attendreOuvert();
    }

    public GesteDeclarationDialogPage ouvrirTerminer() {
        cliquerCentre("declaration-terminer");
        return new GesteDeclarationDialogPage(driver).attendreOuvert();
    }

    /** Attend le statut affiché (le rendu suit la réponse du serveur). */
    public DeclarationDetailPage attendreStatut(String libelle) {
        attente.until(d -> present("declaration-statut") && statut().equals(libelle));
        return this;
    }

    /** État d'une étape du stepper (data-etat : fait, en_cours, attente, bloque, a_venir). Codes : BROUILLON, CONFIRMEE, DEPOSEE, TERMINEE. */
    public String etatEtape(String code) {
        return visible("etape-" + code).getDomAttribute("data-etat");
    }

    /** Texte d'une étape du stepper, mot d'état et détail compris. */
    public String texteEtape(String code) {
        return texte("etape-" + code);
    }

    public List<String> codesEtapes() {
        return driver.findElements(By.cssSelector("[data-testid='etapes'] > li")).stream().map(e -> e.getAttribute("data-code")).toList();
    }

    public boolean documentsAffiches() { return present("declaration-documents"); }
    public WebElement lienRecap() { return visible("declaration-imprimer"); }
    public WebElement lienFactures() { return visible("declaration-factures-imprimables"); }
    public WebElement lienMemoires() { return visible("declaration-memoires-imprimables"); }
    public boolean lienFacturesPresent() { return present("declaration-factures-imprimables"); }
    public boolean lienMemoiresPresent() { return present("declaration-memoires-imprimables"); }

    public DeclarationDocumentsPage ouvrirRecap() {
        cliquerCentre("declaration-imprimer");
        return new DeclarationDocumentsPage(driver).attendreRecap();
    }

    public DeclarationDocumentsPage ouvrirFactures() {
        cliquerCentre("declaration-factures-imprimables");
        return new DeclarationDocumentsPage(driver).attendreFactures();
    }

    public DeclarationDocumentsPage ouvrirMemoires() {
        cliquerCentre("declaration-memoires-imprimables");
        return new DeclarationDocumentsPage(driver).attendreMemoires();
    }

    public WebElement boutonFichier() { return visible("declaration-fichier"); }
    public boolean fichierActif() { return boutonFichier().isEnabled(); }
    public String libelleFichier() { return texte("declaration-fichier"); }
    public String raisonFichier() { return texte("declaration-fichier-raison"); }

    /** Message de la déclaration dont un code DEC est affiché (confirmation) : le code seul, en LTR. */
    public boolean codeMessagePresent() { return present("declaration-message-code"); }
    public String codeMessage() { return texte("declaration-message-code"); }

    /** Attend que le message de la déclaration contienne ce texte. */
    public DeclarationDetailPage attendreMessageContient(String fragment) {
        attente.until(d -> present("declaration-message") && message().contains(fragment));
        return this;
    }

    /** Texte entier de la page (EXCEPTION de forme : la balise body) pour vérifier l'absence d'un mot interdit. */
    public String texteDeLaPage() {
        return driver.findElement(By.tagName("body")).getText();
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
