package tests;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.chrome.ChromeDriver;
import pages.CataloguePage;
import pages.ConnexionPage;
import support.Config;
import support.E2EBase;

/** S-UI-1b (U1b.8) : catalogue `/ui` en DEMO, à 1400 px (taille de E2EBase) et à 390 x 844 (émulation CDP posée dans le test). Additif. */
class CatalogueUiE2E extends E2EBase {

    private void emulerTelephone() {
        ((ChromeDriver) driver).executeCdpCommand("Emulation.setDeviceMetricsOverride",
                Map.of("width", 390, "height", 844, "deviceScaleFactor", 2, "mobile", true));
    }

    private boolean aucunDefilementHorizontal() {
        return Boolean.TRUE.equals(((JavascriptExecutor) driver).executeScript("return document.documentElement.scrollWidth <= window.innerWidth"));
    }

    private void verifier(boolean mobile) {
        new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO);
        CataloguePage c = new CataloguePage(driver).ouvrir();

        for (String s : CataloguePage.SECTIONS) {
            assertThat(c.sectionVisible(s)).as("section " + s + " visible").isTrue();
        }
        assertThat(c.nombreBadges()).as("badges des nuances").isGreaterThanOrEqualTo(5);
        for (int i = 0; i < c.nombreBadges(); i++) {
            assertThat(c.motDuBadge(i)).as("badge " + i + " : un mot").isNotBlank();
            assertThat(c.badgeAUneIcone(i)).as("badge " + i + " : une icône").isTrue();
        }
        assertThat(c.texteDeblocage("kine")).isNotBlank();
        assertThat(c.boutonsDeblocage("kine")).as("le kiné peut agir : une action").isEqualTo(1);
        assertThat(c.texteDeblocage("secretaire")).contains("Demandez au kiné");
        assertThat(c.boutonsDeblocage("secretaire")).as("la secrétaire n'a pas de bouton").isZero();
        assertThat(c.boutonsDeblocage("sans-issue")).isZero();

        c.ouvrirAide("pec");
        assertThat(c.titreAide()).isNotBlank();
        c.fermerAideParEchap();
        assertThat(c.sectionVisible("aide")).as("retour sur le catalogue après la fermeture").isTrue();
        if (mobile) assertThat(aucunDefilementHorizontal()).as("/ui sans défilement horizontal à 390 px").isTrue();
    }

    @Test
    @DisplayName("U1b.8 à 1400 px : /ui en DEMO affiche 8 sections, badges mot et icône, déblocage selon le rôle, feuille d'aide fermée par Échap")
    void catalogue_en_demo_grand_ecran() {
        verifier(false);
    }

    @Test
    @DisplayName("U1b.8 à 390 x 844 : /ui en DEMO affiche 8 sections, badges mot et icône, déblocage selon le rôle, feuille d'aide fermée par Échap, sans débordement")
    void catalogue_en_demo_mobile() {
        emulerTelephone();
        verifier(true);
    }
}
