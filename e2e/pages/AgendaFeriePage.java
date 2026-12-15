package pages;

import java.time.LocalDate;
import org.openqa.selenium.WebDriver;

/** Agenda : bandeau « Férié : libellé » d'un jour (S3b-3) et nombre de séances planifiées ce jour-là. */
public class AgendaFeriePage extends AgendaPage {

    public AgendaFeriePage(WebDriver driver) {
        super(driver);
    }

    public boolean bandeauAffiche(LocalDate jour) { return present("jour-ferie-" + jour); }
    public String bandeau(LocalDate jour) { return texte("jour-ferie-" + jour); }
    public boolean seancesAffichees(LocalDate jour) { return present("jour-ferie-seances-" + jour); }
    public String seances(LocalDate jour) { return texte("jour-ferie-seances-" + jour); }
    public String roleBandeau(LocalDate jour) { return visible("jour-ferie-" + jour).getAttribute("role"); }
    /** Nom accessible de la section du jour (aria-label = titre du jour en toutes lettres). */
    public String nomAccessibleJour(LocalDate jour) { return visible("jour-" + jour).getAttribute("aria-label"); }

    public AgendaFeriePage attendreBandeau(LocalDate jour) {
        visible("jour-ferie-" + jour);
        return this;
    }
}
