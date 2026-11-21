package pages;

import java.time.LocalDate;
import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.Select;

/** Section « Jours fériés du cabinet » de l'écran /parametres (S3b-1). Sélecteurs data-testid uniquement. */
public class JoursFeriesPage extends ChampsAgendaPage {

    public JoursFeriesPage(WebDriver driver) {
        super(driver);
    }

    public JoursFeriesPage ouvrir() {
        ouvrirUrl("/parametres");
        return attendreCharge();
    }

    /** Section visible et liste chargée (soit le message « vide », soit au moins une ligne, soit l'erreur). */
    public JoursFeriesPage attendreCharge() {
        visible("jours-feries");
        attente.until(d -> present("jours-feries-vide") || present("jours-feries-erreur") || !trouver("jour-ferie-ligne-").isEmpty());
        return this;
    }

    public boolean sectionPresente() { return present("jours-feries"); }
    public boolean formulairePresent() { return present("jours-feries-form"); }

    // ---- saisie ----
    public JoursFeriesPage saisirJour(LocalDate jour) { definirValeur("jours-feries-jour", jour.toString()); return this; }
    public JoursFeriesPage saisirLibelle(String libelle) { saisir("jours-feries-libelle", libelle); return this; }
    public JoursFeriesPage cliquerAjouter() { cliquer("jours-feries-ajouter"); return this; }

    public JoursFeriesPage ajouter(LocalDate jour, String libelle) {
        saisirJour(jour).saisirLibelle(libelle).cliquerAjouter();
        return this;
    }

    // ---- retours ----
    public JoursFeriesPage attendreMessage() { visible("jours-feries-message"); return this; }
    public boolean messageAffiche() { return present("jours-feries-message"); }
    public String message() { return texte("jours-feries-message"); }
    public boolean avertissementAffiche() { return present("jours-feries-avertissement"); }
    public String avertissement() { return texte("jours-feries-avertissement"); }
    public JoursFeriesPage attendreAvertissement() { visible("jours-feries-avertissement"); return this; }
    public boolean erreurAffichee() { return present("jours-feries-erreur-ajout"); }
    public JoursFeriesPage attendreErreur() { visible("jours-feries-erreur-ajout"); return this; }
    public String erreur() { return texte("jours-feries-erreur-ajout"); }
    public boolean erreurJourAffichee() { return present("jours-feries-jour-erreur"); }
    public boolean erreurLibelleAffichee() { return present("jours-feries-libelle-erreur"); }
    public boolean vide() { return present("jours-feries-vide"); }

    // ---- liste ----
    /** Identifiants des lignes, dans l'ordre d'affichage. */
    public List<String> idsLignes() {
        return trouver("jour-ferie-ligne-").stream().map(e -> e.getAttribute("data-testid").substring("jour-ferie-ligne-".length())).toList();
    }

    public String ligneTexte(String id) { return texte("jour-ferie-ligne-" + id); }

    /** Identifiant de la ligne dont le texte contient ce libellé (attend son apparition). */
    public String attendreLigne(String libelle) {
        return attente.until(d -> {
            for (WebElement li : trouver("jour-ferie-ligne-")) {
                if (li.getText().contains(libelle)) return li.getAttribute("data-testid").substring("jour-ferie-ligne-".length());
            }
            return null;
        });
    }

    public boolean ligneAffichee(String libelle) {
        return trouver("jour-ferie-ligne-").stream().anyMatch(li -> li.getText().contains(libelle));
    }

    public JoursFeriesPage attendreLigneDisparue(String libelle) {
        attente.until(d -> !ligneAffichee(libelle));
        return this;
    }

    public int nombreBoutonsSupprimer() { return driver.findElements(By.cssSelector("[data-testid^='jour-ferie-supprimer-']")).size(); }

    // ---- suppression avec confirmation ----
    public JoursFeriesPage demanderSuppression(String id) { cliquer("jour-ferie-supprimer-" + id); visible("jour-ferie-confirmer-" + id); return this; }
    public boolean confirmationAffichee(String id) { return present("jour-ferie-confirmer-" + id); }
    public JoursFeriesPage confirmerSuppression(String id) { cliquer("jour-ferie-confirmer-" + id); return this; }
    public JoursFeriesPage annulerSuppression(String id) {
        cliquer("jour-ferie-annuler-" + id);
        attente.until(d -> !confirmationAffichee(id));
        return this;
    }

    // ---- année ----
    /** Affiche l'année donnée (la liste ne montre qu'une année à la fois, l'année courante par défaut). */
    public JoursFeriesPage afficherAnnee(int annee) {
        if (!anneeAffichee().equals(String.valueOf(annee))) choisirAnnee(String.valueOf(annee));
        attente.until(d -> anneeAffichee().equals(String.valueOf(annee)));
        return this;
    }

    public String anneeAffichee() { return new Select(visible("jours-feries-annee")).getFirstSelectedOption().getText(); }
    public JoursFeriesPage choisirAnnee(String annee) {
        new Select(visible("jours-feries-annee")).selectByVisibleText(annee);
        return this;
    }
}
