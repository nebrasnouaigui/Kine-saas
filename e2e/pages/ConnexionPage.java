package pages;

import org.openqa.selenium.WebDriver;

public class ConnexionPage extends BasePage {

    public ConnexionPage(WebDriver driver) {
        super(driver);
    }

    public ConnexionPage ouvrir() {
        ouvrirUrl("/connexion");
        visible("connexion-form");
        return this;
    }

    /** Saisit et soumet, sans présumer du résultat (succès ou échec). */
    public ConnexionPage soumettre(String email, String motDePasse) {
        saisir("connexion-email", email);
        saisir("connexion-mot-de-passe", motDePasse);
        cliquer("connexion-submit");
        return this;
    }

    /** Connexion réussie : attend de quitter /connexion et d'afficher la barre de navigation. */
    public ShellPage seConnecter(String email, String motDePasse) {
        soumettre(email, motDePasse);
        attente.until(d -> !chemin().startsWith("/connexion"));
        return new ShellPage(driver).attendreCharge();
    }

    public String messageErreur() {
        return texte("connexion-erreur");
    }

    /** Code stable du message d'échec (`data-code`) : IDENTIFIANTS_INVALIDES, TROP_DE_TENTATIVES, NETWORK, UNKNOWN. */
    public String codeErreur() {
        return codeDe("connexion-erreur");
    }

    public boolean erreurAffichee() {
        return present("connexion-erreur");
    }

    public boolean bandeauFictifAffiche() {
        return present("bandeau-fictif");
    }

    public String bandeauFictifTexte() {
        return texte("bandeau-fictif");
    }

    /** Le bouton de langue arabe est masqué tant que l arabe n est pas traduit (revue M-6). */
    public boolean boutonArabePresent() {
        return present("langue-ar");
    }

    public boolean boutonFrancaisPresent() {
        return present("langue-fr");
    }

    public boolean formulaireAffiche() {
        return present("connexion-form");
    }

    public void attendreFormulaire() {
        visible("connexion-form");
    }

    /** Bouton afficher/masquer du mot de passe (S-UI-1b). */
    public void basculerMotDePasse() {
        cliquer("connexion-mot-de-passe-afficher");
    }

    public String typeChampMotDePasse() {
        return visible("connexion-mot-de-passe").getDomProperty("type");
    }

    public String ariaPressedBascule() {
        return visible("connexion-mot-de-passe-afficher").getDomAttribute("aria-pressed");
    }

    public void saisirMotDePasse(String motDePasse) {
        saisir("connexion-mot-de-passe", motDePasse);
    }

    public String valeurMotDePasse() {
        return visible("connexion-mot-de-passe").getDomProperty("value");
    }
}
