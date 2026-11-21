package pages;

import org.openqa.selenium.WebDriver;

/** Dialogues de rattachement : d'une série à une PEC (depuis la PEC) et d'un rendez-vous à une PEC (depuis l'agenda). */
public final class RattacherDialogsPage {
    private RattacherDialogsPage() {}

    public static class Serie extends BasePage {
        public Serie(WebDriver driver) { super(driver); }

        public Serie attendreOuvert() {
            visible("rattacher-serie-titre");
            attente.until(d -> !present("rattacher-serie-chargement"));
            return this;
        }

        public boolean aucuneSerie() { return present("rattacher-serie-aucune"); }
        public boolean optionPresente(String serieId) { return present("rattacher-serie-option-" + serieId); }
        public String optionTexte(String serieId) { return texte("rattacher-serie-option-" + serieId); }

        public Serie choisir(String serieId) {
            cliquer("rattacher-serie-option-" + serieId);
            return this;
        }

        public void valider() { cliquer("rattacher-serie-valider"); }
        public boolean erreurPresente() { return present("rattacher-serie-erreur"); }
        public String erreur() { return texte("rattacher-serie-erreur"); }

        public void attendreFerme() {
            attente.until(d -> !present("rattacher-serie-titre"));
        }
    }

    public static class Rdv extends BasePage {
        public Rdv(WebDriver driver) { super(driver); }

        public Rdv attendreOuvert() {
            visible("rattacher-rdv-titre");
            attente.until(d -> !present("rattacher-rdv-chargement"));
            return this;
        }

        public boolean aucune() { return present("rattacher-rdv-aucune"); }
        public boolean optionPresente(String pecId) { return present("rattacher-rdv-option-" + pecId); }
        public String optionTexte(String pecId) { return texte("rattacher-rdv-option-" + pecId); }

        public Rdv choisir(String pecId) {
            cliquer("rattacher-rdv-option-" + pecId);
            return this;
        }

        public void valider() { cliquer("rattacher-rdv-valider"); }
        public boolean erreurPresente() { return present("rattacher-rdv-erreur"); }
        public String erreur() { return texte("rattacher-rdv-erreur"); }

        public void attendreFerme() {
            attente.until(d -> !present("rattacher-rdv-titre"));
        }
    }
}
