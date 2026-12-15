package pages;

import org.openqa.selenium.WebDriver;

/** Section « Facturation » de /parametres (S6a T1) : TVA en %, tarif par défaut en DT, identifiant fiscal, adresse, bandeau du mode essai. */
public class ParametresFacturationPage extends ParametresPage {

    public ParametresFacturationPage(WebDriver driver) {
        super(driver);
    }

    @Override
    public ParametresFacturationPage ouvrir() {
        super.ouvrir();
        visible("parametres-facturation-titre");
        return this;
    }

    @Override
    public ParametresFacturationPage enregistrer() {
        super.enregistrer();
        return this;
    }

    @Override
    public ParametresFacturationPage attendreEnregistre() {
        super.attendreEnregistre();
        return this;
    }

    public String titreFacturation() { return texte("parametres-facturation-titre"); }
    public boolean bandeauEssaiPresent() { return present("parametres-bandeau-essai"); }
    public String bandeauEssai() { return texte("parametres-bandeau-essai"); }
    public boolean champsFacturationPresents() { return present("parametres-tva") && present("parametres-tarif"); }

    public String tva() { return visible("parametres-tva").getAttribute("value"); }
    public String tarif() { return visible("parametres-tarif").getAttribute("value"); }
    public String identifiantFiscal() { return visible("parametres-identifiant-fiscal").getAttribute("value"); }
    public String adresse() { return visible("parametres-adresse").getAttribute("value"); }
    public String aideTva() { return texte("parametres-tva-aide"); }
    public String aideTarif() { return texte("parametres-tarif-aide"); }

    public ParametresFacturationPage saisirTva(String pourcent) { saisirDirect("parametres-tva", pourcent); return this; }
    public ParametresFacturationPage saisirTarif(String dt) { saisirDirect("parametres-tarif", dt); return this; }
    public ParametresFacturationPage saisirIdentifiantFiscal(String v) { saisirDirect("parametres-identifiant-fiscal", v); return this; }
    public ParametresFacturationPage saisirAdresse(String v) { saisirDirect("parametres-adresse", v); return this; }

    /** Saisie sans clic préalable : le libellé flottant d'un champ vide intercepte le clic de Selenium (même cas que PecFormulairePage). */
    private void saisirDirect(String id, String texte) {
        visible(id).sendKeys(org.openqa.selenium.Keys.chord(org.openqa.selenium.Keys.CONTROL, "a"), texte);
    }

    /** Vide un champ (Ctrl+A puis Retour arrière), sans clic préalable. */
    public ParametresFacturationPage vider(String id) {
        visible(id).sendKeys(org.openqa.selenium.Keys.chord(org.openqa.selenium.Keys.CONTROL, "a"), org.openqa.selenium.Keys.BACK_SPACE);
        return this;
    }

    public boolean erreurTvaAffichee() { return present("parametres-tva-erreur"); }
    public boolean erreurTarifAffichee() { return present("parametres-tarif-erreur"); }
    public String erreurTva() { return texte("parametres-tva-erreur"); }
    public String erreurTarif() { return texte("parametres-tarif-erreur"); }
    public boolean erreurIdentifiantFiscalAffichee() { return present("parametres-identifiant-fiscal-erreur"); }
    public boolean erreurAdresseAffichee() { return present("parametres-adresse-erreur"); }

    /** Attend l'erreur d'un champ (le rendu suit la saisie ou la réponse du serveur). */
    public ParametresFacturationPage attendreErreurTva() { visible("parametres-tva-erreur"); return this; }
    public ParametresFacturationPage attendreErreurTarif() { visible("parametres-tarif-erreur"); return this; }
}
