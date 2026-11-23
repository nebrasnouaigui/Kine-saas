package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.ParametresFacturationPage;
import support.ApiClient;
import support.Config;
import support.Db;
import support.FacturationApi;
import support.FacturationE2EBase;
import support.Fixtures;

/**
 * S6a T1 : paramètres de facturation du cabinet (TVA en %, tarif par défaut en DT, identifiant fiscal, adresse), bandeau du mode essai,
 * secrétaire sans droit de modification. Le nettoyage remet les valeurs d'origine (voir {@link FacturationE2EBase}).
 */
class ParametresFacturationE2E extends FacturationE2EBase {

    @Test
    @DisplayName("T1-1 Le kiné règle la TVA (en %), le tarif par défaut (en DT), l'identifiant fiscal et l'adresse : enregistrés (API, SQL), relus à l'écran, audités avec ancien et nouveau")
    void t1_1_le_kine_regle_les_parametres_de_facturation() {
        long auditAvant = Db.compterAuditAction(cabinetA, "UPDATE_CABINET_PARAMETRES");
        kineConnecte();
        ParametresFacturationPage page = new ParametresFacturationPage(driver).ouvrir();
        assertThat(page.titreFacturation()).isEqualTo("Facturation");
        assertThat(page.champsFacturationPresents()).isTrue();

        page.saisirTva("5").saisirTarif("30,500").saisirIdentifiantFiscal("IF-FICTIF-E2E-001").saisirAdresse("12 rue Fictive, Tunis (test e2e)");
        page.enregistrer().attendreEnregistre();

        JsonNode api = FacturationApi.parametres(kine);
        assertThat(api.path("tauxTvaBp").asInt()).as("5 % saisi = 500 points de base").isEqualTo(500);
        assertThat(api.path("tarifSeanceDefautMillimes").asLong()).as("30,500 DT = 30 500 millimes entiers").isEqualTo(30_500L);
        assertThat(api.path("identifiantFiscal").asText()).isEqualTo("IF-FICTIF-E2E-001");
        assertThat(api.path("adresse").asText()).isEqualTo("12 rue Fictive, Tunis (test e2e)");
        var sql = support.FacturationDb.lireParametres(cabinetA);
        assertThat(sql.tauxTvaBp()).isEqualTo(500);
        assertThat(sql.tarifMillimes()).isEqualTo(30_500L);

        // rechargement complet : les valeurs sont relues du serveur
        page = new ParametresFacturationPage(driver).ouvrir();
        assertThat(page.tva()).isEqualTo("5");
        assertThat(page.tarif()).isEqualTo("30,500");
        assertThat(page.identifiantFiscal()).isEqualTo("IF-FICTIF-E2E-001");
        assertThat(page.adresse()).isEqualTo("12 rue Fictive, Tunis (test e2e)");

        assertThat(Db.compterAuditAction(cabinetA, "UPDATE_CABINET_PARAMETRES")).as("une écriture d'audit").isGreaterThan(auditAvant);
        String details = String.join(" | ", Db.auditsAction(cabinetA, "UPDATE_CABINET_PARAMETRES"));
        assertThat(details).contains("ancien").contains("nouveau");
        assertThat(details).as("l'audit ne porte aucune donnée de patient").doesNotContain("Zz");
    }

    @Test
    @DisplayName("T1-2 TVA à 0 % et à 100 % acceptées (bornes), décimale acceptée (5,25 %) ; relue à l'identique")
    void t1_2_bornes_de_la_tva() {
        kineConnecte();
        ParametresFacturationPage page = new ParametresFacturationPage(driver).ouvrir();
        page.saisirTva("0").enregistrer().attendreEnregistre();
        assertThat(FacturationApi.parametres(kine).path("tauxTvaBp").asInt()).isZero();
        page = new ParametresFacturationPage(driver).ouvrir();
        assertThat(page.tva()).isEqualTo("0");

        page.saisirTva("100").enregistrer().attendreEnregistre();
        assertThat(FacturationApi.parametres(kine).path("tauxTvaBp").asInt()).isEqualTo(10_000);

        page = new ParametresFacturationPage(driver).ouvrir();
        page.saisirTva("5,25").enregistrer().attendreEnregistre();
        assertThat(FacturationApi.parametres(kine).path("tauxTvaBp").asInt()).isEqualTo(525);
        page = new ParametresFacturationPage(driver).ouvrir();
        assertThat(page.tva()).isEqualTo("5,25");
    }

    @Test
    @DisplayName("T1-3 Erreurs : TVA > 100 %, texte, tarif 0 ou à 4 décimales refusés à l'écran par champ, rien n'est écrit ; l'API refuse aussi (400 OUT_OF_RANGE, INVALID_LENGTH)")
    void t1_3_validations_ecran_et_api() {
        var avant = support.FacturationDb.lireParametres(cabinetA);
        kineConnecte();
        ParametresFacturationPage page = new ParametresFacturationPage(driver).ouvrir();

        page.saisirTva("101").enregistrer().attendreErreurTva();
        assertThat(page.erreurTva()).isNotBlank();
        assertThat(page.erreurTarifAffichee()).as("l'erreur ne touche que le champ fautif").isFalse();

        page = new ParametresFacturationPage(driver).ouvrir();
        page.saisirTva("abc").enregistrer().attendreErreurTva();

        page = new ParametresFacturationPage(driver).ouvrir();
        page.saisirTarif("0").enregistrer().attendreErreurTarif();
        assertThat(page.erreurTvaAffichee()).isFalse();

        page = new ParametresFacturationPage(driver).ouvrir();
        page.saisirTarif("12,3456").enregistrer().attendreErreurTarif();

        assertThat(support.FacturationDb.lireParametres(cabinetA)).as("rien n'a été écrit").isEqualTo(avant);

        // l'API est l'autorité : le contrôle n'est pas seulement dans l'écran
        ApiClient.Reponse tva = FacturationApi.patcher(kine, Map.of("tauxTvaBp", 10_001));
        assertThat(tva.statut()).isEqualTo(400);
        assertThat(tva.json().path("errors").toString()).contains("tauxTvaBp").contains("OUT_OF_RANGE");
        assertThat(FacturationApi.patcher(kine, Map.of("tauxTvaBp", -1)).statut()).isEqualTo(400);
        ApiClient.Reponse tarif = FacturationApi.patcher(kine, Map.of("tarifSeanceDefautMillimes", 0));
        assertThat(tarif.statut()).isEqualTo(400);
        assertThat(tarif.json().path("errors").toString()).contains("tarifSeanceDefautMillimes").contains("OUT_OF_RANGE");
        ApiClient.Reponse fiscal = FacturationApi.patcher(kine, Map.of("identifiantFiscal", "X".repeat(41)));
        assertThat(fiscal.statut()).isEqualTo(400);
        assertThat(fiscal.json().path("errors").toString()).contains("identifiantFiscal").contains("INVALID_LENGTH");
        ApiClient.Reponse adresse = FacturationApi.patcher(kine, Map.of("adresse", "A".repeat(201)));
        assertThat(adresse.statut()).isEqualTo(400);
        assertThat(adresse.json().path("errors").toString()).contains("adresse").contains("INVALID_LENGTH");
        assertThat(support.FacturationDb.lireParametres(cabinetA)).as("les refus n'écrivent rien").isEqualTo(avant);
    }

    @Test
    @DisplayName("T1-4 Le bandeau « mode essai » est affiché (le mode réel est levé par l'exploitant, jamais par l'API) ; facturationReelle est faux ; l'API ne peut pas le modifier")
    void t1_4_bandeau_mode_essai() {
        kineConnecte();
        ParametresFacturationPage page = new ParametresFacturationPage(driver).ouvrir();
        assertThat(page.bandeauEssaiPresent()).isTrue();
        assertThat(page.bandeauEssai()).contains("Mode essai").contains("sans valeur fiscale");
        // le numéro d'exemple est écrit avec un tiret insécable (U+2011) pour ne jamais être coupé en fin de ligne
        assertThat(page.bandeauEssai()).contains("E" + (char) 0x2011 + "0001/").doesNotContain("E-0001");
        assertThat(page.aideTva()).contains("pas validé par un comptable");

        JsonNode api = FacturationApi.parametres(kine);
        assertThat(api.path("facturationReelle").asBoolean(true)).isFalse();
        // un champ facturationReelle envoyé par le client n'a aucun effet
        FacturationApi.patcher(kine, Map.of("facturationReelle", true));
        assertThat(FacturationApi.parametres(kine).path("facturationReelle").asBoolean(true)).isFalse();
        assertThat(Db.cabinetDe(Config.KINE_A)).isEqualTo(cabinetA);
        assertThat(support.FacturationDb.compter("select count(*) from validation_facturation where cabinet_id = ?::uuid", cabinetA.toString())).isZero();
    }

    @Test
    @DisplayName("T1-5 La secrétaire ne modifie pas les paramètres : pas de menu ni d'écran, PATCH 403 ; elle lit les paramètres (GET 200) ; 401 sans session")
    void t1_5_la_secretaire_ne_modifie_pas() {
        var avant = support.FacturationDb.lireParametres(cabinetA);
        secretaireConnectee();
        pages.ShellPage shell = new pages.ShellPage(driver).attendreCharge();
        assertThat(shell.menuParametresPresent()).isFalse();
        new pages.ParametresPage(driver).ouvrirUrl("/parametres");
        attente().until(d -> !d.getCurrentUrl().contains("/parametres"));
        assertThat(driver.findElements(org.openqa.selenium.By.cssSelector("[data-testid='parametres-tva']"))).isEmpty();

        ApiClient s = secretaireApi;
        assertThat(s.get("/api/v1/cabinet/parametres").statut()).isEqualTo(200);
        assertThat(s.get("/api/v1/cabinet/parametres").json().path("tauxTvaBp").asInt()).isEqualTo(avant.tauxTvaBp());
        ApiClient.Reponse r = FacturationApi.patcher(s, Map.of("tauxTvaBp", 100));
        assertThat(r.statut()).isEqualTo(403);
        assertThat(support.FacturationDb.lireParametres(cabinetA)).as("aucune écriture").isEqualTo(avant);
        assertThat(new ApiClient().demarrer().get("/api/v1/cabinet/parametres").statut()).isEqualTo(401);
        assertThat(new ApiClient().demarrer().ecrire("PATCH", "/api/v1/cabinet/parametres", Map.of("tauxTvaBp", 100)).statut()).isIn(401, 403);
    }

    @Test
    @DisplayName("T1-6 Isolation : le kiné de B règle SES paramètres sans toucher ceux de A, et réciproquement (le cabinet B repart de 7 % et sans tarif)")
    void t1_6_isolation_des_parametres() {
        var avantA = support.FacturationDb.lireParametres(cabinetA);
        var avantB = support.FacturationDb.lireParametres(cabinetB);
        try {
            ApiClient b = Fixtures.kineB();
            ApiClient.Reponse r = FacturationApi.patcher(b, Map.of("tauxTvaBp", 0, "tarifSeanceDefautMillimes", 40_000, "adresse", "Adresse fictive de B"));
            assertThat(r.statut()).isEqualTo(200);
            assertThat(support.FacturationDb.lireParametres(cabinetA)).as("A inchangé").isEqualTo(avantA);
            JsonNode lueParB = FacturationApi.parametres(b);
            assertThat(lueParB.path("tauxTvaBp").asInt()).isZero();
            assertThat(lueParB.path("adresse").asText()).isEqualTo("Adresse fictive de B");

            FacturationApi.patcher(kine, Map.of("tauxTvaBp", 300));
            assertThat(FacturationApi.parametres(b).path("tauxTvaBp").asInt()).as("B inchangé par A").isZero();
            assertThat(FacturationApi.parametres(kine).path("adresse").asText()).doesNotContain("Adresse fictive de B");
        } finally {
            support.FacturationDb.ecrireParametres(avantB);
        }
    }

    @Test
    @DisplayName("M-1 Effacer l'identifiant fiscal et l'adresse depuis l'écran : champs vidés puis enregistrés = effacés (API, SQL, relecture) ; tarif vidé = erreur de champ, rien d'écrit")
    void m1_effacer_identifiant_fiscal_et_adresse_depuis_l_ecran() {
        assertThat(FacturationApi.patcher(kine, Map.of("identifiantFiscal", "IF-FICTIF-A-EFFACER", "adresse", "Adresse fictive à effacer",
                "tarifSeanceDefautMillimes", 20_000)).statut()).isEqualTo(200);
        kineConnecte();
        ParametresFacturationPage page = new ParametresFacturationPage(driver).ouvrir();
        assertThat(page.identifiantFiscal()).isEqualTo("IF-FICTIF-A-EFFACER");

        page.vider("parametres-identifiant-fiscal").vider("parametres-adresse");
        page.enregistrer().attendreEnregistre();
        var sql = support.FacturationDb.lireParametres(cabinetA);
        assertThat(sql.identifiantFiscal()).as("identifiant fiscal effacé").isNullOrEmpty();
        assertThat(sql.adresse()).as("adresse effacée").isNullOrEmpty();
        assertThat(FacturationApi.parametres(kine).path("identifiantFiscal").asText("")).isEmpty();
        page = new ParametresFacturationPage(driver).ouvrir();
        assertThat(page.identifiantFiscal()).isEmpty();
        assertThat(page.adresse()).isEmpty();
        assertThat(page.tarif()).as("le tarif n'est pas touché").isEqualTo("20,000");

        // tarif vidé : erreur de champ (le tarif ne s'efface pas), rien d'écrit
        page.vider("parametres-tarif").enregistrer().attendreErreurTarif();
        assertThat(support.FacturationDb.lireParametres(cabinetA).tarifMillimes()).isEqualTo(20_000L);
    }

    @Test
    @DisplayName("M-2 Plafond des montants (100 000 DT = 100 000 000 millimes) : tarif au-dessus refusé à l'écran et par l'API (400 OUT_OF_RANGE), le plafond exact est accepté")
    void m2_plafond_des_montants() {
        var avant = support.FacturationDb.lireParametres(cabinetA);
        kineConnecte();
        ParametresFacturationPage page = new ParametresFacturationPage(driver).ouvrir();
        page.saisirTarif("100000,001").enregistrer().attendreErreurTarif();
        assertThat(support.FacturationDb.lireParametres(cabinetA)).as("rien d'écrit").isEqualTo(avant);

        ApiClient.Reponse trop = FacturationApi.patcher(kine, Map.of("tarifSeanceDefautMillimes", 100_000_001L));
        assertThat(trop.statut()).isEqualTo(400);
        assertThat(trop.json().path("errors").toString()).contains("tarifSeanceDefautMillimes").contains("OUT_OF_RANGE");
        assertThat(support.FacturationDb.lireParametres(cabinetA)).isEqualTo(avant);

        assertThat(FacturationApi.patcher(kine, Map.of("tarifSeanceDefautMillimes", 100_000_000L)).statut()).as("plafond exact").isEqualTo(200);
    }
}
