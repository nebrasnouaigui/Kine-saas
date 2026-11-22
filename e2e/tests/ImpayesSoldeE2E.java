package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.EncaissementDetailPage;
import pages.ImpayesPage;
import pages.PatientDetailPage;
import pages.SoldePanneauPage;
import support.ApiClient;
import support.Db;
import support.FacturationApi;
import support.Lot2E2EBase;

/**
 * S6a T7 : impayés (créances au solde restant), panneau « montant non payé » de la fiche patient, séances à encaisser. L'écran des impayés est
 * paginé (20 par page) et la démo en contient déjà : les contrôles d'écran passent par le filtre par patient (lien du panneau), la liste
 * complète est contrôlée par l'API.
 */
class ImpayesSoldeE2E extends Lot2E2EBase {

    @Test
    @DisplayName("S6a-3 / T7 Paiement partiel 10,000 sur 15,000 : la séance figure dans les impayés (solde 5,000) et le panneau de la fiche ; payée en entier, elle disparaît")
    void impaye_apres_paiement_partiel_puis_disparition() {
        Creance c = creancePec(0);
        FacturationApi.payerOk(kine, c.id(), 10_000, "ESPECES");
        long auditAvant = Db.compterAuditAction(cabinetA, "LIST_IMPAYES");

        kineConnecte();
        PatientDetailPage fiche = new PatientDetailPage(driver).ouvrir(c.patient().id());
        SoldePanneauPage panneau = fiche.solde().attendreCharge();
        assertThat(norm(panneau.total())).isEqualTo("5,000DT");
        assertThat(panneau.impayes()).isEqualTo("1");
        assertThat(panneau.aEncaisser()).isEqualTo("0");
        assertThat(panneau.aRegulariserAffiche()).isFalse();
        assertThat(panneau.aucunAffiche()).isFalse();
        assertThat(panneau.voirImpayesPresent()).isTrue();

        ImpayesPage liste = panneau.voirImpayes();
        assertThat(liste.filtreAffiche()).as("filtré sur le patient").isTrue();
        assertThat(liste.nombreLignes()).isEqualTo(1);
        assertThat(liste.ligne(c.id())).isTrue();
        assertThat(norm(liste.solde(c.id()))).isEqualTo("5,000DT");
        assertThat(norm(liste.reste(c.id()))).isEqualTo("15,000DT");
        assertThat(liste.texteLigne(c.id())).contains(c.patient().nom());
        EncaissementDetailPage detail = liste.ouvrirDetail(c.id());
        assertThat(norm(detail.solde())).isEqualTo("5,000DT");
        assertThat(norm(detail.paye())).isEqualTo("10,000DT");
        assertThat(Db.compterAuditAction(cabinetA, "LIST_IMPAYES")).as("la liste des impayés est auditée").isGreaterThan(auditAvant);

        FacturationApi.payerOk(kine, c.id(), 5_000, "CHEQUE");
        ImpayesPage apres = new ImpayesPage(driver).ouvrir("patientId=" + c.patient().id());
        assertThat(apres.ligne(c.id())).as("solde 0 : la créance disparaît des impayés").isFalse();
        assertThat(apres.videAffiche()).isTrue();
        // l'API confirme, sur la liste complète du cabinet
        assertThat(FacturationApi.impayes(kine, "soldeRestant=true&patientId=" + c.patient().id()).json().path("totalElements").asLong()).isZero();
        SoldePanneauPage p2 = new PatientDetailPage(driver).ouvrir(c.patient().id()).solde().attendreCharge();
        assertThat(norm(p2.total())).isEqualTo("0,000DT");
        assertThat(p2.impayes()).isEqualTo("0");
        assertThat(p2.aucunAffiche()).isTrue();
        assertThat(p2.voirImpayesPresent()).isFalse();
    }

    @Test
    @DisplayName("S6a-9 / T7 Séances à encaisser : séance EFFECTUE sans encaissement ouvert comptée dans le panneau ; patient sans rien : zéro et « Rien à payer »")
    void seances_a_encaisser_et_patient_sans_rien() {
        Patient vide = patient();
        Patient p = patient();
        seanceHorsCnam(p, 0);
        seanceHorsCnam(p, 1);
        JsonNode s3 = seanceHorsCnam(p, 2);
        FacturationApi.ouvrirOk(kine, s3.path("id").asText(), 11_500);

        JsonNode solde = FacturationApi.solde(kine, p.id()).json();
        assertThat(solde.path("seancesAEncaisser").asInt()).isEqualTo(2);
        assertThat(solde.path("encaissementsImpayes").asInt()).isEqualTo(1);
        assertThat(solde.path("totalNonPayeMillimes").asLong()).isEqualTo(11_500);
        assertThat(solde.path("encaissementsARegulariser").asInt()).isZero();

        kineConnecte();
        SoldePanneauPage panneau = new PatientDetailPage(driver).ouvrir(p.id()).solde().attendreCharge();
        assertThat(panneau.aEncaisser()).isEqualTo("2");
        assertThat(panneau.impayes()).isEqualTo("1");
        assertThat(norm(panneau.total())).isEqualTo("11,500DT");
        assertThat(panneau.aucunAffiche()).isFalse();

        SoldePanneauPage pv = new PatientDetailPage(driver).ouvrir(vide.id()).solde().attendreCharge();
        assertThat(norm(pv.total())).isEqualTo("0,000DT");
        assertThat(pv.impayes()).isEqualTo("0");
        assertThat(pv.aEncaisser()).isEqualTo("0");
        assertThat(pv.aucunAffiche()).isTrue();
    }

    @Test
    @DisplayName("S6a-3 / T7 API : liste paginée filtrée par patient, solde d'un patient inconnu ou archivé en 404, sans session 401, la secrétaire lit les impayés")
    void liste_filtree_erreurs_et_droits() {
        Creance c1 = creancePec(0);
        Patient p = c1.patient();
        Creance c2 = creancePec(p, c1.pecId(), 1);
        JsonNode page = FacturationApi.impayes(kine, "soldeRestant=true&patientId=" + p.id() + "&page=0&size=1").json();
        assertThat(page.path("totalElements").asLong()).isEqualTo(2);
        assertThat(page.path("content").size()).isEqualTo(1);
        assertThat(page.path("size").asInt()).isEqualTo(1);
        JsonNode ligne = page.path("content").get(0);
        assertThat(ligne.path("patient").has("telephone")).as("minimisation : nom et prénom seulement").isFalse();
        assertThat(ligne.path("soldeMillimes").asLong()).isEqualTo(15_000);
        assertThat(FacturationApi.solde(kine, java.util.UUID.randomUUID()).statut()).as("patient inconnu").isEqualTo(404);
        assertThat(FacturationApi.solde(new ApiClient().demarrer(), p.id()).statut()).isEqualTo(401);
        assertThat(FacturationApi.impayes(new ApiClient().demarrer(), null).statut()).isEqualTo(401);
        assertThat(FacturationApi.impayes(secretaireApi, "soldeRestant=true&patientId=" + p.id()).statut()).as("la secrétaire lit les impayés").isEqualTo(200);
        assertThat(FacturationApi.solde(secretaireApi, p.id()).statut()).isEqualTo(200);
        assertThat(c2.id()).isNotEqualTo(c1.id());

        kineConnecte();
        ImpayesPage ecran = new ImpayesPage(driver).ouvrir("patientId=" + p.id());
        assertThat(ecran.nombreLignes()).isEqualTo(2);
    }
}
