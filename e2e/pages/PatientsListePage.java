package pages;

import java.util.List;
import java.util.UUID;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

/** Écran /patients : liste, recherche, accès à la création. */
public class PatientsListePage extends BasePage {

    public PatientsListePage(WebDriver driver) {
        super(driver);
    }

    public PatientsListePage ouvrir() {
        ouvrirUrl("/patients");
        return attendreCharge();
    }

    /** Attend la fin du chargement : le champ de recherche est là et la barre de progression a disparu. */
    public PatientsListePage attendreCharge() {
        visible("patients-recherche");
        attente.until(d -> !present("patients-chargement") && (present("patients-table") || present("patients-cartes") || present("patients-vide") || present("patients-erreur")));
        return this;
    }

    public PatientsListePage rechercher(String q) {
        saisir("patients-recherche", q);
        return this;
    }

    /** Saisie sans clic préalable : à 390 px le libellé flottant du champ vide intercepte le clic (piège documenté dans le README). */
    public PatientsListePage rechercherSansClic(String q) {
        visible("patients-recherche").sendKeys(org.openqa.selenium.Keys.chord(org.openqa.selenium.Keys.CONTROL, "a"), q);
        return this;
    }

    /** Attend que la liste affichée contienne exactement ce nombre de lignes (0 : message vide). */
    public PatientsListePage attendreNombreLignes(int attendu) {
        attente.until(d -> !present("patients-chargement") && nombreLignes() == attendu);
        return this;
    }

    /** Attend que la liste affichée soit exactement ces noms (dans n'importe quel ordre) : évite les lectures sur une liste périmée. */
    public PatientsListePage attendreNoms(String... attendus) {
        java.util.Set<String> voulus = java.util.Set.copyOf(java.util.Arrays.asList(attendus));
        attente.until(d -> !present("patients-chargement") && attendus.length == nombreLignes()
                && voulus.equals(new java.util.HashSet<>(noms())));
        return this;
    }

    /** Lignes du tableau (>= 768 px) ou cartes (mobile, S-UI-2 U2.1) : une seule des deux structures est dans le DOM. */
    public int nombreLignes() {
        return driver.findElements(tid("patient-ligne")).size() + driver.findElements(tid("patient-carte")).size();
    }

    public boolean messageVideAffiche() {
        return present("patients-vide");
    }

    public String messageVide() {
        return texte("patients-vide");
    }

    /** Textes « Prénom Nom » des liens affichés (S-UI-2 U2.9 : l'ordre était « Nom Prénom »). */
    public List<String> noms() {
        return trouver("patient-lien-").stream().map(WebElement::getText).toList();
    }

    public boolean contient(String nomComplet) {
        return noms().contains(nomComplet);
    }

    public PatientDetailPage ouvrirFiche(UUID id) {
        cliquer("patient-lien-" + id);
        return new PatientDetailPage(driver).attendreCharge();
    }

    public PatientFormulairePage nouveau() {
        cliquer("patients-nouveau");
        return new PatientFormulairePage(driver).attendreAffiche();
    }

    public boolean boutonNouveauPresent() {
        return present("patients-nouveau");
    }

    public int nombrePastillesIncomplete() {
        return driver.findElements(tid("patient-incomplete")).size();
    }

    public int nombrePastillesSansConsentement() {
        return driver.findElements(tid("patient-sans-consentement")).size();
    }
}
