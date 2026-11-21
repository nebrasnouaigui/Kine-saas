package tests;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.JavascriptExecutor;
import pages.PecDetailPage;
import pages.PecListePage;
import pages.ShellPage;
import support.ApiClient;
import support.Config;
import support.E2EBase;
import support.Fixtures;
import support.PecApi;

/**
 * S4 (RTL). Comme en S2 et S3, l'arabe est volontairement masqué (environment.arabeActif = false) : aucun bouton de bascule. Le premier test constate
 * l'état actuel (PEC en français, dir=ltr, pas de débordement) ; le second (PEC en arabe, dir=rtl) est prêt mais désactivé.
 */
class PecRtlE2E extends E2EBase {

    private String pecDeDemo() {
        ApiClient kine = Fixtures.kineA();
        return PecApi.pecsDuPatient(kine, Fixtures.idDemo("P01")).get(0).path("id").asText();
    }

    @Test
    @DisplayName("S4 RTL (état actuel) : l'arabe est masqué, la PEC s'affiche en français, dir=ltr, sans débordement horizontal")
    void arabe_masque_pec_en_francais_ltr() {
        String id = pecDeDemo();
        ShellPage shell = new pages.ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO);
        assertThat(shell.boutonBasculeLanguePresent()).isFalse();
        PecDetailPage detail = new PecDetailPage(driver).ouvrir(id);
        assertThat(detail.cycle()).isEqualTo("Brouillon");
        assertThat(attribut("dir")).isEqualTo("ltr");
        assertThat(attribut("lang")).isEqualTo("fr");
        assertThat(debordementHorizontal()).isFalse();
        PecListePage liste = new PecListePage(driver).ouvrir(Fixtures.idDemo("P01"));
        assertThat(liste.lignes()).isNotEmpty();
        assertThat(debordementHorizontal()).isFalse();
    }

    @Test
    @Disabled("L'arabe est désactivé (environment.arabeActif = false) : aucun bouton de bascule dans l'application servie. Test prêt, non validé.")
    @DisplayName("S4 RTL : PEC en arabe, dir=rtl, le code de PEC reste lisible (dir=ltr) et la mise en page ne se casse pas")
    void pec_rtl() {
        String id = pecDeDemo();
        ShellPage shell = new pages.ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO);
        PecDetailPage detail = new PecDetailPage(driver).ouvrir(id);
        String cycleFrancais = detail.cycle();
        shell.cliquerBascule();
        attente().until(d -> "rtl".equals(attribut("dir")));
        assertThat(detail.cycle()).isNotEqualTo(cycleFrancais);
        assertThat(detail.code()).matches("\\d+/\\d{4}/\\d{4}");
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
