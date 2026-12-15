package pages;

import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

/** Écran /encaissements/:id (S6a T4 à T8) : résumé, paiements, annulation, correction, régularisation. */
public class EncaissementDetailPage extends BasePage {

    public EncaissementDetailPage(WebDriver driver) {
        super(driver);
    }

    public EncaissementDetailPage ouvrir(String id) {
        ouvrirUrl("/encaissements/" + id);
        return attendreCharge();
    }

    /** Résumé affiché ou erreur ; chargement terminé. */
    public EncaissementDetailPage attendreCharge() {
        attente.until(d -> !present("detail-enc-chargement") && (present("detail-enc-resume") || present("detail-enc-erreur")));
        return this;
    }

    public EncaissementDetailPage attendreErreur() { visible("detail-enc-erreur"); return this; }
    public boolean resumeAffiche() { return present("detail-enc-resume"); }
    public boolean erreurAffichee() { return present("detail-enc-erreur"); }
    public String erreur() { return texte("detail-enc-erreur"); }
    public String patient() { return texte("detail-enc-patient"); }
    public String statut() { return texte("detail-enc-statut"); }
    public String tarif() { return texte("detail-enc-tarif"); }
    public boolean partCnamAffichee() { return present("detail-enc-part-cnam"); }
    public String partCnam() { return texte("detail-enc-part-cnam"); }
    public String reste() { return texte("detail-enc-reste"); }
    public String paye() { return texte("detail-enc-paye"); }
    public String solde() { return texte("detail-enc-solde"); }
    public boolean messageAffiche() { return present("detail-enc-message"); }
    public String message() { return texte("detail-enc-message"); }
    public EncaissementDetailPage attendreMessage() { visible("detail-enc-message"); return this; }
    public boolean regularisationAffichee() { return present("detail-enc-regularisation"); }
    public String regularisation() { return texte("detail-enc-regularisation"); }
    public boolean correctionBloqueeAffichee() { return present("detail-enc-correction-bloquee"); }
    public boolean corrigerPresent() { return present("detail-enc-corriger"); }
    public boolean aucunPaiementAffiche() { return present("detail-enc-aucun-paiement"); }
    public boolean imprimerRecuPresent() { return present("detail-imprimer-recu"); }
    public boolean imprimerFacturePresent() { return present("detail-imprimer-facture"); }
    public boolean voirFacturePresent() { return present("detail-enc-facture"); }
    public boolean factureCnamPresente() { return present("detail-enc-facture-cnam"); }
    public String factureCnam() { return texte("detail-enc-facture-cnam"); }
    public boolean factureCnamLienPresent() { return present("detail-enc-facture-cnam-lien"); }

    /** Attend que le solde affiché (sans espaces) vaille la valeur (ex. « 0,000DT »). */
    public EncaissementDetailPage attendreSolde(String sansEspaces) {
        attente.until(d -> {
            try { return solde().replaceAll("[\\s\\u00a0\\u202f]", "").equals(sansEspaces); } catch (RuntimeException e) { return false; }
        });
        return this;
    }

    public List<WebElement> lignesPaiement() {
        return driver.findElements(By.cssSelector("li[data-testid^='paiement-ligne-']"));
    }

    public EncaissementDetailPage attendreLignes(int n) {
        attente.until(d -> lignesPaiement().size() == n);
        return this;
    }

    public String idPaiement(int index) {
        return lignesPaiement().get(index).getAttribute("data-testid").substring("paiement-ligne-".length());
    }

    public String textePaiement(String paiementId) { return texte("paiement-ligne-" + paiementId); }
    public boolean annulePresent(String paiementId) { return present("paiement-annule-" + paiementId); }
    public boolean annulerPresent(String paiementId) { return present("paiement-annuler-" + paiementId); }
    public boolean recuPresent(String paiementId) { return present("paiement-recu-" + paiementId); }
    public boolean aucuneActionAnnuler() { return trouver("paiement-annuler-").isEmpty(); }

    public AnnulerPaiementDialogPage annuler(String paiementId) {
        cliquer("paiement-annuler-" + paiementId);
        return new AnnulerPaiementDialogPage(driver).attendreOuvert();
    }

    public RecuPage voirRecu(String paiementId) {
        cliquer("paiement-recu-" + paiementId);
        attendreUrlContient("/recus/");
        return new RecuPage(driver).attendreCharge();
    }

    public RecuPage imprimerRecu() {
        cliquer("detail-imprimer-recu");
        attendreUrlContient("/recus/");
        return new RecuPage(driver).attendreCharge();
    }

    public FacturePage imprimerFacture() {
        cliquer("detail-imprimer-facture");
        attendreUrlContient("/factures/");
        return new FacturePage(driver).attendreCharge();
    }

    public FacturePage voirFacture() {
        cliquer("detail-enc-facture");
        attendreUrlContient("/factures/");
        return new FacturePage(driver).attendreCharge();
    }

    public CorrigerDialogPage corriger() {
        cliquer("detail-enc-corriger");
        return new CorrigerDialogPage(driver).attendreOuvert();
    }

    public PaiementFormPage paiement() { return new PaiementFormPage(driver); }
}
