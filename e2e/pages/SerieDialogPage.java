package pages;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.openqa.selenium.WebDriver;

/** Dialogue « Nouvelle série de séances » (saisie, puis simulation, puis création). */
public class SerieDialogPage extends ChampsAgendaPage {

    public SerieDialogPage(WebDriver driver) {
        super(driver);
    }

    public SerieDialogPage attendreOuvert() {
        visible("serie-titre");
        attente.until(d -> !present("serie-chargement"));
        return this;
    }

    // ---- patient ----
    public boolean patientDejaChoisi() { return present("serie-patient-choisi"); }
    public String patientChoisi() { return texte("serie-patient-choisi"); }

    /** Recherche par nom puis choix du patient par son identifiant. */
    public SerieDialogPage choisirPatient(String recherche, UUID patientId) {
        saisir("serie-patient-recherche", recherche);
        cliquer("serie-patient-option-" + patientId);
        visible("serie-patient-choisi");
        return this;
    }

    // ---- saisie ----
    public SerieDialogPage nombre(int n) { saisir("serie-nombre", String.valueOf(n)); return this; }
    public SerieDialogPage heure(LocalTime h) { definirValeur("serie-heure", h.toString()); return this; }
    public SerieDialogPage duree(int minutes) { saisir("serie-duree", String.valueOf(minutes)); return this; }
    public SerieDialogPage dateDebut(LocalDate d) { definirValeur("serie-date", d.toString()); return this; }
    public String dureeAffichee() { return valeurChamp("serie-duree"); }
    public String aideDuree() { return texte("serie-duree-aide"); }

    /** Coche ces jours (état initial : aucun jour coché). */
    public SerieDialogPage jours(List<DayOfWeek> jours) {
        for (DayOfWeek j : jours) cliquer("serie-jour-" + j.name());
        return this;
    }

    // ---- S3b : jours fériés du cabinet ----
    public boolean caseSauterFeriesCochee() { return visible("serie-sauter-feries").isSelected(); }

    public SerieDialogPage decocherSauterFeries() {
        if (caseSauterFeriesCochee()) cliquer("serie-sauter-feries");
        attente.until(d -> !caseSauterFeriesCochee());
        return this;
    }

    public boolean feriesSautesAffiches() { return present("serie-feries-sautes"); }
    public boolean ferieSauteAffiche(LocalDate jour) { return present("serie-ferie-saute-" + jour); }
    public String ferieSaute(LocalDate jour) { return texte("serie-ferie-saute-" + jour); }
    public int nombreFeriesSautes() { return trouver("serie-ferie-saute-").size(); }

    public boolean selecteurPraticienPresent() { return present("serie-praticien"); }
    public void verifier() { cliquer("serie-verifier"); }
    public boolean erreurChampAffichee(String champ) { return present("serie-" + champ + "-erreur"); }
    public String erreurChamp(String champ) { return texte("serie-" + champ + "-erreur"); }

    // ---- simulation ----
    public SerieDialogPage attendreSimulation() {
        visible("serie-simulation");
        attente.until(d -> !present("serie-chargement"));
        return this;
    }

    public int nombreOccurrences() { return trouver("serie-occurrence-").size(); }
    public boolean aucunConflitAffiche() { return present("serie-aucun-conflit"); }
    public boolean compteurConflitsAffiche() { return present("serie-nombre-conflits"); }
    public String texteConflits() { return texte("serie-nombre-conflits"); }
    public boolean occurrenceEnConflit(int i) { return present("serie-conflit-" + i); }
    public boolean boutonCreerPresent() { return present("serie-creer"); }
    public boolean boutonCreerSauterPresent() { return present("serie-creer-sauter"); }
    public String resume() { return texte("serie-resume"); }

    public SerieDialogPage ajuster() {
        cliquer("serie-ajuster");
        visible("serie-saisie");
        return this;
    }

    public void creer() { cliquer("serie-creer"); }
    public void creerEnSautant() { cliquer("serie-creer-sauter"); }
    public boolean erreurAffichee() { return present("serie-erreur"); }
    public String erreur() { return texte("serie-erreur"); }

    public void attendreFerme() {
        attente.until(d -> !present("serie-titre"));
    }
}
