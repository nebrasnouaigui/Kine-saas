package tests;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.JavascriptExecutor;
import pages.AgendaPage;
import pages.ConnexionPage;
import pages.ShellPage;
import support.Config;
import support.E2EBase;

/**
 * S3 critère 7 (RTL). Comme en S2 (I18nPatientsE2E), l'arabe est volontairement masqué (environment.arabeActif = false, revue S1 M-6) :
 * aucun bouton de bascule dans l'application servie. Le premier test constate cet état ; le second (agenda en arabe, dir=rtl, aucun
 * débordement horizontal) est prêt mais désactivé tant que le drapeau est à false.
 */
class AgendaRtlE2E extends E2EBase {

    @Test
    @DisplayName("Critère 7 (état actuel) : l'arabe est masqué, l'agenda s'affiche en français, dir=ltr, sans débordement horizontal")
    void critere7_arabe_masque_agenda_en_francais_ltr() {
        ShellPage shell = new ConnexionPage(driver).ouvrir().seConnecter(Config.SECRETAIRE_A, Config.MDP_DEMO);
        assertThat(shell.boutonBasculeLanguePresent()).as("pas de bascule vers l'arabe tant que arabeActif = false").isFalse();
        AgendaPage agenda = shell.ouvrirAgenda();
        assertThat(agenda.texte("agenda-titre")).isEqualTo("Agenda");
        assertThat(attribut("dir")).isEqualTo("ltr");
        assertThat(attribut("lang")).isEqualTo("fr");
        assertThat(debordementHorizontal()).as("la mise en page de l'agenda ne déborde pas").isFalse();
    }

    @Test
    @Disabled("L'arabe est désactivé (environment.arabeActif = false) : aucun bouton de bascule dans l'application servie. Test prêt, non validé.")
    @DisplayName("Critère 7 : agenda en arabe, dir=rtl, la mise en page ne se casse pas (pas de débordement horizontal)")
    void critere7_agenda_rtl() {
        ShellPage shell = new ConnexionPage(driver).ouvrir().seConnecter(Config.SECRETAIRE_A, Config.MDP_DEMO);
        AgendaPage agenda = shell.ouvrirAgenda();
        String titreFrancais = agenda.texte("agenda-titre");
        shell.cliquerBascule();
        attente().until(d -> "rtl".equals(attribut("dir")));
        assertThat(attribut("lang")).isEqualTo("ar");
        assertThat(agenda.texte("agenda-titre")).isNotEqualTo(titreFrancais);
        assertThat(debordementHorizontal()).isFalse();
        shell.cliquerBascule();
        attente().until(d -> "ltr".equals(attribut("dir")));
    }

    private String attribut(String nom) {
        return (String) ((JavascriptExecutor) driver).executeScript("return document.documentElement.getAttribute(arguments[0])", nom);
    }

    private boolean debordementHorizontal() {
        return Boolean.TRUE.equals(((JavascriptExecutor) driver).executeScript(
                "return document.documentElement.scrollWidth > document.documentElement.clientWidth + 1"));
    }
}
