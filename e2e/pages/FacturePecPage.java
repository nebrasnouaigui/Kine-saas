package pages;

import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;

/** Écran /factures-pec/:id (S6b T3 et T5) : facture CNAM ou avoir imprimable, filigranes, lignes, actions. */
public class FacturePecPage extends BasePage {

    public FacturePecPage(WebDriver driver) {
        super(driver);
    }

    public FacturePecPage ouvrir(String id) {
        ouvrirUrl("/factures-pec/" + id);
        return attendreCharge();
    }

    public FacturePecPage attendreCharge() {
        visible("facture-pec-document");
        attente.until(d -> !present("facture-pec-chargement"));
        return this;
    }

    /** Attend l'état d'erreur (404 uniforme) ou un renvoi hors de la route (garde de permission) : le document n'est jamais affiché. */
    public FacturePecPage attendreErreur() {
        attente.until(d -> present("facture-pec-erreur") || !chemin().startsWith("/factures-pec/"));
        return this;
    }

    public boolean documentAffiche() { return present("facture-pec-document"); }
    public boolean erreurAffichee() { return present("facture-pec-erreur"); }
    public String erreur() { return texte("facture-pec-erreur"); }
    public String type() { return texte("facture-pec-type"); }
    public boolean titreEssaiPresent() { return present("facture-pec-titre-essai"); }
    public String titreEssai() { return texte("facture-pec-titre-essai"); }
    public String titreComplet() { return visible("facture-pec-document").findElement(By.tagName("h1")).getText(); }
    public String numero() { return texte("facture-pec-numero"); }
    public String dateEmission() { return texte("facture-pec-date-emission"); }
    public String client() { return texte("facture-pec-client"); }
    public String pecCode() { return texte("facture-pec-pec"); }
    public String praticien() { return texte("facture-pec-praticien"); }
    public String periode() { return texte("facture-pec-periode"); }
    public String nbSeances() { return texte("facture-pec-nb-seances"); }
    public String base() { return texte("facture-pec-base"); }
    public String ht() { return texte("facture-pec-ht"); }
    public String tva() { return texte("facture-pec-tva"); }
    public String taux() { return texte("facture-pec-taux"); }
    public String ttc() { return texte("facture-pec-ttc"); }
    public boolean filigraneEssaiPresent() { return present("facture-pec-filigrane-essai"); }
    public String filigraneEssai() { return texte("facture-pec-filigrane-essai"); }
    public boolean filigraneAnnuleePresent() { return present("facture-pec-filigrane-annulee"); }
    public String filigraneAnnulee() { return texte("facture-pec-filigrane-annulee"); }
    public boolean motifAvoirPresent() { return present("facture-pec-motif-avoir"); }
    public String motifAvoir() { return texte("facture-pec-motif-avoir"); }
    public boolean origineLienPresent() { return present("facture-pec-origine"); }
    public boolean sansLignePresent() { return present("facture-pec-sans-ligne"); }
    public String mentions() { return texte("facture-pec-mentions"); }
    public String mentionsProvisoires() { return texte("facture-pec-mentions-provisoires"); }
    public boolean actionsPresentes() { return present("facture-pec-actions"); }
    public boolean imprimerPresent() { return present("facture-pec-imprimer"); }
    public boolean avoirPresent() { return present("facture-pec-avoir"); }
    public boolean nouvellePresente() { return present("facture-pec-nouvelle"); }
    public boolean retourPresent() { return present("facture-pec-retour"); }
    public boolean actionsAffichees() { return driver.findElement(tid("facture-pec-actions")).isDisplayed(); }
    public boolean documentVisible() { return driver.findElement(tid("facture-pec-document")).isDisplayed(); }
    public boolean filigraneEssaiAffiche() { return present("facture-pec-filigrane-essai") && driver.findElement(tid("facture-pec-filigrane-essai")).isDisplayed(); }

    public List<String> lignes() { return trouver("facture-pec-ligne").stream().map(e -> e.getText()).toList(); }
    public void cliquerImprimer() { cliquer("facture-pec-imprimer"); }

    /** Ouvre le dialogue d'avoir (composant S6a partagé). */
    public AvoirDialogPage annulerParAvoir() {
        cliquer("facture-pec-avoir");
        return new AvoirDialogPage(driver).attendreOuvert();
    }

    public FacturationPecPage nouvelleFacture() {
        cliquer("facture-pec-nouvelle");
        return new FacturationPecPage(driver).attendreApercu();
    }

    public FacturePecPage suivreOrigine() {
        // le data-testid est sur le paragraphe : le lien est son seul element a (aucun testid propre)
        attente.until(d -> d.findElements(By.cssSelector("[data-testid='facture-pec-origine'] a")).size() == 1);
        driver.findElement(By.cssSelector("[data-testid='facture-pec-origine'] a")).click();
        attente.until(d -> !present("facture-pec-motif-avoir"));
        return attendreCharge();
    }

    /** Texte du seul document facture (cadre {@code facture-pec-document}), sans les actions ni le menu : comparable à la même facture dans un lot. */
    public String texteDocument() { return visible("facture-pec-document").getText(); }

    public String texteComplet() { return driver.findElement(By.tagName("body")).getText(); }
}
