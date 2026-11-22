package pages;

import java.util.List;
import java.util.UUID;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.Select;

/** Formulaire de PEC : création (/patients/:id/pec/nouveau) et modification (/pec/:id/modifier). */
public class PecFormulairePage extends BasePage {

    public PecFormulairePage(WebDriver driver) {
        super(driver);
    }

    public PecFormulairePage ouvrirCreation(UUID patientId) {
        ouvrirUrl("/patients/" + patientId + "/pec/nouveau");
        return attendreCharge();
    }

    public PecFormulairePage ouvrirModification(String pecId) {
        ouvrirUrl("/pec/" + pecId + "/modifier");
        return attendreCharge();
    }

    public PecFormulairePage attendreCharge() {
        visible("pec-form-titre");
        attente.until(d -> !present("pec-form-chargement") && (present("pec-enregistrer") || present("pec-introuvable") || present("pec-form-erreur-chargement")));
        return this;
    }

    public String titre() { return texte("pec-form-titre"); }
    public boolean introuvable() { return present("pec-introuvable"); }
    public boolean bandeauConsentementPresent() { return present("pec-bandeau-consentement"); }
    public String texteBandeauConsentement() { return texte("pec-bandeau-consentement"); }
    public void ouvrirFicheDepuisBandeau() { cliquer("pec-bandeau-consentement-lien"); }
    public String patient() { return texte("pec-form-patient"); }

    // ---- bureau ----
    /** Tape la recherche et attend que la liste de bureaux propose l'option du code attendu. */
    public PecFormulairePage rechercherBureau(String recherche, String codeAttendu) {
        saisir("bureau-cnam-input", recherche);
        visible("bureau-cnam-option-" + codeAttendu);
        return this;
    }

    public String libelleOption(String code) { return texte("bureau-cnam-option-" + code); }
    public boolean optionBureauPresente(String code) { return present("bureau-cnam-option-" + code); }

    public PecFormulairePage choisirOptionBureau(String code) {
        cliquer("bureau-cnam-option-" + code);
        return this;
    }

    /** Saisie libre d'un code (absent de la liste : avertissement non bloquant). */
    public PecFormulairePage saisirBureauLibre(String code) {
        saisir("bureau-cnam-input", code);
        return this;
    }

    public String bureauSaisi() { return visible("bureau-cnam-input").getDomProperty("value"); }
    public boolean avertissementBureauPresent() { return present("bureau-cnam-avertissement"); }
    public PecFormulairePage attendreAvertissementBureau() { visible("bureau-cnam-avertissement"); return this; }
    public String avertissementBureau() { return texte("bureau-cnam-avertissement"); }
    public PecFormulairePage attendreSansAvertissementBureau() { attente.until(d -> !present("bureau-cnam-avertissement")); return this; }

    // ---- champs ----
    /** Saisie sans clic préalable : le libellé flottant d'un champ vide peut intercepter le clic de Selenium (le champ reste focalisable par sendKeys). */
    @Override
    protected void saisir(String id, String texte) {
        org.openqa.selenium.WebElement e = visible(id);
        ((org.openqa.selenium.JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView({block:'center'})", e);
        e.sendKeys(org.openqa.selenium.Keys.chord(org.openqa.selenium.Keys.CONTROL, "a"), texte);
    }

    public PecFormulairePage annee(int a) { saisir("pec-annee", String.valueOf(a)); return this; }
    public PecFormulairePage numeroOrdre(int n) { saisir("pec-numeroOrdre", String.valueOf(n)); return this; }
    public PecFormulairePage racine(String s) { saisir("pec-affiliationRacine", s); return this; }
    public PecFormulairePage cle(String s) { saisir("pec-affiliationCle", s); return this; }
    public PecFormulairePage nomAssure(String s) { saisir("pec-nomAssure", s); return this; }
    public PecFormulairePage prescrites(int n) { saisir("pec-nbPrescrites", String.valueOf(n)); return this; }
    public PecFormulairePage tarifDt(String dt) { saisir("pec-tarif", dt); return this; }
    public PecFormulairePage frequence(int n) { saisir("pec-frequence", String.valueOf(n)); return this; }
    public PecFormulairePage reference(String s) { saisir("pec-reference", s); return this; }

    public String valeur(String testid) { return visible(testid).getDomProperty("value"); }
    public boolean actif(String testid) { return visible(testid).isEnabled(); }
    public boolean champPresent(String testid) { return present(testid); }

    public String racineValeur() { return valeur("pec-affiliationRacine"); }
    public String cleValeur() { return valeur("pec-affiliationCle"); }
    public String qualiteValeur() { return new Select(visible("pec-qualite")).getFirstSelectedOption().getDomProperty("value"); }

    public PecFormulairePage choisirQualite(String valeur) {
        new Select(visible("pec-qualite")).selectByValue(valeur);
        return this;
    }

    /** Valeurs des options de la liste « Qualité » (la première, vide, = non précisée). */
    public List<String> valeursQualite() {
        return new Select(visible("pec-qualite")).getOptions().stream().map(o -> o.getDomProperty("value")).toList();
    }

    public List<String> libellesQualite() {
        return new Select(visible("pec-qualite")).getOptions().stream().map(o -> o.getText()).toList();
    }

    public boolean selecteurResponsablePresent() { return present("pec-responsableId"); }

    // ---- soumission et erreurs ----
    public void enregistrer() { cliquer("pec-enregistrer"); }
    public void annuler() { cliquer("pec-annuler"); }

    /** S6b lot 1 : code de PEC en double = UN seul message (data-testid pec-code-erreur), plus de message par champ. */
    public boolean codeErreurPresent() { return present("pec-code-erreur"); }
    public String codeErreur() { return texte("pec-code-erreur"); }
    public int nombreCodeErreur() { return driver.findElements(tid("pec-code-erreur")).size(); }
    public PecFormulairePage attendreCodeErreur() { visible("pec-code-erreur"); return this; }

    public boolean erreurChampPresente(String champ) { return present("pec-" + champ + "-erreur"); }
    public String erreurChamp(String champ) { return texte("pec-" + champ + "-erreur"); }
    public PecFormulairePage attendreErreurChamp(String champ) { visible("pec-" + champ + "-erreur"); return this; }
    public boolean erreurFormulairePresente() { return present("pec-form-erreur"); }
    public String erreurFormulaire() { return texte("pec-form-erreur"); }
    public boolean figeeAffichee() { return present("pec-figee"); }
    public boolean champFormPresent(String champ) { return present("pec-form-champ-" + champ); }

    /** Après un enregistrement réussi, l'écran bascule sur /pec/:id : renvoie le détail. */
    public PecDetailPage attendreDetail() {
        attente.until(d -> chemin().matches("/pec/[0-9a-f-]{36}"));
        return new PecDetailPage(driver).attendreCharge();
    }
}
