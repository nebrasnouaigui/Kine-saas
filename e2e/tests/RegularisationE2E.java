package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.AvoirDialogPage;
import pages.EncaissementDetailPage;
import pages.FacturePage;
import pages.ImpayesPage;
import pages.PatientDetailPage;
import pages.RecuPage;
import pages.SoldePanneauPage;
import support.AgendaApi;
import support.ApiClient;
import support.Db;
import support.FacturationApi;
import support.FacturationDb;
import support.Lot2E2EBase;

/**
 * S6a T8 : séance payée hors CNAM (facture émise) puis rattachée à une PEC. Le signal « part CNAM à régulariser » est visible, rien n'est modifié
 * (paiement, créance, facture inchangés), puis parcours complet : annuler le paiement, avoir, corriger, ré-encaisser (reçu).
 */
class RegularisationE2E extends Lot2E2EBase {

    private JsonNode rdvCourant(Patient p, String rdvId, int decalage) {
        return AgendaApi.lire(kine, p.id(), rdvId, jour(decalage), jour(decalage));
    }

    @Test
    @DisplayName("S6a-12 / T8 Séance payée hors CNAM puis rattachée à une PEC : signal de régularisation (détail, panneau), paiement, créance et facture INCHANGÉS ; parcours annuler, avoir, corriger, ré-encaisser")
    void regularisation_puis_correction() {
        Patient p = patient();
        JsonNode rdv = seanceHorsCnam(p, 0);
        String rdvId = rdv.path("id").asText();
        String encId = FacturationApi.ouvrirOk(kine, rdvId, 26_500).path("id").asText();
        JsonNode emis = FacturationApi.payerOk(kine, encId, 26_500, "ESPECES");
        String paiementId = emis.path("paiement").path("id").asText();
        String factureId = emis.path("facture").path("id").asText();
        assertThat(factureId).isNotBlank();
        List<String> encAvant = FacturationDb.ligneEncaissement(encId);
        List<String> factureAvant = FacturationDb.ligneFacture(factureId);
        List<String> paiementAvant = FacturationDb.lignePaiement(paiementId);
        assertThat(encAvant.subList(2, 6)).containsExactly("26500", "0", "26500", "OUVERTE");

        // rattachement de la séance à une PEC accordée : le signal apparaît, rien n'est recalculé
        String pec = pecAccordee(p, 3, false);
        ApiClient.Reponse rat = FacturationApi.rattacherRdv(kine, rdvId, rdvCourant(p, rdvId, 0).path("version").asLong(), pec, false);
        assertThat(rat.statut()).as("rattachement d'une séance EFFECTUE à une PEC").isEqualTo(200);

        JsonNode enc = FacturationApi.lireEncaissement(kine, encId).json();
        assertThat(enc.path("regularisation").path("requise").asBoolean()).isTrue();
        assertThat(enc.path("regularisation").path("motif").asText()).isEqualTo("PEC_AJOUTEE");
        assertThat(enc.path("avertissements").toString()).contains("PART_CNAM_A_REGULARISER");
        assertThat(FacturationDb.ligneEncaissement(encId)).as("créance inchangée").isEqualTo(encAvant);
        assertThat(FacturationDb.ligneFacture(factureId)).as("facture inchangée").isEqualTo(factureAvant);
        assertThat(FacturationDb.lignePaiement(paiementId)).as("paiement inchangé").isEqualTo(paiementAvant);
        assertThat(FacturationDb.compterPaiements(encId)).isEqualTo(1);
        assertThat(FacturationDb.compterFacturesPatient(p.id())).isEqualTo(1);
        assertThat(FacturationApi.solde(kine, p.id()).json().path("encaissementsARegulariser").asInt()).isEqualTo(1);
        ApiClient.Reponse refus = FacturationApi.corriger(kine, encId, enc.path("version").asLong(), null);
        assertThat(refus.statut()).isEqualTo(409);
        assertThat(refus.code()).isEqualTo("ENCAISSEMENT_NON_CORRIGEABLE");
        assertThat(refus.json().path("raison").asText()).isIn("PAIEMENT_ACTIF", "FACTURE_ACTIVE");

        // écran : signal dans le détail et le panneau de la fiche patient, correction bloquée
        kineConnecte();
        EncaissementDetailPage detail = new EncaissementDetailPage(driver).ouvrir(encId);
        assertThat(detail.regularisationAffichee()).isTrue();
        assertThat(detail.regularisation()).contains("Part CNAM à régulariser").contains("prise en charge a été ajoutée");
        assertThat(detail.correctionBloqueeAffichee()).isTrue();
        assertThat(detail.corrigerPresent()).isFalse();
        SoldePanneauPage panneau = new PatientDetailPage(driver).ouvrir(p.id()).solde().attendreCharge();
        assertThat(panneau.aRegulariserAffiche()).isTrue();
        assertThat(panneau.aRegulariser()).isEqualTo("1");

        // parcours : annuler le paiement, annuler la facture par un avoir, corriger
        detail = new EncaissementDetailPage(driver).ouvrir(encId);
        detail.annuler(paiementId).confirmer();
        detail.attendreSolde("26,500DT");
        assertThat(detail.corrigerPresent()).as("la facture est encore active").isFalse();
        FacturePage facture = detail.voirFacture();
        AvoirDialogPage avoir = facture.annulerParAvoir();
        avoir.choisirMotif("REGULARISATION_CNAM").confirmer();
        avoir.attendreFerme();
        driver.navigate().to(support.Config.FRONT + "/encaissements/" + encId);
        detail = new EncaissementDetailPage(driver).attendreCharge();
        assertThat(detail.corrigerPresent()).as("plus de paiement actif ni de facture active").isTrue();

        long auditAvant = Db.compterAuditAction(cabinetA, "UPDATE_ENCAISSEMENT");
        detail.corriger().confirmer();
        detail.attendreMessage();
        assertThat(detail.message()).contains("Encaissement corrigé");
        assertThat(norm(detail.partCnam())).as("part CNAM re-figée").isEqualTo("11,500DT");
        assertThat(norm(detail.reste())).isEqualTo("15,000DT");
        assertThat(detail.regularisationAffichee()).as("signal levé").isFalse();
        assertThat(FacturationDb.ligneEncaissement(encId).subList(2, 6)).containsExactly("26500", "11500", "15000", "OUVERTE");
        assertThat(Db.compterAuditAction(cabinetA, "UPDATE_ENCAISSEMENT")).isEqualTo(auditAvant + 1);
        String audit = Db.auditsAction(cabinetA, "UPDATE_ENCAISSEMENT").get(0);
        assertThat(audit).contains("CORRECTION").contains("11500").contains("26500");
        assertThat(FacturationApi.solde(kine, p.id()).json().path("encaissementsARegulariser").asInt()).isZero();

        // ré-encaissement : le document est désormais un reçu (patient avec PEC)
        detail.paiement().attendreAffiche().enregistrer();
        detail.attendreSolde("0,000DT");
        assertThat(detail.imprimerRecuPresent()).isTrue();
        assertThat(detail.imprimerFacturePresent()).isFalse();
        RecuPage recu = detail.imprimerRecu();
        assertThat(sansEspaces(recu.montant())).isEqualTo("15,000DT");
        assertThat(sansEspaces(recu.numero())).contains("R-");
    }

    @Test
    @DisplayName("S6a-12 / T8 Impayés : une créance non payée dont la séance a été rattachée à une PEC porte l'étiquette « Part CNAM à régulariser »")
    void impayes_affiche_la_regularisation() {
        Patient p = patient();
        JsonNode rdv = seanceHorsCnam(p, 0);
        String rdvId = rdv.path("id").asText();
        String encId = FacturationApi.ouvrirOk(kine, rdvId, 26_500).path("id").asText();
        FacturationApi.emettreOk(kine, encId);
        String pec = pecAccordee(p, 3, false);
        assertThat(FacturationApi.rattacherRdv(kine, rdvId, rdvCourant(p, rdvId, 0).path("version").asLong(), pec, false).statut()).isEqualTo(200);

        JsonNode liste = FacturationApi.impayes(kine, "soldeRestant=true&patientId=" + p.id()).json();
        assertThat(liste.path("content").get(0).path("regularisation").path("requise").asBoolean()).isTrue();

        kineConnecte();
        ImpayesPage page = new ImpayesPage(driver).ouvrir("patientId=" + p.id());
        assertThat(page.ligne(encId)).isTrue();
        assertThat(page.regularisation(encId)).isTrue();
        assertThat(norm(page.solde(encId))).isEqualTo("26,500DT");
        assertThat(FacturationDb.ligneEncaissement(encId).subList(2, 6)).as("créance inchangée").containsExactly("26500", "0", "26500", "OUVERTE");
    }
}
