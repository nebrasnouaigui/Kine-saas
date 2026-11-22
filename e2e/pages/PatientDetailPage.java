package pages;

import java.util.List;
import java.util.UUID;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

/** Écran /patients/:id : fiche, bandeaux (consentement, fiche incomplète) et dialogue de consentement. */
public class PatientDetailPage extends BasePage {

    public PatientDetailPage(WebDriver driver) {
        super(driver);
    }

    public PatientDetailPage ouvrir(UUID id) {
        ouvrirUrl("/patients/" + id);
        return attendreCharge();
    }

    /** Fiche affichée, écran « introuvable » ou erreur : on attend que le chargement soit terminé. */
    public PatientDetailPage attendreCharge() {
        attente.until(d -> !present("detail-chargement") && (present("detail-nom") || present("patient-introuvable") || present("detail-erreur")));
        return this;
    }

    public boolean ficheAffichee() { return present("detail-nom"); }

    /** Panneau « montant non payé » (S6a T7) de la fiche. */
    public SoldePanneauPage solde() { return new SoldePanneauPage(driver); }
    public boolean introuvableAffiche() { return present("patient-introuvable"); }
    public String messageIntrouvable() { return texte("patient-introuvable"); }

    public String nomComplet() { return texte("detail-nom"); }
    public String telephone() { return texte("detail-telephone"); }
    public String piece() { return texte("detail-piece"); }
    public String medecin() { return texte("detail-medecinPrescripteur"); }
    public String pathologie() { return texte("detail-pathologie"); }
    public boolean blocCnamAffiche() { return present("detail-cnam"); }
    public String affiliation() { return texte("detail-affiliation"); }

    public String libelleAffiliationParDefaut() {
        return visible("detail-affiliation").findElement(By.xpath("preceding-sibling::dt[1]")).getText();
    }

    /** Identifiant du patient lu dans l'URL. */
    public UUID id() {
        return UUID.fromString(chemin().substring("/patients/".length()).replace("/modifier", ""));
    }

    /** S3 : « Nouvelle série » depuis la fiche : l'agenda s'ouvre avec le dialogue déjà prérempli pour ce patient. */
    public SerieDialogPage ouvrirNouvelleSerie() {
        cliquer("detail-nouvelle-serie");
        return new SerieDialogPage(driver).attendreOuvert();
    }

    public boolean lienNouvelleSeriePresent() { return present("detail-nouvelle-serie"); }

    // ---- bandeaux ----
    public boolean bandeauConsentementAffiche() { return present("bandeau-consentement"); }
    public boolean bandeauIncompleteAffiche() { return present("bandeau-incomplete"); }

    public List<String> champsManquants() {
        return trouver("champ-manquant").stream().map(WebElement::getText).toList();
    }

    public String etatConsentement() { return texte("consentement-etat"); }
    public boolean boutonDonnerConsentementPresent() { return present("consentement-donner"); }
    public boolean boutonRetirerConsentementPresent() { return present("consentement-retirer"); }
    public boolean boutonModifierPresent() { return present("detail-modifier"); }
    public boolean lienJournalPresent() { return present("detail-journal"); }
    public boolean messageAffiche() { return present("detail-message"); }
    public String message() { return texte("detail-message"); }

    // ---- consentement ----
    public PatientDetailPage ouvrirDialogueConsentement() {
        cliquer("consentement-donner");
        visible("consentement-titre");
        return this;
    }

    public PatientDetailPage cocherAccord() {
        cliquer("consentement-accord");
        return this;
    }

    public boolean brouillonAffiche() { return present("consentement-brouillon"); }
    public boolean erreurAccordAffichee() { return present("consentement-accord-erreur"); }
    public void validerConsentement() { cliquer("consentement-valider"); }

    public PatientDetailPage attendreConsentementRecueilli() {
        attente.until(d -> !present("bandeau-consentement") && !present("consentement-titre") && present("consentement-retirer"));
        return this;
    }

    public String texteBandeau() { return texte("bandeau-consentement-texte"); }
    public String texteConsentement() { return texte("consentement-texte"); }

    public void annulerDialogue() {
        cliquer("consentement-annuler");
        attente.until(d -> !present("consentement-titre"));
    }

    public void ouvrirJournalDuPatient() {
        cliquer("detail-journal");
        attendreUrlContient("/audit");
    }

    public PatientDetailPage ouvrirDialogueRetrait() {
        cliquer("consentement-retirer");
        visible("consentement-titre");
        return this;
    }

    public PatientDetailPage attendreConsentementRetire() {
        attente.until(d -> present("bandeau-consentement") && !present("consentement-titre") && !present("consentement-retirer"));
        return this;
    }

    public PatientFormulairePage modifier() {
        cliquer("detail-modifier");
        attente.until(d -> chemin().endsWith("/modifier"));
        return new PatientFormulairePage(driver).attendreAffiche();
    }
}
