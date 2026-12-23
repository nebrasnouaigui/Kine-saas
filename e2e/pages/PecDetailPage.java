package pages;

import org.openqa.selenium.WebDriver;

/** Écran /pec/:id : statuts, compteurs, bandeaux, actions. */
public class PecDetailPage extends BasePage {

    public PecDetailPage(WebDriver driver) {
        super(driver);
    }

    public PecDetailPage ouvrir(String pecId) {
        ouvrirUrl("/pec/" + pecId);
        return attendreCharge();
    }

    public PecDetailPage attendreCharge() {
        attente.until(d -> !present("pec-chargement") && (present("pec-code") || present("pec-introuvable") || present("pec-chargement-erreur")));
        return this;
    }

    public boolean introuvable() { return present("pec-introuvable"); }
    public String texteIntrouvable() { return texte("pec-introuvable"); }
    public boolean affichee() { return present("pec-code"); }

    public String code() { return texte("pec-code"); }
    public String bureau() { return texte("pec-bureau"); }
    public String patient() { return texte("pec-patient"); }
    public String affiliation() { return texte("pec-affiliation"); }
    public String qualite() { return texte("pec-qualite"); }
    public String tarif() { return texte("pec-tarif"); }
    public String responsable() { return texte("pec-responsable"); }
    public String cycle() { return texte("pec-cycle"); }
    public String accord() { return texte("pec-accord"); }

    public String prescrites() { return texte("pec-prescrites"); }
    public String autorisees() { return texte("pec-autorisees"); }
    public String faites() { return texte("pec-faites"); }
    public String planifiees() { return texte("pec-planifiees"); }
    public String restantes() { return texte("pec-restantes"); }
    public boolean aPlanifierPresent() { return present("pec-aPlanifier"); }
    public String aPlanifier() { return texte("pec-aPlanifier"); }
    public boolean horsAccordPresent() { return present("pec-horsAccord"); }
    public String horsAccord() { return texte("pec-horsAccord"); }
    public boolean alertePresente() { return present("pec-alerte"); }
    public String alerte() { return texte("pec-alerte"); }
    public boolean depassementPresent() { return present("pec-depassement"); }
    public boolean compteursPresents() { return present("pec-compteurs"); }

    public boolean sansAccordPresent() { return present("pec-sans-accord"); }
    public String sansAccord() { return texte("pec-sans-accord"); }
    public boolean avertissementBureauPresent() { return present("pec-avertissement-bureau"); }
    public String avertissementBureau() { return texte("pec-avertissement-bureau"); }
    public boolean bandeauConsentementPresent() { return present("pec-bandeau-consentement"); }
    public boolean messagePresent() { return present("pec-message"); }
    public String message() { return texte("pec-message"); }
    public boolean erreurPresente() { return present("pec-erreur"); }
    public String erreur() { return texte("pec-erreur"); }
    public boolean champManquantPresent(String champ) { return present("pec-champ-" + champ); }

    public boolean actionAccordPresente() { return present("pec-accord-ouvrir"); }
    public boolean actionConfirmerPresente() { return present("pec-confirmer"); }
    public boolean actionRouvrirPresente() { return present("pec-rouvrir"); }
    public boolean actionModifierPresente() { return present("pec-modifier"); }
    public boolean actionRattacherPresente() { return present("pec-rattacher-serie"); }
    public boolean lienMemoirePresent() { return present("pec-memoire"); }
    public String texteLienMemoire() { return texte("pec-memoire"); }

    public MemoirePage ouvrirMemoire() {
        cliquer("pec-memoire");
        return new MemoirePage(driver).attendreCharge();
    }

    public boolean refuseeInfoPresente() { return present("pec-refusee-info"); }

    public AccordDialogPage ouvrirAccord() {
        cliquer("pec-accord-ouvrir");
        return new AccordDialogPage(driver).attendreOuvert();
    }

    public PecDetailPage confirmer() {
        cliquer("pec-confirmer");
        return this;
    }

    public PecDetailPage rouvrir() {
        cliquer("pec-rouvrir");
        return this;
    }

    public PecFormulairePage modifier() {
        cliquer("pec-modifier");
        return new PecFormulairePage(driver).attendreCharge();
    }

    public RattacherDialogsPage.Serie rattacherSerie() {
        cliquer("pec-rattacher-serie");
        return new RattacherDialogsPage.Serie(driver).attendreOuvert();
    }

    public PecDetailPage attendreCycle(String texte) {
        attente.until(d -> present("pec-cycle") && cycle().equals(texte));
        return this;
    }

    public PecDetailPage attendreAccord(String texte) {
        attente.until(d -> present("pec-accord") && accord().equals(texte));
        return this;
    }

    public PecDetailPage attendreMessage() {
        visible("pec-message");
        return this;
    }

    public PecDetailPage attendreErreur() {
        visible("pec-erreur");
        return this;
    }

    public PecDetailPage attendreFaites(int n) {
        attente.until(d -> present("pec-faites") && faites().equals(String.valueOf(n)));
        return this;
    }

    // ---- S7a lot 2 : étape « Déclaration » du stepper (kiné seulement) ---------------------------------------------------------------------

    public boolean etapeDeclarationPresente() { return present("etape-DECLARATION"); }
    public String texteEtapeDeclaration() { return texte("etape-DECLARATION"); }
    /** data-etat de l'étape : fait, en_cours, attente, bloque, a_venir. */
    public String etatEtapeDeclaration() { return visible("etape-DECLARATION").getDomAttribute("data-etat"); }

    /** Attend que le cycle de la PEC (texte du badge) soit celui voulu, relu depuis le serveur (rechargement de la page). */
    public PecDetailPage rechargerEtAttendreCycle(String texte) {
        driver.navigate().refresh();
        attendreCharge();
        return attendreCycle(texte);
    }

    /** Texte entier de la page (EXCEPTION de forme : la balise body) pour vérifier l'absence d'un mot interdit. */
    public String texteDeLaPage() {
        return driver.findElement(org.openqa.selenium.By.tagName("body")).getText();
    }
}
