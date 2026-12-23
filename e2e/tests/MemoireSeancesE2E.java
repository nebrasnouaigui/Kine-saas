package tests;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import pages.MemoirePage;
import pages.PecDetailPage;
import support.ApiClient;
import support.Config;
import support.Db;
import support.FacturationApi;
import support.FacturationDb;
import support.FacturePecE2EBase;
import support.PecApi;

/** S6b lot 1 (T1, critères 6 et 7) : mémoire de séances imprimable, lien depuis la fiche PEC, secrétaire exclue, audit. */
class MemoireSeancesE2E extends FacturePecE2EBase {

    @Test
    @DisplayName("S6b-6 Mémoire : liste datée des séances EFFECTUE (hors hors-accord), nombre, première, dernière, fréquence, patient, depuis le lien de la fiche PEC")
    void s6b6_memoire_liste_datee_nombre_premiere_derniere_frequence_patient() {
        PecPrete pec = pecAvecSeances(10, 1);
        kineConnecte();
        PecDetailPage fiche = new PecDetailPage(driver).ouvrir(pec.id());
        assertThat(fiche.lienMemoirePresent()).as("lien mémoire sur la fiche PEC").isTrue();
        MemoirePage m = fiche.ouvrirMemoire();

        assertThat(chemin()).isEqualTo("/pec/" + pec.id() + "/memoire");
        assertThat(m.documentAffiche()).isTrue();
        assertThat(m.titre()).isEqualTo("Mémoire de séances");
        assertThat(m.patient()).contains(pec.patient().nom());
        assertThat(m.pecCode()).isEqualTo(pec.code());
        assertThat(m.nombre()).isEqualTo("10");
        assertThat(m.premiere()).isEqualTo(jourAffiche(jour(0)));
        assertThat(m.derniere()).isEqualTo(jourAffiche(jour(9)));
        assertThat(m.frequence()).contains("3");
        List<String> attendues = new ArrayList<>();
        for (int i = 0; i < 10; i++) attendues.add(jourAffiche(jour(i)));
        assertThat(m.dates()).as("10 lignes ascendantes, sans la séance hors accord du " + jourAffiche(jour(10))).containsExactlyElementsOf(attendues);
        assertThat(m.numeros()).containsExactly("1", "2", "3", "4", "5", "6", "7", "8", "9", "10");
        assertThat(m.horsAccordPresent()).as("information d'écran : séance hors accord non incluse").isTrue();
        assertThat(m.horsAccord()).contains("1");
        assertThat(m.notice()).contains("ne remplace pas une facture");
        assertThat(driver.findElement(By.tagName("app-memoire-seances-imprimable")).getText()).as("aucun montant").doesNotContain("DT");
    }

    @Test
    @DisplayName("S6b-6 Séances PLANIFIE : jamais dans la liste du mémoire")
    void s6b6_seances_non_effectuees_exclues() {
        PecPrete pec = pecAvecSeances(3, 0);
        FacturationApi.seancePlanifiee(kine, pec.patient().id(), jour(5), pec.id());
        kineConnecte();
        MemoirePage m = new MemoirePage(driver).ouvrir(pec.id());
        assertThat(m.nombre()).isEqualTo("3");
        assertThat(m.dates()).hasSize(3).doesNotContain(jourAffiche(jour(5)));
    }

    @Test
    @DisplayName("S6b-6 Impression : bouton actif ; média print émulé : actions masquées, document conservé ; window.print appelé (remplacé, aucune fenêtre)")
    void s6b6_impression_rendu_imprimable() {
        PecPrete pec = pecAvecSeances(4, 0);
        kineConnecte();
        MemoirePage m = new MemoirePage(driver).ouvrir(pec.id());
        assertThat(m.imprimerPresent()).isTrue();
        assertThat(m.imprimerActif()).isTrue();
        ((JavascriptExecutor) driver).executeScript("window.__impressions = 0; window.print = function () { window.__impressions++; };");
        m.cliquerImprimer();
        attente().until(d -> ((Number) ((JavascriptExecutor) d).executeScript("return window.__impressions")).intValue() == 1);

        ChromeDriver chrome = (ChromeDriver) driver;
        try {
            chrome.executeCdpCommand("Emulation.setEmulatedMedia", Map.of("media", "print"));
            attente().until(d -> !m.visibleParId("memoire-actions"));
            assertThat(m.visibleParId("memoire-imprimer")).as("bouton masqué à l'impression").isFalse();
            assertThat(m.visibleParId("memoire-retour")).isFalse();
            assertThat(m.visibleParId("memoire-annonce")).isFalse();
            assertThat(m.visibleParId("memoire-document")).as("document conservé").isTrue();
            assertThat(m.visibleParId("memoire-titre")).isTrue();
            assertThat(m.visibleParId("memoire-nombre")).isTrue();
            long lignes = driver.findElements(By.cssSelector("[data-testid='memoire-seance']")).stream().filter(WebElement::isDisplayed).count();
            assertThat(lignes).isEqualTo(4);
        } finally {
            chrome.executeCdpCommand("Emulation.setEmulatedMedia", Map.of("media", ""));
        }
    }

    @Test
    @DisplayName("S6b-6 PEC sans séance effectuée : message « aucune séance », aucune ligne")
    void s6b6_pec_sans_seance() {
        PecPrete pec = pecAvecSeances(0, 0);
        kineConnecte();
        MemoirePage m = new MemoirePage(driver).ouvrir(pec.id());
        assertThat(m.videPresent()).isTrue();
        assertThat(m.dates()).isEmpty();
    }

    @Test
    @DisplayName("S6b-7 Secrétaire : lien « mémoire » absent de la fiche PEC, route /pec/:id/memoire refusée, API 403")
    void s6b7_secretaire_sans_acces_au_memoire() {
        PecPrete pec = pecAvecSeances(3, 0);
        secretaireConnectee();
        PecDetailPage fiche = new PecDetailPage(driver).ouvrir(pec.id());
        assertThat(fiche.affichee()).as("la secrétaire lit la fiche PEC").isTrue();
        assertThat(fiche.lienMemoirePresent()).isFalse();

        new MemoirePage(driver).ouvrirUrl("/pec/" + pec.id() + "/memoire");
        attente().until(d -> !chemin().endsWith("/memoire"));
        assertThat(driver.findElements(By.cssSelector("[data-testid='memoire-document']"))).isEmpty();

        assertThat(secretaireApi.get("/api/v1/pec/" + pec.id() + "/memoire-seances").statut()).isEqualTo(403);
    }

    @Test
    @DisplayName("S6b-7 Mémoire : lecture seule (aucune facture ni encaissement), Cache-Control no-store, audit READ_MEMOIRE_SEANCES, réponse minimisée")
    void s6b7_memoire_lecture_seule_audit_minimisation() {
        Patient p = patientDetaille("12 rue Fictive, Tunis", "1980-05-17", "20123456");
        String pecId = PecApi.creer(kine, PecApi.corps(p.id(), PecApi.numeroUnique(), 2)).path("id").asText();
        PecApi.accorder(kine, pecId, "ACCORDEE", 2);
        FacturationApi.seanceEffectuee(kine, p.id(), jour(0), pecId, false);
        long avant = Db.compterAudit(Config.KINE_A, "READ_MEMOIRE_SEANCES");

        ApiClient.Reponse r = kine.get("/api/v1/pec/" + pecId + "/memoire-seances");
        assertThat(r.statut()).isEqualTo(200);
        assertThat(r.entete("Cache-Control")).contains("no-store");
        assertThat(r.corps()).doesNotContain("20123456").doesNotContain("1980-05-17").doesNotContain("12 rue Fictive");
        assertThat(Db.compterAudit(Config.KINE_A, "READ_MEMOIRE_SEANCES")).isEqualTo(avant + 1);
        assertThat(FacturationDb.compterFacturesPatient(p.id())).isZero();
        assertThat(FacturationDb.compterEncaissementsPatient(p.id())).isZero();
    }
}
