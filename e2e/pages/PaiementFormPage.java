package pages;

import org.openqa.selenium.WebDriver;

/** Formulaire de paiement (S6a T4), partagé par le dialogue d'encaissement et le détail d'un encaissement : mêmes data-testid. */
public class PaiementFormPage extends BasePage {

    public PaiementFormPage(WebDriver driver) {
        super(driver);
    }

    public PaiementFormPage attendreAffiche() { visible("paiement-montant"); return this; }
    public boolean affiche() { return present("paiement-montant"); }
    public String montant() { return visible("paiement-montant").getAttribute("value"); }
    public PaiementFormPage saisirMontant(String dt) { saisir("paiement-montant", dt); return this; }
    public PaiementFormPage choisirMode(String mode) { cliquer("paiement-mode-" + mode); return this; }
    public boolean modeCoche(String mode) { return visible("paiement-mode-" + mode).isSelected(); }
    public boolean modePresent(String mode) { return present("paiement-mode-" + mode); }
    public void enregistrer() { cliquer("paiement-enregistrer"); }
    public boolean montantErreurAffichee() { return present("paiement-montant-erreur"); }
    public String montantErreur() { return texte("paiement-montant-erreur"); }
    public PaiementFormPage attendreMontantErreur() { visible("paiement-montant-erreur"); return this; }
    public boolean erreurAffichee() { return present("paiement-erreur"); }
    public String erreur() { return texte("paiement-erreur"); }
    public PaiementFormPage attendreErreur() { visible("paiement-erreur"); return this; }
    public PaiementFormPage attendreAbsent() { attente.until(d -> !present("paiement-montant")); return this; }
}
