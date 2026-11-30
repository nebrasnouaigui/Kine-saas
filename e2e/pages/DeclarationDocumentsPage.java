package pages;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.print.PrintOptions;
import org.openqa.selenium.PrintsPage;

/**
 * Les trois documents imprimables d'une déclaration (S7a lot 2) : déclaration récapitulative (/declarations/:id/imprimer), factures en lot
 * (/factures-imprimables) et mémoires de séances en lot (/memoires-imprimables). Dans un lot, les data-testid du document se RÉPÈTENT (D-188) : on cadre
 * toujours par le conteneur {@code lot-facture-<id>} ou {@code lot-memoire-<index>}. Sélecteurs par data-testid uniquement (CSS composés sur ces préfixes).
 */
public class DeclarationDocumentsPage extends BasePage {
    private static final Pattern PAGE_PDF = Pattern.compile("/Type\\s*/Page(?![s\\w])");

    public DeclarationDocumentsPage(WebDriver driver) {
        super(driver);
    }

    // ---- déclaration récapitulative ---------------------------------------------------------------------------------------------------------

    public DeclarationDocumentsPage ouvrirRecap(String id) {
        ouvrirUrl("/declarations/" + id + "/imprimer");
        return attendreRecap();
    }

    public DeclarationDocumentsPage attendreRecap() {
        attente.until(d -> !present("decl-doc-chargement") && (present("decl-doc") || present("decl-doc-erreur")));
        return this;
    }

    public boolean recapAffiche() { return present("decl-doc"); }
    public boolean recapErreur() { return present("decl-doc-erreur"); }
    public String recapTitre() { return texte("decl-doc-titre"); }
    public String recapCode() { return texte("decl-doc-code"); }
    public boolean recapCodePresent() { return present("decl-doc-code"); }
    public String recapStatut() { return texte("decl-doc-statut"); }
    public String recapBureau() { return texte("decl-doc-bureau"); }
    public boolean recapDepotPresent() { return present("decl-doc-depot"); }
    public String recapDepot() { return texte("decl-doc-depot"); }
    public String recapNb() { return texte("decl-doc-nb"); }
    public String recapTtc() { return texte("decl-doc-ttc"); }
    public String recapHt() { return texte("decl-doc-ht"); }
    public String recapTva() { return texte("decl-doc-tva"); }
    public String recapNotice() { return texte("decl-doc-notice"); }
    public WebElement boutonImprimerRecap() { return visible("decl-doc-imprimer"); }
    public WebElement lienRetourRecap() { return visible("decl-doc-retour"); }

    public List<String> recapLignes() {
        return driver.findElements(By.cssSelector("tr[data-testid^='decl-doc-ligne-']")).stream()
                .map(e -> e.getAttribute("data-testid").substring("decl-doc-ligne-".length())).toList();
    }

    // ---- factures en lot --------------------------------------------------------------------------------------------------------------------

    public DeclarationDocumentsPage ouvrirFactures(String id) {
        ouvrirUrl("/declarations/" + id + "/factures-imprimables");
        return attendreFactures();
    }

    public DeclarationDocumentsPage attendreFactures() {
        attente.until(d -> !present("lot-factures-chargement") && (present("lot-factures") || present("lot-factures-erreur") || present("lot-factures-vide")));
        return this;
    }

    public boolean facturesAffichees() { return present("lot-factures"); }
    public boolean facturesErreur() { return present("lot-factures-erreur"); }
    public String facturesResume() { return texte("lot-factures-resume"); }
    public String facturesTotal() { return texte("lot-factures-total"); }
    public WebElement boutonImprimerFactures() { return visible("lot-factures-imprimer"); }

    /** Identifiants des factures du lot, dans l'ordre affiché (les conteneurs {@code lot-facture-<uuid>}). */
    public List<String> facturesDuLot() {
        return driver.findElements(By.cssSelector("[data-testid^='lot-facture-']")).stream()
                .map(e -> e.getAttribute("data-testid").substring("lot-facture-".length()))
                .filter(s -> s.matches("[0-9a-f-]{36}")).toList();
    }

    /** Texte d'un élément du document d'UNE facture du lot (cadré par {@code lot-facture-<id>}). */
    public String texteDansFacture(String factureId, String testid) {
        return driver.findElement(By.cssSelector("[data-testid='lot-facture-" + factureId + "'] [data-testid='" + testid + "']")).getText();
    }

    public WebElement conteneurFacture(String factureId) {
        return driver.findElement(tid("lot-facture-" + factureId));
    }

    // ---- mémoires en lot --------------------------------------------------------------------------------------------------------------------

    public DeclarationDocumentsPage ouvrirMemoires(String id) {
        ouvrirUrl("/declarations/" + id + "/memoires-imprimables");
        return attendreMemoires();
    }

    public DeclarationDocumentsPage attendreMemoires() {
        attente.until(d -> !present("lot-memoires-chargement") && (present("lot-memoires") || present("lot-memoires-erreur") || present("lot-memoires-vide")));
        return this;
    }

    public boolean memoiresAffiches() { return present("lot-memoires"); }
    public boolean memoiresErreur() { return present("lot-memoires-erreur"); }
    public String memoiresResume() { return texte("lot-memoires-resume"); }
    public WebElement boutonImprimerMemoires() { return visible("lot-memoires-imprimer"); }

    public int nombreMemoires() {
        return driver.findElements(By.cssSelector("[data-testid^='lot-memoire-']")).stream()
                .filter(e -> e.getAttribute("data-testid").matches("lot-memoire-\\d+")).toList().size();
    }

    /** Texte d'un élément du mémoire d'INDEX donné (l'ordre est celui du serveur : un identifiant de PEC manque au contrat, D-188). */
    public String texteDansMemoire(int index, String testid) {
        return driver.findElement(By.cssSelector("[data-testid='lot-memoire-" + index + "'] [data-testid='" + testid + "']")).getText();
    }

    public int seancesDuMemoire(int index) {
        return driver.findElements(By.cssSelector("[data-testid='lot-memoire-" + index + "'] [data-testid='memoire-seance']")).size();
    }

    // ---- impression -------------------------------------------------------------------------------------------------------------------------

    /**
     * Remplace {@code window.print} par un compteur (la boîte d'impression du navigateur ne se pilote pas) : le clic sur « Imprimer » doit l'appeler une
     * fois. À appeler AVANT le clic.
     */
    public DeclarationDocumentsPage espionnerImpression() {
        ((JavascriptExecutor) driver).executeScript("window.__impressions = 0; window.print = function () { window.__impressions++; };");
        return this;
    }

    public long impressionsDemandees() {
        return ((Number) ((JavascriptExecutor) driver).executeScript("return window.__impressions || 0")).longValue();
    }

    /**
     * Nombre de pages du document tel que le navigateur l'imprimerait (PDF de la page courante en média « print » : les règles {@code @media print} et
     * {@code break-after: page} s'appliquent). Compte les objets {@code /Type /Page} du PDF.
     */
    public int pagesImprimees() {
        String base64 = ((PrintsPage) driver).print(new PrintOptions()).getContent();
        String pdf = new String(Base64.getDecoder().decode(base64), StandardCharsets.ISO_8859_1);
        Matcher m = PAGE_PDF.matcher(pdf);
        int n = 0;
        while (m.find()) n++;
        return n;
    }

    /** Texte entier de la page (pour vérifier l'absence d'un mot ou d'une donnée interdits). EXCEPTION de forme : la balise body. */
    public String texteDeLaPage() {
        return driver.findElement(By.tagName("body")).getText();
    }
}
