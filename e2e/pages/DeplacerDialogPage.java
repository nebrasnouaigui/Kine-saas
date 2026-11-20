package pages;

import java.time.LocalDate;
import java.time.LocalTime;
import org.openqa.selenium.WebDriver;

/** Dialogue « Déplacer le rendez-vous » (date, heure, durée). */
public class DeplacerDialogPage extends ChampsAgendaPage {

    public DeplacerDialogPage(WebDriver driver) {
        super(driver);
    }

    public DeplacerDialogPage attendreOuvert() {
        visible("deplacer-titre");
        return this;
    }

    public DeplacerDialogPage date(LocalDate d) { definirValeur("deplacer-date", d.toString()); return this; }
    public DeplacerDialogPage heure(LocalTime h) { definirValeur("deplacer-heure", h.toString()); return this; }
    public DeplacerDialogPage duree(int minutes) { saisir("deplacer-duree", String.valueOf(minutes)); return this; }
    public String dateAffichee() { return valeurChamp("deplacer-date"); }
    public String heureAffichee() { return valeurChamp("deplacer-heure"); }
    public void valider() { cliquer("deplacer-valider"); }
    public boolean erreurAffichee() { return present("deplacer-erreur"); }
    public String erreur() { return texte("deplacer-erreur"); }
    public boolean conflitAffiche() { return present("deplacer-conflit"); }

    public void attendreFerme() {
        attente.until(d -> !present("deplacer-titre"));
    }
}
