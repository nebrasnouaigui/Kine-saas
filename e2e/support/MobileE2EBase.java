package support;

import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.chrome.ChromeDriver;

/**
 * Base des e2e mobiles (S-UI, R11 : Chrome seulement) : fenêtre émulée 390 x 844 (téléphone), mêmes comptes de test que les e2e à 1366 px.
 * Les tests existants ne passent pas par cette classe : ils restent à leur taille d'origine.
 */
public abstract class MobileE2EBase extends E2EBase {
    protected static final int LARGEUR = 390;
    protected static final int HAUTEUR = 844;

    @BeforeEach
    void emulerTelephone() {
        ((ChromeDriver) driver).executeCdpCommand(
                "Emulation.setDeviceMetricsOverride",
                Map.of("width", LARGEUR, "height", HAUTEUR, "deviceScaleFactor", 2, "mobile", true));
    }

    /** Assertion commune à chaque écran mobile : la largeur du document ne dépasse pas celle de la fenêtre. */
    protected boolean aucunDefilementHorizontal() {
        return Boolean.TRUE.equals(((JavascriptExecutor) driver).executeScript(
                "return document.documentElement.scrollWidth <= window.innerWidth"));
    }

    /** Pose dir="rtl" à la main (texte français, aucune traduction) pour contrôler la mise en page en lecture de droite à gauche. */
    protected void injecterRtl() {
        ((JavascriptExecutor) driver).executeScript("document.documentElement.setAttribute('dir', 'rtl')");
    }

    protected void retirerRtl() {
        ((JavascriptExecutor) driver).executeScript("document.documentElement.setAttribute('dir', 'ltr')");
    }
}
