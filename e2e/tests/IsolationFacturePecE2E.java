package tests;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.FacturationPecPage;
import pages.MemoirePage;
import pages.PecDetailPage;
import support.ApiClient;
import support.FacturePecE2EBase;

/** S6b lot 1 : séparation entre cabinets pour l'aperçu de facture et le mémoire de séances (404 uniforme, rien à l'écran). */
class IsolationFacturePecE2E extends FacturePecE2EBase {

    @Test
    @DisplayName("Isolation (API) : le kiné du cabinet B reçoit 404 sur l'aperçu et le mémoire d'une PEC du cabinet A, identique à un identifiant inconnu")
    void cabinet_b_ne_voit_ni_apercu_ni_memoire_de_a_api() {
        PecPrete pec = pecAvecSeances(3, 0);
        ApiClient b = kineB();
        ApiClient.Reponse inconnu = b.get("/api/v1/pec/" + UUID.randomUUID() + "/facturation");
        assertThat(inconnu.statut()).isEqualTo(404);

        for (String chemin : new String[] {"/facturation", "/memoire-seances"}) {
            ApiClient.Reponse r = b.get("/api/v1/pec/" + pec.id() + chemin);
            assertThat(r.statut()).as(chemin).isEqualTo(404);
            assertThat(r.code()).isEqualTo(inconnu.code());
            assertThat(r.corps()).doesNotContain(pec.patient().nom()).doesNotContain(pec.code());
        }
        assertThat(b.get("/api/v1/pec/" + UUID.randomUUID() + "/memoire-seances").statut()).isEqualTo(404);
    }

    @Test
    @DisplayName("Isolation (écran) : le kiné du cabinet B ouvre /pec/<id de A>/memoire et la fiche : introuvable, ni nom, ni code, ni date de A")
    void cabinet_b_ne_voit_rien_de_a_a_l_ecran() {
        PecPrete pec = pecAvecSeances(3, 0);
        new pages.ConnexionPage(driver).ouvrir().seConnecter(support.Config.KINE_B, support.Config.MDP_KINE_B);

        PecDetailPage fiche = new PecDetailPage(driver).ouvrir(pec.id());
        assertThat(fiche.introuvable()).isTrue();
        assertThat(new FacturationPecPage(driver).panneauPresent()).isFalse();

        new MemoirePage(driver).ouvrirUrl("/pec/" + pec.id() + "/memoire");
        attente().until(d -> driver.findElements(org.openqa.selenium.By.cssSelector("[data-testid='memoire-erreur']")).size() == 1
                || driver.findElements(org.openqa.selenium.By.cssSelector("[data-testid='memoire-document']")).size() == 1);
        assertThat(driver.findElements(org.openqa.selenium.By.cssSelector("[data-testid='memoire-document']"))).isEmpty();
        assertThat(driver.getPageSource()).doesNotContain(pec.code()).doesNotContain(pec.patient().nom());
    }
}
