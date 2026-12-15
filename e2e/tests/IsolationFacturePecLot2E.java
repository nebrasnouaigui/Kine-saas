package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.WebDriver;
import pages.ConnexionPage;
import pages.FacturePecPage;
import support.ApiClient;
import support.Config;
import support.FacturationApi;
import support.FacturationDb;
import support.FacturePecE2EBase;
import support.PecApi;

/** S6b lot 2 : séparation entre cabinets pour la génération, la lecture et l'avoir d'une facture CNAM (404 uniforme, aucune écriture, suites de numéros indépendantes). */
class IsolationFacturePecLot2E extends FacturePecE2EBase {

    /** Facture CNAM du cabinet B (kiné B, patient fictif de B, 3 séances EFFECTUE) ; nettoyée par la base. Retourne {pecId, factureId, numéro}. */
    private String[] factureDeB() {
        Patient pb = patientB();
        ApiClient b = kineB();
        String pecId = PecApi.creer(b, PecApi.corps(pb.id(), PecApi.numeroUnique(), 3)).path("id").asText();
        PecApi.accorder(b, pecId, "ACCORDEE", 3);
        for (int i = 0; i < 3; i++) FacturationApi.seanceEffectuee(b, pb.id(), jour(i), pecId, false);
        assertThat(PecApi.confirmer(b, pecId).statut()).isEqualTo(200);
        JsonNode f = FacturationApi.genererPecOk(b, pecId);
        return new String[] {pecId, f.path("id").asText(), f.path("numeroAffiche").asText()};
    }

    private long compteurB() {
        return FacturationDb.dernierNumero(cabinetB, "FACTURE_ESSAI", anneeCourante());
    }

    @Test
    @DisplayName("Isolation lot 2 (API, B vers A) : le kiné de B reçoit 404 identique à un identifiant inconnu sur POST /pec/<A>/facture, GET /factures-pec/<A>, POST avoir, GET /factures/<A> ; la facture de A est intacte, aucun numéro consommé, rien dans la réponse")
    void cabinet_b_ne_genere_ni_ne_lit_ni_n_annule_la_facture_de_a() {
        PecPrete pec = pecAvecSeances(3, 0);
        FacturationApi.genererPecOk(kine, pec.id());
        String factureA = FacturationDb.texteUn("select id::text from facture where pec_id = ?::uuid", pec.id());
        List<String> avant = FacturationDb.ligneFacture(factureA);
        long compteurA = essaiAvant();
        long compteurB = compteurB();
        long facturesB = FacturationDb.compterFacturesCabinet(cabinetB);
        ApiClient b = kineB();

        ApiClient.Reponse inconnu = FacturationApi.lireFacturePec(b, UUID.randomUUID().toString());
        assertThat(inconnu.statut()).isEqualTo(404);
        ApiClient.Reponse[] reponses = {
            FacturationApi.genererPec(b, pec.id(), 3, 34_500),
            FacturationApi.lireFacturePec(b, factureA),
            FacturationApi.avoirPec(b, factureA, "AUTRE"),
            FacturationApi.lireFacture(b, factureA),
            FacturationApi.avoir(b, factureA, "AUTRE"),
            FacturationApi.apercuPec(b, pec.id()),
        };
        for (ApiClient.Reponse r : reponses) {
            assertThat(r.statut()).isEqualTo(404);
            assertThat(r.code()).isEqualTo(inconnu.code());
            assertThat(r.corps()).doesNotContain(pec.patient().nom()).doesNotContain(pec.code()).doesNotContain(numeroEssai(compteurA));
        }
        assertThat(FacturationApi.genererPec(b, UUID.randomUUID().toString(), 3, 34_500).statut()).isEqualTo(404);
        assertThat(FacturationDb.ligneFacture(factureA)).as("facture de A intacte").isEqualTo(avant);
        assertThat(essaiAvant()).isEqualTo(compteurA);
        assertThat(compteurB()).isEqualTo(compteurB);
        assertThat(FacturationDb.compterFacturesCabinet(cabinetB)).isEqualTo(facturesB);
        assertThat(FacturationDb.compterFacturesPec(pec.id())).isEqualTo(1);
    }

    @Test
    @DisplayName("Isolation lot 2 (API, A vers B) : le kiné de A reçoit 404 sur la facture CNAM, l'aperçu, la génération et l'avoir de B ; les suites de numéros des deux cabinets sont indépendantes")
    void cabinet_a_ne_voit_pas_la_facture_de_b_et_suites_independantes() {
        long compteurA = essaiAvant();
        long compteurBAvant = compteurB();
        String[] fb = factureDeB();
        assertThat(compteurB()).isEqualTo(compteurBAvant + 1);
        assertThat(fb[2]).isEqualTo(numeroEssai(compteurBAvant + 1));
        assertThat(essaiAvant()).as("la suite de A n'a pas bougé").isEqualTo(compteurA);

        assertThat(FacturationApi.lireFacturePec(kine, fb[1]).statut()).isEqualTo(404);
        assertThat(FacturationApi.avoirPec(kine, fb[1], "AUTRE").statut()).isEqualTo(404);
        assertThat(FacturationApi.genererPec(kine, fb[0], 3, 34_500).statut()).isEqualTo(404);
        assertThat(FacturationApi.apercuPec(kine, fb[0]).statut()).isEqualTo(404);
        assertThat(FacturationApi.lireFacturePec(kineB(), fb[1]).statut()).isEqualTo(200);
        assertThat(FacturationDb.ligneFacture(fb[1]).get(2)).as("facture de B intacte").isEqualTo("EMISE");
        assertThat(FacturationDb.compterFacturesPec(fb[0])).isEqualTo(1);
    }

    @Test
    @DisplayName("Isolation lot 2 (écran) : le kiné de B ouvre /factures-pec/<facture de A> : erreur, aucun document, ni numéro, ni nom, ni code de PEC de A ; idem de A vers B ; chacun ouvre sa propre facture")
    void ecran_facture_cnam_d_un_autre_cabinet_introuvable() {
        PecPrete pec = pecAvecSeances(3, 0);
        JsonNode fa = FacturationApi.genererPecOk(kine, pec.id());
        String factureA = fa.path("id").asText();
        String[] fb = factureDeB();

        new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_B, Config.MDP_KINE_B);
        FacturePecPage pageB = new FacturePecPage(driver);
        pageB.ouvrirUrl("/factures-pec/" + factureA);
        pageB.attendreErreur();
        assertThat(pageB.documentAffiche()).isFalse();
        assertThat(driver.getPageSource()).doesNotContain(pec.code()).doesNotContain(pec.patient().nom());
        pageB.ouvrirUrl("/factures-pec/" + fb[1]);
        assertThat(norm(pageB.attendreCharge().numero())).contains(fb[2]);

        WebDriver autre = nouveauNavigateur();
        new ConnexionPage(autre).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO);
        FacturePecPage pageA = new FacturePecPage(autre);
        pageA.ouvrirUrl("/factures-pec/" + fb[1]);
        pageA.attendreErreur();
        assertThat(pageA.documentAffiche()).isFalse();
        assertThat(autre.getPageSource()).doesNotContain(fb[0]);
        pageA.ouvrirUrl("/factures-pec/" + factureA);
        assertThat(norm(pageA.attendreCharge().numero())).contains(fa.path("numeroAffiche").asText());
    }
}
