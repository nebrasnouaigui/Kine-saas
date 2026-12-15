package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.FacturationPecPage;
import support.ApiClient;
import support.FacturationApi;
import support.FacturationDb;
import support.FacturePecE2EBase;
import support.PecApi;

/** S6b lot 1 (T2, critères 1, 5, 7 et 9 en aperçu) : aperçu de la facture PEC en LECTURE, bouton de génération désactivé, secrétaire exclue. */
class FacturationPecE2E extends FacturePecE2EBase {

    private long sommeCompteurs() {
        return FacturationDb.compter("select coalesce(sum(dernier_numero),0) from compteur_numerotation where cabinet_id = ?::uuid", cabinetA.toString());
    }

    @Test
    @DisplayName("S6b-1 Aperçu : PEC de 10 séances à 11,500 DT, TVA 7 % : 10 facturables, TTC 115,000, HT 107,477, TVA 7,523")
    void s6b1_apercu_10_seances_ttc_ht_tva() {
        PecPrete pec = pecAvecSeances(10, 0);
        kineConnecte();
        FacturationPecPage a = new FacturationPecPage(driver).ouvrir(pec.id());
        assertThat(a.facturables()).hasSize(10);
        assertThat(a.facturables().get(0)).contains(jourAffiche(jour(0))).satisfies(t -> assertThat(t.replaceAll("[\\s\\u00a0\\u202f]", "")).contains("11,500DT"));
        assertThat(a.nonFacturables()).isEmpty();
        assertThat(a.ttc().replaceAll("[\\s\\u00a0\\u202f]", "")).isEqualTo("115,000DT");
        assertThat(a.ht().replaceAll("[\\s\\u00a0\\u202f]", "")).isEqualTo("107,477DT");
        assertThat(a.tva().replaceAll("[\\s\\u00a0\\u202f]", "")).isEqualTo("7,523DT");
        assertThat(a.taux().replaceAll("[\\s\\u00a0\\u202f]", "")).isEqualTo("7%");
        assertThat(a.base()).isEqualToIgnoringCase("part CNAM");
        assertThat(a.faites()).isEqualTo("10");
        assertThat(a.refusPresent()).as("PEC confirmée, accord posé, tarif présent : aucun refus").isFalse();
    }

    @Test
    @DisplayName("S6b-5 Séances hors accord : exclues du montant et listées à part « non facturables » avec leur raison")
    void s6b5_hors_accord_exclues_et_listees() {
        PecPrete pec = pecAvecSeances(10, 1);
        kineConnecte();
        FacturationPecPage a = new FacturationPecPage(driver).ouvrir(pec.id());
        assertThat(a.facturables()).hasSize(10);
        assertThat(a.nonFacturables()).hasSize(1);
        assertThat(a.nonFacturables().get(0)).contains(jourAffiche(jour(10))).contains("hors accord");
        assertThat(a.ttc().replaceAll("[\\s\\u00a0\\u202f]", "")).as("la séance hors accord n'entre pas dans le montant").isEqualTo("115,000DT");
    }

    @Test
    @DisplayName("S6b-5 Accord réduit : les séances au-delà de l'accord sont non facturables (raison « au-delà »)")
    void s6b5_au_dela_de_l_accord() {
        PecPrete pec = pecAvecSeances(10, 0);
        ApiClient.Reponse r = PecApi.accord(kine, pec.id(), "ACCORDEE", 8);
        org.junit.jupiter.api.Assumptions.assumeTrue(r.statut() == 200, "réduction de l'accord refusée par l'API : " + r.statut() + " " + r.corps());
        kineConnecte();
        FacturationPecPage a = new FacturationPecPage(driver).ouvrir(pec.id());
        assertThat(a.facturables()).hasSize(8);
        assertThat(a.nonFacturables()).hasSize(2);
        assertThat(a.nonFacturables().get(0)).contains("au-delà");
        assertThat(a.ttc().replaceAll("[\\s\\u00a0\\u202f]", "")).isEqualTo("92,000DT");
    }

    @Test
    @DisplayName("S6b-9 Aperçu au taux 0 % : HT égal TTC, TVA 0 ; au taux du cabinet (indicatif)")
    void s6b9_taux_zero_ht_egal_ttc() {
        PecPrete pec = pecAvecSeances(10, 0);
        assertThat(FacturationApi.patcher(kine, Map.of("tauxTvaBp", 0)).statut()).isEqualTo(200);
        kineConnecte();
        FacturationPecPage a = new FacturationPecPage(driver).ouvrir(pec.id());
        assertThat(a.ttc().replaceAll("[\\s\\u00a0\\u202f]", "")).isEqualTo("115,000DT");
        assertThat(a.ht().replaceAll("[\\s\\u00a0\\u202f]", "")).isEqualTo("115,000DT");
        assertThat(a.tva().replaceAll("[\\s\\u00a0\\u202f]", "")).isEqualTo("0,000DT");
        assertThat(a.taux().replaceAll("[\\s\\u00a0\\u202f]", "")).isEqualTo("0%");
    }

    @Test
    @DisplayName("S6b-5 Bouton « Générer la facture » ACTIF sur une PEC confirmée avec accord et séances effectuées (lot 2) ; DÉSACTIVÉ avec son refus sur une PEC non confirmée")
    void s6b5_bouton_generer_actif_ou_desactive_avec_refus() {
        PecPrete pec = pecAvecSeances(3, 0);
        kineConnecte();
        FacturationPecPage a = new FacturationPecPage(driver).ouvrir(pec.id());
        assertThat(a.genererPresent()).isTrue();
        assertThat(a.texteGenerer()).isEqualTo("Générer la facture");
        assertThat(a.genererActif()).isTrue();
        assertThat(a.refusPresent()).isFalse();
        assertThat(a.actualiserPresent()).isTrue();

        Patient p = patient();
        String brouillon = PecApi.creer(kine, PecApi.corps(p.id(), PecApi.numeroUnique(), 3)).path("id").asText();
        PecApi.accorder(kine, brouillon, "ACCORDEE", 3);
        FacturationApi.seanceEffectuee(kine, p.id(), jour(5), brouillon, false);
        FacturationPecPage b = new FacturationPecPage(driver).ouvrir(brouillon);
        assertThat(b.genererActif()).isFalse();
        assertThat(b.refusPresent()).isTrue();
    }

    @Test
    @DisplayName("S6b-5 Séances prévues : avertissement « restantes » ; PEC non confirmée : raison du refus affichée")
    void s6b5_avertissement_restantes_et_refus_non_confirmee() {
        Patient p = patient();
        String id = PecApi.creer(kine, PecApi.corps(p.id(), PecApi.numeroUnique(), 5)).path("id").asText();
        PecApi.accorder(kine, id, "ACCORDEE", 5);
        FacturationApi.seanceEffectuee(kine, p.id(), jour(0), id, false);
        FacturationApi.seancePlanifiee(kine, p.id(), jour(1), id);
        kineConnecte();
        FacturationPecPage a = new FacturationPecPage(driver).ouvrir(id);
        assertThat(a.avertissementRestantesPresent()).isTrue();
        assertThat(a.avertissementRestantes()).contains("1");
        assertThat(a.refusPresent()).as("PEC non confirmée (BROUILLON) : refus affiché").isTrue();
        assertThat(a.refus()).contains("confirm");
        assertThat(a.genererActif()).isFalse();
    }

    @Test
    @DisplayName("S6b-5 PEC sans séance effectuée : « aucune séance facturable », total 0")
    void s6b5_aucune_facturable() {
        PecPrete pec = pecAvecSeances(0, 0);
        kineConnecte();
        FacturationPecPage a = new FacturationPecPage(driver).ouvrir(pec.id());
        assertThat(a.aucuneFacturablePresente()).isTrue();
        assertThat(a.ttc().replaceAll("[\\s\\u00a0\\u202f]", "")).isEqualTo("0,000DT");
        assertThat(a.genererActif()).isFalse();
    }

    @Test
    @DisplayName("S6b-7 Secrétaire : le panneau « Facturation CNAM » est absent de la fiche PEC ; API /facturation 403")
    void s6b7_secretaire_sans_panneau() {
        PecPrete pec = pecAvecSeances(3, 0);
        secretaireConnectee();
        pages.PecDetailPage fiche = new pages.PecDetailPage(driver).ouvrir(pec.id());
        assertThat(fiche.affichee()).isTrue();
        assertThat(new FacturationPecPage(driver).panneauPresent()).isFalse();
        assertThat(driver.findElements(org.openqa.selenium.By.cssSelector("[data-testid='facturation-generer']"))).isEmpty();
        assertThat(secretaireApi.get("/api/v1/pec/" + pec.id() + "/facturation").statut()).isEqualTo(403);
    }

    @Test
    @DisplayName("S6b Lecture seule : consulter l'aperçu (écran et API), puis le mémoire, ne crée ni facture, ni encaissement, ni numéro")
    void apercu_et_memoire_ne_consomment_aucun_numero() {
        PecPrete pec = pecAvecSeances(10, 0);
        long factures = FacturationDb.compterFacturesCabinet(cabinetA);
        long encaissements = FacturationDb.compterEncaissementsCabinet(cabinetA);
        long compteurs = sommeCompteurs();
        long lignesFacture = FacturationDb.compterLignesCompteur(cabinetA, "FACTURE");
        long lignesEssai = FacturationDb.compterLignesCompteur(cabinetA, "FACTURE_ESSAI");

        kineConnecte();
        new FacturationPecPage(driver).ouvrir(pec.id());
        new pages.MemoirePage(driver).ouvrir(pec.id());
        JsonNode api = kine.get("/api/v1/pec/" + pec.id() + "/facturation").json();
        assertThat(api.path("generable").asBoolean()).isTrue();
        assertThat(api.path("totalTtcMillimes").asLong()).isEqualTo(115_000);
        assertThat(api.path("totalHtMillimes").asLong()).isEqualTo(107_477);
        assertThat(api.path("totalTvaMillimes").asLong()).isEqualTo(7_523);

        assertThat(FacturationDb.compterFacturesCabinet(cabinetA)).isEqualTo(factures);
        assertThat(FacturationDb.compterEncaissementsCabinet(cabinetA)).isEqualTo(encaissements);
        assertThat(sommeCompteurs()).isEqualTo(compteurs);
        assertThat(FacturationDb.compterLignesCompteur(cabinetA, "FACTURE")).isEqualTo(lignesFacture);
        assertThat(FacturationDb.compterLignesCompteur(cabinetA, "FACTURE_ESSAI")).isEqualTo(lignesEssai);
        assertThat(FacturationDb.compterFacturesPatient(pec.patient().id())).isZero();
    }
}
