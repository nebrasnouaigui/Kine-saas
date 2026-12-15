package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.AgendaPage;
import pages.ConnexionPage;
import pages.PecDetailPage;
import pages.PecFormulairePage;
import pages.PecListePage;
import support.ApiClient;
import support.Config;
import support.Fixtures;
import support.PecApi;
import support.PecE2EBase;

/** S4 : séparation entre cabinets (un kiné ne voit jamais les PEC d'un autre cabinet) et droits de la secrétaire (lecture seule). */
class IsolationPecE2E extends PecE2EBase {

    private static final UUID P01 = Fixtures.idDemo("P01");

    private String pecDeA() {
        return PecApi.pecsDuPatient(kine, P01).get(0).path("id").asText();
    }

    @Test
    @DisplayName("Isolation (écran) : le kiné du cabinet B ouvre /pec/<id de A> : « introuvable », ni le code ni le patient de A à l'écran ; idem fiche patient, formulaire de création et de modification")
    void le_cabinet_b_ne_voit_pas_les_pec_de_a_a_l_ecran() {
        JsonNode e1 = PecApi.pecsDuPatient(kine, P01).get(0);
        String id = e1.path("id").asText();
        String code = e1.path("code").asText();
        new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_B, Config.MDP_KINE_B);

        PecDetailPage detail = new PecDetailPage(driver).ouvrir(id);
        assertThat(detail.introuvable()).isTrue();
        assertThat(detail.affichee()).isFalse();
        assertThat(detail.texteIntrouvable()).isNotBlank();
        assertThat(driver.getPageSource()).doesNotContain(code).doesNotContain("Amel").doesNotContain("Fictif");

        assertThat(new PecFormulairePage(driver).ouvrirModification(id).introuvable()).isTrue();
        assertThat(new PecFormulairePage(driver).ouvrirCreation(P01).introuvable()).as("créer une PEC pour un patient de A").isTrue();
        assertThat(new pages.PatientDetailPage(driver).ouvrir(P01).introuvableAffiche()).isTrue();
        assertThat(driver.getPageSource()).doesNotContain(code);
    }

    @Test
    @DisplayName("Isolation (API) : le cabinet B ne lit, ne liste, ne modifie, n'accorde, ne confirme, ne rouvre ni ne rattache rien du cabinet A ; la PEC de A reste intacte")
    void le_cabinet_b_ne_peut_rien_faire_sur_les_pec_de_a_par_l_api() {
        Patient p = patientUnique();
        JsonNode pec = pec(p.id(), 8);
        String id = pec.path("id").asText();
        long version = pec.path("version").asLong();
        serie(p.id(), 1, 14);
        JsonNode rdv = rendezVous(p.id()).get(0);
        ApiClient b = Fixtures.kineB();

        assertThat(b.get("/api/v1/pec/" + id).statut()).isEqualTo(404);
        assertThat(b.get("/api/v1/pec?patientId=" + p.id()).json().path("content")).isEmpty();
        assertThat(b.get("/api/v1/pec/pre-saisie?patientId=" + p.id()).statut()).isEqualTo(404);
        List<String> idsB = new ArrayList<>();
        b.get("/api/v1/pec?size=100").json().path("content").forEach(n -> idsB.add(n.path("id").asText()));
        assertThat(idsB).doesNotContain(id);
        assertThat(PecApi.series(b, p.id())).isEmpty();

        Map<String, Object> corps = PecApi.corps(p.id(), PecApi.numeroUnique(), 3);
        assertThat(b.ecrire("POST", "/api/v1/pec", corps).statut()).as("créer une PEC pour un patient de A").isEqualTo(404);
        Map<String, Object> maj = new LinkedHashMap<>(corps); // corps complet (PUT = remplacement) ; B ne peut pas lire la PEC de A pour le construire
        maj.remove("patientId");
        maj.put("nbPrescrites", 1);
        maj.put("version", version);
        assertThat(b.ecrire("PUT", "/api/v1/pec/" + id, maj).statut()).isEqualTo(404);
        assertThat(b.ecrire("POST", "/api/v1/pec/" + id + "/accord", Map.of("decision", "ACCORDEE", "nbAutorisees", 8, "version", version)).statut()).isEqualTo(404);
        assertThat(b.ecrire("POST", "/api/v1/pec/" + id + "/confirmation", Map.of("version", version)).statut()).isEqualTo(404);
        assertThat(b.ecrire("POST", "/api/v1/pec/" + id + "/reouverture", Map.of("version", version)).statut()).isEqualTo(404);
        assertThat(b.ecrire("POST", "/api/v1/pec/" + id + "/rattachements", Map.of("serieId", rdv.path("serieId").asText())).statut()).isEqualTo(404);
        // rattacher un rendez-vous de A, ou rattacher à une PEC de A depuis B
        assertThat(b.ecrire("PUT", "/api/v1/rendez-vous/" + rdv.path("id").asText() + "/pec", Map.of("pecId", id, "version", rdv.path("version").asLong())).statut()).isEqualTo(404);

        JsonNode apres = PecApi.lire(kine, id);
        assertThat(apres.path("version").asLong()).as("la PEC de A est intacte").isEqualTo(version);
        assertThat(apres.path("nbPrescrites").asInt()).isEqualTo(8);
        assertThat(apres.path("statutAccord").asText()).isEqualTo("EN_ATTENTE");

        // et inversement : A ne voit pas les PEC de B
        UUID b01 = Fixtures.idDemo("B01");
        JsonNode pecB = PecApi.creer(b, PecApi.corps(b01, PecApi.numeroUnique(), 5));
        assertThat(kine.get("/api/v1/pec/" + pecB.path("id").asText()).statut()).isEqualTo(404);
        assertThat(kine.get("/api/v1/pec?patientId=" + b01).json().path("content")).isEmpty();
    }

    @Test
    @DisplayName("Isolation : le même code de PEC peut exister dans deux cabinets (unicité par cabinet) sans fuite d'information (« code déjà utilisé » n'est pas répondu à B)")
    void le_code_de_pec_est_unique_par_cabinet() {
        Patient p = patientUnique();
        int numero = PecApi.numeroUnique();
        JsonNode pecA = PecApi.creer(kine, PecApi.corps(p.id(), numero, 8));
        ApiClient b = Fixtures.kineB();
        ApiClient.Reponse r = b.ecrire("POST", "/api/v1/pec", PecApi.corps(Fixtures.idDemo("B02"), numero, 4));
        assertThat(r.statut()).as(r.corps()).isEqualTo(201);
        assertThat(r.json().path("code").asText()).isEqualTo(pecA.path("code").asText());
        assertThat(r.json().path("id").asText()).isNotEqualTo(pecA.path("id").asText());
        // un doublon DANS le cabinet B reste refusé
        assertThat(b.ecrire("POST", "/api/v1/pec", PecApi.corps(Fixtures.idDemo("B03"), numero, 4)).code()).isEqualTo("CODE_PEC_DEJA_UTILISE");
    }

    @Test
    @DisplayName("Isolation (fiche et agenda de B) : le kiné de B voit seulement ses PEC dans la fiche de son patient, et aucune pastille de A dans son agenda")
    void le_kine_b_voit_ses_pec_et_aucune_pastille_de_a() {
        ApiClient b = Fixtures.kineB();
        UUID b01 = Fixtures.idDemo("B01");
        JsonNode pecB = PecApi.creer(b, PecApi.corps(b01, PecApi.numeroUnique(), 5));
        String idB = pecB.path("id").asText();
        new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_B, Config.MDP_KINE_B);

        PecListePage liste = new PecListePage(driver).ouvrir(b01);
        assertThat(liste.lignes()).contains(idB);
        assertThat(liste.code(idB)).isEqualTo(pecB.path("code").asText());
        assertThat(liste.bureau(idB)).isEqualTo("13 (Ben Arous)");
        PecDetailPage detail = liste.ouvrir(idB);
        assertThat(detail.code()).isEqualTo(pecB.path("code").asText());

        // aucun code de PEC de A (13/…/0001 et autres) dans l'agenda de B
        List<String> codesA = new ArrayList<>();
        PecApi.pecsDuPatient(kine, P01).forEach(n -> codesA.add(n.path("code").asText()));
        AgendaPage agenda = new AgendaPage(driver).ouvrir();
        for (int i = 0; i < 2; i++) {
            for (String code : codesA) assertThat(driver.getPageSource()).doesNotContain(code);
            agenda.suivant();
        }
    }

    @Test
    @DisplayName("Secrétaire : lecture seule des PEC (bureau avec son nom, compteurs) ; aucune action d'écriture à l'écran et refus 403 par l'API")
    void la_secretaire_lit_les_pec_sans_pouvoir_les_modifier() {
        ApiClient sec = secretaireApi;
        JsonNode e1 = PecApi.pecsDuPatient(kine, P01).get(0);
        String id = e1.path("id").asText();
        long version = e1.path("version").asLong();

        // API : lecture 200, écriture 403
        assertThat(sec.get("/api/v1/pec/" + id).statut()).isEqualTo(200);
        assertThat(sec.get("/api/v1/pec?patientId=" + P01).statut()).isEqualTo(200);
        assertThat(sec.get("/api/v1/pec/" + id).json().path("bureauCnamNom").asText()).isEqualTo("Ben Arous");
        assertThat(sec.ecrire("POST", "/api/v1/pec", PecApi.corps(Fixtures.idDemo("P12"), PecApi.numeroUnique(), 3)).statut()).isEqualTo(403);
        assertThat(sec.ecrire("PUT", "/api/v1/pec/" + id, PecApi.remplacement(sec, id, Map.of("frequenceParSemaine", 2))).statut()).isEqualTo(403);
        assertThat(sec.ecrire("POST", "/api/v1/pec/" + id + "/accord", Map.of("decision", "REFUSEE", "version", version)).statut()).isEqualTo(403);
        assertThat(sec.ecrire("POST", "/api/v1/pec/" + id + "/confirmation", Map.of("version", version)).statut()).isEqualTo(403);
        assertThat(sec.ecrire("POST", "/api/v1/pec/" + id + "/reouverture", Map.of("version", version)).statut()).isEqualTo(403);
        assertThat(sec.ecrire("POST", "/api/v1/pec/" + id + "/rattachements", Map.of("serieId", UUID.randomUUID().toString())).statut()).isEqualTo(403);
        assertThat(PecApi.lire(kine, id).path("version").asLong()).as("PEC intacte").isEqualTo(version);

        // écran : fiche, détail
        secretaireConnectee();
        PecListePage liste = new PecListePage(driver).ouvrir(P01);
        assertThat(liste.lignes()).contains(id);
        assertThat(liste.bureau(id)).as("le bureau est affiché avec son nom").isEqualTo("13 (Ben Arous)");
        assertThat(liste.faites(id)).isNotBlank();
        assertThat(liste.creerDisponible()).as("pas de création pour la secrétaire").isFalse();
        PecDetailPage detail = liste.ouvrir(id);
        assertThat(detail.bureau()).isEqualTo("13 (Ben Arous)");
        assertThat(detail.code()).isEqualTo(e1.path("code").asText());
        assertThat(detail.actionAccordPresente()).isFalse();
        assertThat(detail.actionConfirmerPresente()).isFalse();
        assertThat(detail.actionRouvrirPresente()).isFalse();
        assertThat(detail.actionModifierPresente()).isFalse();
        assertThat(detail.actionRattacherPresente()).isFalse();
    }

    @Test
    @DisplayName("Secrétaire : l'accès direct aux écrans de création et de modification de PEC est refusé par la route (formulaire jamais affiché), aucune PEC créée")
    void la_secretaire_n_accede_pas_aux_formulaires_de_pec() {
        Patient p = patientUnique();
        String pecId = PecApi.pecsDuPatient(kine, P01).get(0).path("id").asText();
        secretaireConnectee();
        PecFormulairePage page = new PecFormulairePage(driver);
        page.ouvrirUrl("/patients/" + p.id() + "/pec/nouveau");
        attente().until(d -> !chemin().endsWith("/pec/nouveau"));
        assertThat(driver.findElements(org.openqa.selenium.By.cssSelector("[data-testid='pec-form-titre']"))).isEmpty();
        page.ouvrirUrl("/pec/" + pecId + "/modifier");
        attente().until(d -> !chemin().endsWith("/modifier"));
        assertThat(driver.findElements(org.openqa.selenium.By.cssSelector("[data-testid='pec-form-titre']"))).isEmpty();
        assertThat(PecApi.pecsDuPatient(kine, p.id())).as("aucune PEC créée par la secrétaire").isEmpty();
    }
}
