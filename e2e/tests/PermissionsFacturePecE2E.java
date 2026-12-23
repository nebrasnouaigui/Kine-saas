package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.FacturePecPage;
import pages.PecDetailPage;
import support.ApiClient;
import support.FacturationApi;
import support.FacturationDb;
import support.FacturePecE2EBase;

/** S6b lot 2 : la secrétaire n'a ni le panneau, ni la facture CNAM, ni les routes (403) ; elle encaisse et facture toujours une séance hors CNAM. Utilisateur sans session : 401. */
class PermissionsFacturePecE2E extends FacturePecE2EBase {

    @Test
    @DisplayName("S6b-7 Secrétaire : panneau absent de la fiche PEC, /factures-pec/:id inaccessible à l'écran, et les trois routes d'API de facture CNAM répondent 403 ; aucune écriture")
    void secretaire_sans_panneau_ni_facture_ni_routes() {
        PecPrete pec = pecAvecSeances(3, 0);
        JsonNode f = FacturationApi.genererPecOk(kine, pec.id());
        String id = f.path("id").asText();
        long avant = essaiAvant();
        long factures = FacturationDb.compterFacturesCabinet(cabinetA);

        secretaireConnectee();
        PecDetailPage fiche = new PecDetailPage(driver).ouvrir(pec.id());
        assertThat(fiche.affichee()).isTrue();
        assertThat(driver.findElements(org.openqa.selenium.By.cssSelector("[data-testid='facturation-titre']"))).isEmpty();
        assertThat(driver.findElements(org.openqa.selenium.By.cssSelector("[data-testid='facturation-generer']"))).isEmpty();
        assertThat(driver.findElements(org.openqa.selenium.By.cssSelector("[data-testid='facturation-ouvrir-facture']"))).isEmpty();

        FacturePecPage page = new FacturePecPage(driver);
        page.ouvrirUrl("/factures-pec/" + id);
        page.attendreErreur();
        assertThat(page.documentAffiche()).isFalse();
        assertThat(page.texteComplet()).doesNotContain(numeroEssai(avant)).doesNotContain(pec.patient().nom());

        assertThat(secretaireApi.get("/api/v1/pec/" + pec.id() + "/facturation").statut()).isEqualTo(403);
        assertThat(FacturationApi.genererPec(secretaireApi, pec.id(), 3, 34_500).statut()).isEqualTo(403);
        assertThat(FacturationApi.lireFacturePec(secretaireApi, id).statut()).isEqualTo(403);
        assertThat(FacturationApi.avoirPec(secretaireApi, id, "AUTRE").statut()).isEqualTo(403);
        assertThat(FacturationDb.compterFacturesCabinet(cabinetA)).isEqualTo(factures);
        assertThat(essaiAvant()).isEqualTo(avant);
    }

    @Test
    @DisplayName("S6b-7 Secrétaire : la génération par l'API est refusée (403) AVANT toute règle : même avec un corps exact, aucune facture ; sans session : 401")
    void secretaire_ne_genere_pas_et_sans_session_401() {
        PecPrete pec = pecAvecSeances(3, 0);
        ApiClient.Reponse r = FacturationApi.genererPec(secretaireApi, pec.id(), 3, 34_500);
        assertThat(r.statut()).isEqualTo(403);
        assertThat(FacturationDb.compterFacturesPec(pec.id())).isZero();
        ApiClient anonyme = new ApiClient().demarrer();
        assertThat(anonyme.get("/api/v1/pec/" + pec.id() + "/facturation").statut()).isEqualTo(401);
        assertThat(anonyme.get("/api/v1/factures-pec/" + UUID.randomUUID()).statut()).isEqualTo(401);
    }

    @Test
    @DisplayName("S6b-7 Non-régression : la secrétaire encaisse et facture toujours une séance hors CNAM (facture de séance, hors permission CNAM)")
    void secretaire_facture_toujours_une_seance_hors_cnam() {
        Patient p = patient();
        JsonNode rdv = seanceHorsCnam(p, 0);
        long avant = essaiAvant();
        ApiClient.Reponse ouv = FacturationApi.ouvrir(secretaireApi, rdv.path("id").asText(), 26_500L);
        assertThat(ouv.statut()).isIn(200, 201);
        ApiClient.Reponse emis = FacturationApi.emettre(secretaireApi, ouv.json().path("id").asText());
        assertThat(emis.statut()).isIn(200, 201);
        assertThat(emis.json().path("numeroAffiche").asText()).isEqualTo(numeroEssai(avant + 1));
    }
}
