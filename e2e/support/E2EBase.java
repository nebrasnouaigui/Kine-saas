package support;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.WebDriverWait;

/** Base des tests : un Chrome headless par test (profil vierge), attentes explicites uniquement. */
public abstract class E2EBase {
    protected WebDriver driver;
    private final List<WebDriver> autres = new ArrayList<>();

    @BeforeAll
    static void preparerDonnees() {
        Fixtures.preparerKineB();
        // dette D-45 : un férié de test resté d'une exécution interrompue ferait sauter des dates dans les séries de toute la suite
        JoursFeriesApi.balayer(Fixtures.kineA());
        JoursFeriesApi.balayer(Fixtures.kineB());
    }

    @BeforeEach
    void ouvrirNavigateur() {
        driver = creerNavigateur();
    }

    @AfterEach
    void fermerNavigateurs() {
        if (driver != null) driver.quit();
        autres.forEach(WebDriver::quit);
        autres.clear();
    }

    /** Second navigateur isolé (autre profil, donc autres cookies) : deux utilisateurs simultanés. */
    protected WebDriver nouveauNavigateur() {
        WebDriver d = creerNavigateur();
        autres.add(d);
        return d;
    }

    private static WebDriver creerNavigateur() {
        ChromeOptions o = new ChromeOptions();
        o.addArguments("--headless=new", "--window-size=1400,1000", "--lang=fr-FR", "--disable-gpu", "--no-first-run");
        ChromeDriver d = new ChromeDriver(o);
        d.manage().timeouts().implicitlyWait(Duration.ZERO); // aucune attente implicite : uniquement des WebDriverWait
        return d;
    }

    protected static WebDriverWait attente(WebDriver d) {
        return new WebDriverWait(d, Duration.ofSeconds(15));
    }

    protected WebDriverWait attente() {
        return attente(driver);
    }
}
