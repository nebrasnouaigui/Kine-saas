package pages;

import org.openqa.selenium.WebDriver;

/** Écran /factures/:id (S6a T3) : facture ou avoir imprimable, filigranes, montants, actions. */
public class FacturePage extends BasePage {

    public FacturePage(WebDriver driver) {
        super(driver);
    }

    public FacturePage ouvrir(String id) {
        ouvrirUrl("/factures/" + id);
        return attendreCharge();
    }

    public FacturePage attendreCharge() {
        visible("facture-document");
        attente.until(d -> !present("facture-chargement"));
        return this;
    }

    /** Attend l'état d'erreur (404 uniforme, accès refusé) : le document n'est jamais affiché. */
    public FacturePage attendreErreur() {
        visible("facture-erreur");
        return this;
    }

    public boolean documentAffiche() { return present("facture-document"); }
    public boolean erreurAffichee() { return present("facture-erreur"); }
    public String erreur() { return texte("facture-erreur"); }

    public String type() { return texte("facture-type"); }
    public boolean titreEssaiPresent() { return present("facture-titre-essai"); }
    public String titreEssai() { return texte("facture-titre-essai"); }
    /** Titre complet (h1) : type et suffixe d'essai. */
    public String titreComplet() { return visible("facture-document").findElement(org.openqa.selenium.By.tagName("h1")).getText(); }
    public String numero() { return texte("facture-numero"); }
    public String dateEmission() { return texte("facture-date-emission"); }
    public String datePrestation() { return texte("facture-date-prestation"); }
    public String client() { return texte("facture-client"); }
    public String emetteurNom() { return texte("facture-emetteur-nom"); }
    public boolean emetteurAdressePresente() { return present("facture-emetteur-adresse"); }
    public String emetteurAdresse() { return texte("facture-emetteur-adresse"); }
    public boolean emetteurIfPresent() { return present("facture-emetteur-if"); }
    public String emetteurIf() { return texte("facture-emetteur-if"); }
    public String ht() { return texte("facture-ht"); }
    public String tva() { return texte("facture-tva"); }
    public String taux() { return texte("facture-taux"); }
    public String ttc() { return texte("facture-ttc"); }
    public boolean filigraneEssaiPresent() { return present("facture-filigrane-essai"); }
    public String filigraneEssai() { return texte("facture-filigrane-essai"); }
    public boolean filigraneAnnuleePresent() { return present("facture-filigrane-annulee"); }
    public String filigraneAnnulee() { return texte("facture-filigrane-annulee"); }
    public String motifAvoir() { return texte("facture-motif-avoir"); }
    public boolean motifAvoirPresent() { return present("facture-motif-avoir"); }
    public boolean origineLienPresent() { return present("facture-origine"); }
    public String mentions() { return texte("facture-mentions"); }
    public String mentionsProvisoires() { return texte("facture-mentions-provisoires"); }
    public boolean actionsPresentes() { return present("facture-actions"); }
    public boolean imprimerPresent() { return present("facture-imprimer"); }
    public boolean avoirPresent() { return present("facture-avoir"); }
    public boolean retourPresent() { return present("facture-retour"); }

    public boolean imprimerActif() { return visible("facture-imprimer").isEnabled(); }
    public boolean actionsAffichees() { return driver.findElement(tid("facture-actions")).isDisplayed(); }
    public boolean documentVisible() { return driver.findElement(tid("facture-document")).isDisplayed(); }
    public boolean filigraneEssaiAffiche() { return present("facture-filigrane-essai") && driver.findElement(tid("facture-filigrane-essai")).isDisplayed(); }

    public void cliquerImprimer() { cliquer("facture-imprimer"); }

    public AvoirDialogPage annulerParAvoir() {
        cliquer("facture-avoir");
        return new AvoirDialogPage(driver).attendreOuvert();
    }

    /** Suit le lien vers la facture d'origine depuis un avoir ; attend que la page affichée ne soit plus un avoir. */
    public FacturePage suivreOrigine() {
        cliquer("facture-origine");
        attente.until(d -> !present("facture-motif-avoir"));
        return attendreCharge();
    }

    /** Texte entier de la page : sert aux contrôles de confidentialité (absence de données). */
    public String texteComplet() { return driver.findElement(org.openqa.selenium.By.tagName("body")).getText(); }
}
