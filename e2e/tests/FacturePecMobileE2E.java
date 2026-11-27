package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import pages.AvoirDialogPage;
import pages.ConnexionPage;
import pages.FacturationPecPage;
import pages.FacturePecPage;
import pages.GenererFacturePecDialogPage;
import pages.PecDetailPage;
import support.Config;
import support.FacturationApi;
import support.FacturePecE2EBase;

/**
 * S-UI-3b E1 : parcours de la facture CNAM à 390 x 844 (téléphone). Kiné : aperçu, génération, avoir, nouvelle facture. Secrétaire : lecture seule
 * (« La facture CNAM est gérée par le kiné », aucun bouton de facturation, document refusé). Kiné du cabinet B : la facture du cabinet A reste introuvable.
 * L'émulation du téléphone est posée ici (même commande que {@code MobileE2EBase}) car la base de fixtures de facturation est héritée.
 */
class FacturePecMobileE2E extends FacturePecE2EBase {

    @BeforeEach
    void emulerTelephone() {
        emuler(driver);
    }

    private static void emuler(WebDriver d) {
        ((ChromeDriver) d).executeCdpCommand("Emulation.setDeviceMetricsOverride", Map.of("width", 390, "height", 844, "deviceScaleFactor", 2, "mobile", true));
    }

    private static boolean aucunDefilementHorizontal(WebDriver d) {
        return Boolean.TRUE.equals(((JavascriptExecutor) d).executeScript("return document.documentElement.scrollWidth <= window.innerWidth"));
    }

    /** Amène l'élément au centre : la barre basse fixe recouvre sinon le bas de page (piège des e2e mobiles). */
    private void centrer(String testid) {
        WebElement e = attente().until(d -> d.findElement(By.cssSelector("[data-testid='" + testid + "']")));
        ((JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView({block:'center'})", e);
    }

    private boolean present(String testid) {
        return !driver.findElements(By.cssSelector("[data-testid='" + testid + "']")).isEmpty();
    }

    @Test
    @DisplayName("S-UI-3b E1 à 390 px, KINÉ : aperçu de facturation, génération (mode essai), facture lisible, avoir (motif obligatoire), facture annulée, nouvelle facture : sans défilement horizontal")
    void kine_apercu_generation_avoir_nouvelle_facture() {
        PecPrete pec = pecAvecSeances(3, 0);
        long avant = essaiAvant();
        kineConnecte();

        FacturationPecPage panneau = new FacturationPecPage(driver).ouvrir(pec.id());
        panneau.attendreFacturables(3);
        assertThat(panneau.faites()).contains("3");
        assertThat(panneau.refusPresent()).as("rien ne bloque la génération").isFalse();
        assertThat(aucunDefilementHorizontal(driver)).as("aperçu sans défilement horizontal").isTrue();
        centrer("facturation-generer");
        assertThat(panneau.genererActif()).isTrue();

        GenererFacturePecDialogPage dialogue = panneau.generer();
        assertThat(dialogue.modeEssaiPresent()).as("la génération annonce le mode essai").isTrue();
        assertThat(dialogue.modeEssai()).contains("sans valeur fiscale");
        assertThat(aucunDefilementHorizontal(driver)).as("boîte de génération sans défilement horizontal").isTrue();
        centrer("generer-confirmer");
        FacturePecPage facture = dialogue.confirmer();
        String origineId = factureIdDeLUrl();
        assertThat(norm(facture.numero())).as("numéro de la suite d'essai").contains(norm(numeroEssai(avant + 1)));
        assertThat(facture.titreEssaiPresent()).isTrue();
        assertThat(facture.imprimerPresent()).isTrue();
        assertThat(facture.avoirPresent()).isTrue();
        assertThat(aucunDefilementHorizontal(driver)).as("facture sans défilement horizontal").isTrue();

        centrer("facture-pec-avoir");
        AvoirDialogPage avoir = facture.annulerParAvoir();
        assertThat(avoir.aide()).as("l'avoir explique ce qui change et que cela ne se défait pas").isNotBlank();
        assertThat(aucunDefilementHorizontal(driver)).isTrue();
        centrer("avoir-confirmer");
        avoir.confirmer(); // ERREUR : aucun motif choisi
        avoir.attendreMotifErreur();
        assertThat(avoir.motifErreur()).isNotBlank();
        assertThat(FacturationDbCompte.factures(pec.id())).as("aucun avoir écrit sans motif").isEqualTo(1);
        centrer("avoir-motif-ERREUR_PATIENT");
        avoir.choisirMotif("ERREUR_PATIENT");
        centrer("avoir-confirmer");
        avoir.confirmer();
        avoir.attendreFerme();
        facture.attendreCharge();
        attente().until(d -> !factureIdDeLUrl().equals(origineId));
        assertThat(facture.type()).containsIgnoringCase("avoir");
        assertThat(FacturationDbCompte.factures(pec.id())).as("la facture et son avoir").isEqualTo(2);

        centrer("facture-pec-origine");
        FacturePecPage origine = facture.suivreOrigine();
        assertThat(origine.filigraneAnnuleePresent()).as("la facture d'origine est marquée annulée").isTrue();
        assertThat(aucunDefilementHorizontal(driver)).isTrue();
        centrer("facture-pec-nouvelle");
        FacturationPecPage nouveau = origine.nouvelleFacture();
        nouveau.attendreFacturables(3);
        assertThat(nouveau.genererPresent()).as("les séances libérées sont de nouveau facturables").isTrue();
        assertThat(aucunDefilementHorizontal(driver)).isTrue();
    }

    @Test
    @DisplayName("S-UI-3b E1 à 390 px, SECRÉTAIRE : la fiche PEC est en lecture seule (« La facture CNAM est gérée par le kiné », ni panneau ni bouton de facturation) et la facture CNAM est refusée à l'écran comme à l'API")
    void secretaire_lecture_seule() {
        PecPrete pec = pecAvecSeances(3, 0);
        JsonNode f = FacturationApi.genererPecOk(kine, pec.id());
        String id = f.path("id").asText();
        long avant = essaiAvant();
        long factures = FacturationDbCompte.factures(pec.id());

        secretaireConnectee();
        PecDetailPage fiche = new PecDetailPage(driver).ouvrir(pec.id());
        assertThat(fiche.affichee()).isTrue();
        centrer("etape-FACTURE");
        assertThat(driver.findElement(By.cssSelector("[data-testid='etape-FACTURE']")).getText()).as("la secrétaire lit que la facture CNAM est gérée par le kiné").contains("La facture CNAM est gérée par le kiné.");
        assertThat(present("action-reservee")).as("pas d'action principale proposée à la secrétaire (facture inconnue d'elle, D-134)").isFalse();
        for (String interdit : new String[] {"facturation-titre", "facturation-generer", "pec-apercu-facture", "pec-imprimer-facture", "pec-confirmer"}) {
            assertThat(present(interdit)).as(interdit + " absent pour la secrétaire").isFalse();
        }
        assertThat(aucunDefilementHorizontal(driver)).isTrue();

        FacturePecPage page = new FacturePecPage(driver);
        page.ouvrirUrl("/factures-pec/" + id);
        page.attendreErreur();
        assertThat(page.documentAffiche()).isFalse();
        assertThat(page.texteComplet()).doesNotContain(numeroEssai(avant)).doesNotContain(pec.patient().nom());
        assertThat(aucunDefilementHorizontal(driver)).isTrue();

        assertThat(secretaireApi.get("/api/v1/pec/" + pec.id() + "/facturation").statut()).isEqualTo(403);
        assertThat(FacturationApi.avoirPec(secretaireApi, id, "AUTRE").statut()).isEqualTo(403);
        assertThat(FacturationDbCompte.factures(pec.id())).as("aucune écriture").isEqualTo(factures);
        assertThat(essaiAvant()).isEqualTo(avant);
    }

    @Test
    @DisplayName("S-UI-3b E1 à 390 px, SÉPARATION DES CABINETS : le kiné du cabinet B ne voit ni la facture CNAM ni la fiche PEC du cabinet A (état d'erreur, aucun nom ni numéro)")
    void kine_b_ne_voit_pas_la_facture_de_a() {
        PecPrete pec = pecAvecSeances(3, 0);
        JsonNode f = FacturationApi.genererPecOk(kine, pec.id());
        String id = f.path("id").asText();
        long avant = essaiAvant();

        WebDriver b = nouveauNavigateur();
        emuler(b);
        support.Fixtures.preparerKineB();
        new ConnexionPage(b).ouvrir().seConnecter(Config.KINE_B, Config.MDP_KINE_B);
        FacturePecPage page = new FacturePecPage(b);
        page.ouvrirUrl("/factures-pec/" + id);
        page.attendreErreur();
        assertThat(page.documentAffiche()).isFalse();
        assertThat(page.texteComplet()).doesNotContain(numeroEssai(avant)).doesNotContain(pec.patient().nom()).doesNotContain(pec.code());
        assertThat(aucunDefilementHorizontal(b)).isTrue();

        FacturationPecPage panneau = new FacturationPecPage(b);
        panneau.ouvrirUrl("/pec/" + pec.id());
        attente(b).until(d -> !d.findElements(By.cssSelector("[data-testid='pec-introuvable']")).isEmpty() || !d.findElements(By.cssSelector("[data-testid='pec-chargement-erreur']")).isEmpty());
        assertThat(b.findElements(By.cssSelector("[data-testid='facturation-titre']"))).isEmpty();
        assertThat(b.findElement(By.tagName("body")).getText()).doesNotContain(pec.patient().nom()).doesNotContain(pec.code());
    }

    /** Lecture SQL du nombre de factures d'une PEC (facture + avoirs). */
    private static final class FacturationDbCompte {
        static long factures(String pecId) {
            return support.FacturationDb.compterFacturesPec(pecId);
        }
    }
}
