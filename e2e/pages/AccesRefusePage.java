package pages;

import org.openqa.selenium.WebDriver;

/** Page « Cette partie est réservée au kiné » (S-UI-3a, U3a.7) : affichée à la place de la redirection silencieuse vers l'agenda. */
public class AccesRefusePage extends BasePage {

    public AccesRefusePage(WebDriver driver) {
        super(driver);
    }

    public AccesRefusePage attendreAffichee() {
        attente.until(d -> chemin().startsWith("/acces-refuse"));
        visible("acces-refuse");
        return this;
    }

    public boolean affichee() { return present("acces-refuse"); }
    public String titre() { return texte("acces-refuse-titre"); }
    public String explication() { return texte("acces-refuse-texte"); }
    public boolean lienAgendaPresent() { return present("acces-refuse-lien-agenda"); }

    public void retournerALAgenda() { cliquer("acces-refuse-lien-agenda"); }
}
