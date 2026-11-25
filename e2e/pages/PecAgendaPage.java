package pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;

/** Agenda avec les éléments PEC de S4 : pastille, signaux « sans accord » et « hors accord », rattacher et détacher. Lus DANS la carte du rendez-vous. */
public class PecAgendaPage extends AgendaPage {

    public PecAgendaPage(WebDriver driver) {
        super(driver);
    }

    private By dans(String rdvId, String testid) {
        return By.cssSelector("[data-testid='rdv-" + rdvId + "'] [data-testid='" + testid + "']");
    }

    @Override
    public PecAgendaPage attendreStatut(String id, String statut) {
        super.attendreStatut(id, statut);
        return this;
    }

    public boolean pastillePresente(String rdvId) { return !driver.findElements(dans(rdvId, "pec-pastille")).isEmpty(); }

    public String pastilleCode(String rdvId) {
        return attente.until(ExpectedConditions.visibilityOfElementLocated(dans(rdvId, "pec-pastille-code"))).getText();
    }

    public String pastilleRestantes(String rdvId) {
        return attente.until(ExpectedConditions.visibilityOfElementLocated(dans(rdvId, "pec-pastille-restantes"))).getText();
    }

    /** La pastille passe en couleur d'alerte (classe « alerte ») quand restantes <= 2 (décidé par le serveur). */
    public boolean pastilleEnAlerte(String rdvId) {
        String classes = attente.until(ExpectedConditions.visibilityOfElementLocated(dans(rdvId, "pec-pastille"))).getDomAttribute("class");
        return classes != null && java.util.Arrays.asList(classes.split("\\s+")).contains("alerte");
    }

    public String pastilleAriaLabel(String rdvId) {
        return attente.until(ExpectedConditions.visibilityOfElementLocated(dans(rdvId, "pec-pastille"))).getDomAttribute("aria-label");
    }

    public boolean sansAccordAffiche(String rdvId) { return !driver.findElements(tid("rdv-sans-accord-" + rdvId)).isEmpty(); }
    public boolean horsAccordAffiche(String rdvId) { return !driver.findElements(tid("rdv-hors-accord-" + rdvId)).isEmpty(); }
    public boolean rattacherPresent(String rdvId) { return present("rdv-rattacher-" + rdvId); }
    public boolean detacherPresent(String rdvId) { return present("rdv-detacher-" + rdvId); }

    /** Nombre d'éléments PEC (pastille, signaux) dans la carte : 0 pour un patient sans PEC. */
    public int elementsPecDansCarte(String rdvId) {
        return driver.findElements(By.cssSelector("[data-testid='rdv-" + rdvId + "'] [data-testid^='pec-'], [data-testid='rdv-" + rdvId
                + "'] [data-testid^='rdv-sans-accord'], [data-testid='rdv-" + rdvId + "'] [data-testid^='rdv-hors-accord']")).size();
    }

    /** « À faire par le kiné : ... » affiché À LA PLACE de l'action principale quand le droit manque (S-UI-2 U2.5) ; texte vide si la carte n'en porte pas. */
    public String actionReservee(String rdvId) {
        attente.until(org.openqa.selenium.support.ui.ExpectedConditions.visibilityOfElementLocated(dans(rdvId, "action-reservee")));
        return driver.findElement(dans(rdvId, "action-reservee")).getText();
    }

    public boolean actionReserveePresente(String rdvId) { return !driver.findElements(dans(rdvId, "action-reservee")).isEmpty(); }

    /** Présence du bouton « statut » (rdv-action-<STATUT>-<id>) dans la carte, replié ou non. */
    public boolean boutonStatutPresent(String statut, String rdvId) { return present("rdv-action-" + statut + "-" + rdvId); }

    public HorsAccordDialogPage changerStatutAvecConfirmation(String statut, String rdvId) {
        changerStatut(statut, rdvId);
        return new HorsAccordDialogPage(driver).attendreOuvert();
    }

    public RattacherDialogsPage.Rdv rattacher(String rdvId) {
        cliquer("rdv-rattacher-" + rdvId);
        return new RattacherDialogsPage.Rdv(driver).attendreOuvert();
    }

    /** Clique « Détacher » sans attendre le résultat (cas d'un refus du serveur : le message d'erreur s'affiche et la carte reste rattachée). */
    public PecAgendaPage cliquerDetacher(String rdvId) {
        cliquer("rdv-detacher-" + rdvId);
        return this;
    }

    public PecAgendaPage detacher(String rdvId) {
        cliquer("rdv-detacher-" + rdvId);
        attente.until(d -> present("rdv-rattacher-" + rdvId));
        return this;
    }

    public PecAgendaPage attendrePastille(String rdvId) {
        attente.until(ExpectedConditions.visibilityOfElementLocated(dans(rdvId, "pec-pastille")));
        return this;
    }

    public PecAgendaPage attendreSansPastille(String rdvId) {
        attente.until(d -> d.findElements(dans(rdvId, "pec-pastille")).isEmpty());
        return this;
    }

    public PecAgendaPage attendreSansAccord(String rdvId) {
        attente.until(d -> sansAccordAffiche(rdvId));
        return this;
    }

    public PecAgendaPage attendreHorsAccord(String rdvId) {
        attente.until(d -> horsAccordAffiche(rdvId));
        return this;
    }

    public PecAgendaPage attendreRestantes(String rdvId, String texte) {
        attente.until(d -> pastillePresente(rdvId) && pastilleRestantes(rdvId).equals(texte));
        return this;
    }

    /** Ouvre l'agenda à la semaine du jour donné (vue semaine). */
    public PecAgendaPage ouvrirAuJour(java.time.LocalDate jour) {
        ouvrir();
        allerAuJour(jour);
        return this;
    }
}
