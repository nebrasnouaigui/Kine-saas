package pages;

import org.openqa.selenium.WebDriver;

/** Dialogue « Encaisser la séance » (S6a T2/T3) : étape 1 le tarif, étape 2 le résumé calculé par le serveur et le document remis. */
public class EncaissementDialogPage extends BasePage {

    public EncaissementDialogPage(WebDriver driver) {
        super(driver);
    }

    public EncaissementDialogPage attendreOuvert() {
        visible("encaissement-titre");
        return this;
    }

    public String titre() { return texte("encaissement-titre"); }
    public String patient() { return texte("encaissement-patient"); }
    public String seance() { return texte("encaissement-seance"); }

    // ---- étape 1 : tarif ----
    public String tarif() { return visible("encaissement-tarif").getAttribute("value"); }
    public EncaissementDialogPage saisirTarif(String dt) { saisir("encaissement-tarif", dt); return this; }
    public boolean tarifErreurAffichee() { return present("encaissement-tarif-erreur"); }
    public String tarifErreur() { return texte("encaissement-tarif-erreur"); }
    public EncaissementDialogPage attendreTarifErreur() { visible("encaissement-tarif-erreur"); return this; }
    public boolean etape1() { return present("encaissement-ouvrir"); }
    public void ouvrir() { cliquer("encaissement-ouvrir"); }
    public void annuler() { cliquer("encaissement-annuler"); }

    /** Ouvre l'encaissement et attend le résumé. */
    public EncaissementDialogPage ouvrirEtAttendreResume() {
        ouvrir();
        visible("encaissement-resume");
        return this;
    }

    // ---- étape 2 : résumé ----
    public EncaissementDialogPage attendreResume() { visible("encaissement-resume"); return this; }
    public String tarifTotal() { return texte("encaissement-tarif-total"); }
    public boolean partCnamAffichee() { return present("encaissement-part-cnam"); }
    public String partCnam() { return texte("encaissement-part-cnam"); }
    public String reste() { return texte("encaissement-reste"); }
    public boolean rienAPayerAffiche() { return present("encaissement-rien-a-payer"); }
    public boolean avertissementTarifPecAffiche() { return present("encaissement-avertissement-tarif-pec"); }
    public String avertissementTarifPec() { return texte("encaissement-avertissement-tarif-pec"); }
    public boolean documentFactureAffiche() { return present("encaissement-document-facture"); }
    public boolean documentRecuAffiche() { return present("encaissement-document-recu"); }
    public boolean essaiAffiche() { return present("encaissement-essai"); }
    public String essai() { return texte("encaissement-essai"); }
    public boolean regularisationAffichee() { return present("encaissement-regularisation"); }
    public boolean abandonneAffiche() { return present("encaissement-abandonne"); }
    public boolean emettreFacturePresent() { return present("encaissement-emettre-facture"); }
    public boolean voirFacturePresent() { return present("encaissement-voir-facture"); }
    public String voirFacture() { return texte("encaissement-voir-facture"); }
    public boolean erreurAffichee() { return present("encaissement-erreur"); }
    public boolean factureCnamPresente() { return present("encaissement-facture-cnam"); }
    public String factureCnam() { return texte("encaissement-facture-cnam"); }
    public boolean factureCnamLienPresent() { return present("encaissement-facture-cnam-lien"); }
    public String erreur() { return texte("encaissement-erreur"); }

    /** Émet la facture : le dialogue se ferme et l'écran de la facture s'ouvre (/factures/:id). */
    public FacturePage emettreFacture() {
        cliquer("encaissement-emettre-facture");
        attendreUrlContient("/factures/");
        return new FacturePage(driver).attendreCharge();
    }

    public FacturePage voirLaFacture() {
        cliquer("encaissement-voir-facture");
        attendreUrlContient("/factures/");
        return new FacturePage(driver).attendreCharge();
    }

    // ---- paiement (S6a T4) ----
    public PaiementFormPage paiement() { return new PaiementFormPage(driver); }
    public boolean messagePaiementAffiche() { return present("encaissement-message-paiement"); }
    public String messagePaiement() { return texte("encaissement-message-paiement"); }
    public EncaissementDialogPage attendreMessagePaiement() { visible("encaissement-message-paiement"); return this; }
    public boolean totalPayeAffiche() { return present("encaissement-total-paye"); }
    public String totalPaye() { return texte("encaissement-total-paye"); }
    public String solde() { return texte("encaissement-solde"); }
    public boolean imprimerRecuPresent() { return present("encaissement-imprimer-recu"); }
    public boolean imprimerFacturePresent() { return present("encaissement-imprimer-facture"); }
    public boolean detailPresent() { return present("encaissement-detail"); }

    public RecuPage imprimerRecu() {
        cliquer("encaissement-imprimer-recu");
        attendreUrlContient("/recus/");
        return new RecuPage(driver).attendreCharge();
    }

    public FacturePage imprimerFacture() {
        cliquer("encaissement-imprimer-facture");
        attendreUrlContient("/factures/");
        return new FacturePage(driver).attendreCharge();
    }

    public EncaissementDetailPage voirDetail() {
        cliquer("encaissement-detail");
        attendreUrlContient("/encaissements/");
        return new EncaissementDetailPage(driver).attendreCharge();
    }

    public void fermer() { cliquer("encaissement-fermer"); }

    public EncaissementDialogPage attendreFerme() {
        attente.until(d -> !present("encaissement-titre"));
        return this;
    }
}
