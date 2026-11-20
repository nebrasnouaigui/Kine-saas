package tests;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.JavascriptExecutor;
import pages.ConnexionPage;
import pages.PatientDetailPage;
import pages.PatientsListePage;
import pages.ShellPage;
import support.Config;
import support.E2EBase;
import support.Fixtures;

/**
 * S2, bascule fr/ar et RTL. L'arabe est volontairement masqué (environment.arabeActif = false, revue S1 M-6) : le premier test
 * constate cet état ; le second (RTL de bout en bout) est prêt mais désactivé tant que le drapeau est à false.
 */
class I18nPatientsE2E extends E2EBase {

    private String attributHtml(String nom) {
        return (String) ((JavascriptExecutor) driver).executeScript("return document.documentElement.getAttribute(arguments[0])", nom);
    }

    @Test
    @DisplayName("i18n : l'arabe n'est pas exposé (pas de bouton de bascule), l'interface patients est en français, lang=fr dir=ltr, même si ar est mémorisé")
    void arabe_non_expose_francais_ltr() {
        ShellPage shell = new ConnexionPage(driver).ouvrir().seConnecter(Config.SECRETAIRE_A, Config.MDP_DEMO);
        assertThat(shell.boutonBasculeLanguePresent()).as("bouton de bascule fr/ar").isFalse();
        new PatientsListePage(driver).ouvrir();
        assertThat(attributHtml("lang")).isEqualTo("fr");
        assertThat(attributHtml("dir")).isEqualTo("ltr");
        assertThat(new PatientDetailPage(driver).ouvrir(Fixtures.idDemo("P03")).etatConsentement()).isEqualTo("Consentement non recueilli");

        // préférence « ar » mémorisée alors que l'arabe est masqué : repli sur le français
        ((JavascriptExecutor) driver).executeScript("localStorage.setItem('kine.langue', 'ar')");
        driver.navigate().refresh();
        new PatientDetailPage(driver).attendreCharge();
        assertThat(attributHtml("lang")).isEqualTo("fr");
        assertThat(attributHtml("dir")).isEqualTo("ltr");
    }

    @Test
    @Disabled("L'arabe est désactivé (environment.arabeActif = false) : aucun bouton de bascule dans l'application servie. Test prêt, non validé.")
    @DisplayName("i18n : bascule fr -> ar met dir=rtl et traduit la fiche ; retour fr remet dir=ltr")
    void bascule_arabe_rtl_puis_retour_francais() {
        ShellPage shell = new ConnexionPage(driver).ouvrir().seConnecter(Config.SECRETAIRE_A, Config.MDP_DEMO);
        PatientDetailPage fiche = new PatientDetailPage(driver).ouvrir(Fixtures.idDemo("P03"));
        String francais = fiche.etatConsentement();
        shell.cliquerBascule();
        attente().until(d -> "rtl".equals(attributHtml("dir")));
        assertThat(attributHtml("lang")).isEqualTo("ar");
        assertThat(fiche.etatConsentement()).isNotEqualTo(francais);
        shell.cliquerBascule();
        attente().until(d -> "ltr".equals(attributHtml("dir")));
        assertThat(fiche.etatConsentement()).isEqualTo(francais);
    }
}
