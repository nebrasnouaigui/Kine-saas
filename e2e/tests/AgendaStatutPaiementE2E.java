package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import pages.AgendaEncaissementPage;
import pages.EncaissementDialogPage;
import support.AgendaApi;
import support.FacturationApi;
import support.FacturePecE2EBase;

/**
 * S-UI-3b, D-120 : la carte d'agenda annonce l'état de paiement de la séance faite. À 390 x 844 (vue Jour), séance d'un patient hors CNAM faite aujourd'hui :
 * « Faite » (aucun encaissement) puis « Faite, à encaisser » (encaissement ouvert) puis « Faite, paiement partiel » puis « Faite et payée »
 * (data-code EFFECTUE, EFFECTUE_A_ENCAISSER, EFFECTUE_PARTIEL, EFFECTUE_PAYEE). Le libellé de l'action passe de « Encaisser » à « Encaisser le reste ».
 */
class AgendaStatutPaiementE2E extends FacturePecE2EBase {

    @BeforeEach
    void emulerTelephone() {
        ((ChromeDriver) driver).executeCdpCommand("Emulation.setDeviceMetricsOverride", Map.of("width", 390, "height", 844, "deviceScaleFactor", 2, "mobile", true));
    }

    private void centrer(String testid) {
        WebElement e = attente().until(d -> d.findElement(By.cssSelector("[data-testid='" + testid + "']")));
        ((JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView({block:'center'})", e);
    }

    private String texteBouton(String testid) {
        return driver.findElement(By.cssSelector("[data-testid='" + testid + "']")).getText().trim();
    }

    @Test
    @DisplayName("S-UI-3b D-120 à 390 px : après encaissement, la carte d'agenda passe de « Faite, à encaisser » à « Faite, paiement partiel » puis « Faite et payée » (data-code), et l'action d'encaissement suit")
    void carte_agenda_a_encaisser_partiel_payee() {
        Patient p = patientUnique();
        JsonNode rdv = FacturationApi.seanceEffectuee(kine, p.id(), AgendaApi.aujourdhui());
        String id = rdv.path("id").asText();

        kineConnecte();
        AgendaEncaissementPage agenda = new AgendaEncaissementPage(driver);
        agenda.attendreCharge();
        agenda.attendreCarte(id);
        centrer("rdv-" + id);
        assertThat(agenda.codeStatut(id)).as("séance faite, aucun encaissement").isEqualTo("EFFECTUE");
        assertThat(agenda.statutTexte(id)).isEqualTo("Faite");
        assertThat(texteBouton("rdv-encaisser-" + id)).isEqualTo("Encaisser");

        // ouverture de l'encaissement (tarif 11,500) puis fermeture sans payer : « à encaisser »
        centrer("rdv-encaisser-" + id);
        EncaissementDialogPage d = agenda.encaisser(id);
        d.saisirTarif("11,500");
        d.ouvrirEtAttendreResume();
        centrer("encaissement-fermer");
        d.fermer();
        d.attendreFerme();
        attente().until(x -> agenda.codeStatut(id).equals("EFFECTUE_A_ENCAISSER"));
        assertThat(agenda.statutTexte(id)).isEqualTo("Faite, à encaisser");
        assertThat(texteBouton("rdv-encaisser-" + id)).as("rien n'est encore payé").isEqualTo("Encaisser");

        // paiement partiel de 5 DT : « paiement partiel », action « Encaisser le reste »
        centrer("rdv-encaisser-" + id);
        EncaissementDialogPage d2 = agenda.encaisser(id).ouvrirEtAttendreResume(); // rappel idempotent : la boîte s'ouvre toujours sur le tarif
        d2.paiement().attendreAffiche().saisirMontant("5").choisirMode("ESPECES");
        centrer("paiement-enregistrer");
        d2.paiement().enregistrer();
        d2.attendreMessagePaiement();
        centrer("encaissement-fermer");
        d2.fermer();
        d2.attendreFerme();
        attente().until(x -> agenda.codeStatut(id).equals("EFFECTUE_PARTIEL"));
        assertThat(agenda.statutTexte(id)).isEqualTo("Faite, paiement partiel");
        assertThat(texteBouton("rdv-encaisser-" + id)).isEqualTo("Encaisser le reste");

        // le reste (6,500 DT) : « payée »
        centrer("rdv-encaisser-" + id);
        EncaissementDialogPage d3 = agenda.encaisser(id).ouvrirEtAttendreResume(); // rappel idempotent : la boîte s'ouvre toujours sur le tarif
        d3.paiement().attendreAffiche().saisirMontant("6,5").choisirMode("ESPECES");
        centrer("paiement-enregistrer");
        d3.paiement().enregistrer();
        d3.attendreMessagePaiement();
        centrer("encaissement-fermer");
        d3.fermer();
        d3.attendreFerme();
        attente().until(x -> agenda.codeStatut(id).equals("EFFECTUE_PAYEE"));
        assertThat(agenda.statutTexte(id)).isEqualTo("Faite et payée");
        assertThat(agenda.statut(id)).as("le statut métier reste EFFECTUE").isEqualTo("EFFECTUE");
        assertThat(Boolean.TRUE.equals(((JavascriptExecutor) driver).executeScript("return document.documentElement.scrollWidth <= window.innerWidth"))).isTrue();
    }
}
