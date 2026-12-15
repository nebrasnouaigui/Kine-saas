package pages;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;

/** Écran /agenda : navigation, jours, cartes de rendez-vous et leurs actions. Sélecteurs data-testid uniquement. */
public class AgendaPage extends BasePage {

    public AgendaPage(WebDriver driver) {
        super(driver);
    }

    public AgendaPage ouvrir() {
        ouvrirUrl("/agenda");
        return attendreCharge();
    }

    /** Titre affiché, chargement terminé, et soit des jours, soit le message vide, soit l'erreur. */
    public AgendaPage attendreCharge() {
        visible("agenda-titre");
        attente.until(d -> !present("agenda-chargement")
                && (present("agenda-vide") || present("agenda-erreur") || !trouver("jour-").isEmpty()));
        return this;
    }

    // ---- navigation ----
    public String periode() { return texte("agenda-periode"); }

    private void naviguer(String testid) {
        String avant = periode();
        cliquer(testid);
        attente.until(d -> !periode().equals(avant));
        attendreCharge();
    }

    public AgendaPage suivant() { naviguer("agenda-suivant"); return this; }
    public AgendaPage precedent() { naviguer("agenda-precedent"); return this; }

    public AgendaPage modeSemaine() {
        cliquer("agenda-mode-semaine");
        attente.until(ExpectedConditions.attributeToBe(tid("agenda-mode-semaine"), "aria-pressed", "true"));
        return attendreCharge();
    }

    public AgendaPage modeJour() {
        cliquer("agenda-mode-jour");
        attente.until(ExpectedConditions.attributeToBe(tid("agenda-mode-jour"), "aria-pressed", "true"));
        return attendreCharge();
    }

    public boolean jourAffiche(LocalDate jour) { return present("jour-" + jour); }

    /** Navigue (par « Précédent » et « Suivant », en vue semaine) jusqu'à la semaine qui contient le jour. */
    public AgendaPage allerAuJour(LocalDate jour) {
        modeSemaine();
        for (int i = 0; i < 60 && !jourAffiche(jour); i++) {
            LocalDate premier = premierJourAffiche();
            if (jour.isBefore(premier)) precedent(); else suivant();
        }
        if (!jourAffiche(jour)) throw new IllegalStateException("Jour introuvable dans l'agenda : " + jour);
        return this;
    }

    private LocalDate premierJourAffiche() {
        return trouver("jour-").stream()
                .map(e -> e.getAttribute("data-testid"))
                .filter(t -> t.matches("jour-\\d{4}-\\d{2}-\\d{2}"))
                .map(t -> LocalDate.parse(t.substring("jour-".length())))
                .min(LocalDate::compareTo).orElseThrow();
    }

    public AgendaPage aujourdhui() {
        cliquer("agenda-aujourdhui");
        attendreCharge();
        return this;
    }

    public boolean selecteurPraticienPresent() { return present("agenda-praticien"); }
    public boolean vide() { return present("agenda-vide"); }
    public boolean erreurChargementAffichee() { return present("agenda-erreur"); }
    public boolean messageAffiche() { return present("agenda-message"); }
    public String message() { return texte("agenda-message"); }
    public boolean erreurActionAffichee() { return present("agenda-erreur-action"); }
    public String erreurAction() { return texte("agenda-erreur-action"); }

    // ---- cartes ----
    /** Identifiants des rendez-vous affichés pour ce jour, dans l'ordre d'affichage. */
    public List<String> idsDuJour(LocalDate jour) {
        return driver.findElements(By.cssSelector("[data-testid='jour-" + jour + "'] [data-statut]")).stream()
                .map(e -> e.getAttribute("data-testid").substring("rdv-".length())).toList();
    }

    /** Tous les rendez-vous affichés sur la période. */
    public List<String> idsAffiches() {
        return driver.findElements(By.cssSelector("[data-testid^='jour-'] [data-statut]")).stream()
                .map(e -> e.getAttribute("data-testid").substring("rdv-".length())).toList();
    }

    public boolean carteAffichee(String id) { return present("rdv-" + id); }
    public AgendaPage attendreCarte(String id) { visible("rdv-" + id); return this; }
    public String heure(String id) { return texte("rdv-heure-" + id); }
    public String dureeTexte(String id) { return texte("rdv-duree-" + id); }
    public String statutTexte(String id) { return texte("rdv-statut-" + id); }
    /** Code stable du statut affiché (`data-code`, S-UI-2) : PLANIFIE, EFFECTUE, ABSENT, ANNULE, EFFECTUE_HORS_ACCORD... Ne dépend pas du mot affiché (« Patient absent », « Annulée »). */
    public String codeStatut(String id) { return codeDe("rdv-statut-" + id); }
    public String patient(String id) { return texte("rdv-patient-" + id); }
    public String statut(String id) { return visible("rdv-" + id).getAttribute("data-statut"); }
    public String dureeMinutes(String id) { return visible("rdv-" + id).getAttribute("data-duree"); }
    public boolean actionPresente(String action, String id) { return present("rdv-action-" + action + "-" + id); }
    public boolean boutonDeplacerPresent(String id) { return present("rdv-deplacer-" + id); }
    public boolean boutonDureePresent(String id) { return present("rdv-modifier-duree-" + id); }

    public AgendaPage attendreStatut(String id, String statut) {
        attente.until(ExpectedConditions.attributeToBe(tid("rdv-" + id), "data-statut", statut));
        return this;
    }

    public AgendaPage attendreDuree(String id, int minutes) {
        attente.until(ExpectedConditions.attributeToBe(tid("rdv-" + id), "data-duree", String.valueOf(minutes)));
        return this;
    }

    /** Hauteur affichée de la carte (proportionnelle à la durée). */
    public int hauteurCarte(String id) { return visible("rdv-" + id).getSize().getHeight(); }

    public void changerStatut(String statut, String id) { cliquer("rdv-action-" + statut + "-" + id); }
    public void cliquerPatient(String id) { cliquer("rdv-patient-" + id); }

    // ---- ouvertures de dialogue ----
    public SerieDialogPage nouvelleSerie() {
        cliquer("agenda-nouvelle-serie");
        return new SerieDialogPage(driver).attendreOuvert();
    }

    public boolean boutonNouvelleSeriePresent() { return present("agenda-nouvelle-serie"); }

    public DeplacerDialogPage deplacer(String id) {
        cliquer("rdv-deplacer-" + id);
        return new DeplacerDialogPage(driver).attendreOuvert();
    }

    public DureeDialogPage modifierDuree(String id) {
        cliquer("rdv-modifier-duree-" + id);
        return new DureeDialogPage(driver).attendreOuvert();
    }

    /** Texte complet de l'écran agenda (pour vérifier l'absence de tout compteur PEC). */
    public String texteComplet() {
        WebElement titre = visible("agenda-titre");
        return titre.findElement(By.xpath("ancestor::app-agenda-page")).getText();
    }

    /** Nombre d'éléments dont le data-testid contient « pec » (aucun attendu en S3). */
    public int nombreElementsPec() {
        return driver.findElements(By.cssSelector("[data-testid*='pec' i]")).size();
    }

    public static long joursEntre(LocalDate a, LocalDate b) { return ChronoUnit.DAYS.between(a, b); }
}
