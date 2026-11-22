package pages;

import org.openqa.selenium.WebDriver;

/** Agenda avec l'action « Encaisser » des séances EFFECTUE (S6a T2). Étend la page PEC : pastille et signaux restent lisibles. */
public class AgendaEncaissementPage extends PecAgendaPage {

    public AgendaEncaissementPage(WebDriver driver) {
        super(driver);
    }

    public boolean encaisserPresent(String rdvId) { return present("rdv-encaisser-" + rdvId); }

    public EncaissementDialogPage encaisser(String rdvId) {
        cliquer("rdv-encaisser-" + rdvId);
        return new EncaissementDialogPage(driver).attendreOuvert();
    }
}
