package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.JavascriptExecutor;
import pages.AgendaEncaissementPage;
import pages.EncaissementDetailPage;
import pages.HorsAccordDialogPage;
import pages.PecAgendaPage;
import support.AgendaApi;
import support.ApiClient;
import support.Db;
import support.FacturationApi;
import support.FacturationDb;
import support.Lot2E2EBase;
import support.PecApi;

/**
 * S6a T8 : garde du changement de statut d'une séance (SEANCE_ENCAISSEE, SEANCE_FACTUREE, abandon de la créance, réouverture), correction d'un
 * encaissement et T8b (D-31 : la secrétaire ne peut pas confirmer une séance « hors accord » ; le front n'envoie confirmerHorsAccord qu'après le 409).
 */
class GardeStatutE2E extends Lot2E2EBase {

    private JsonNode rdv(Patient p, String rdvId, int decalage) {
        return AgendaApi.lire(kine, p.id(), rdvId, jour(decalage), jour(decalage));
    }

    private ApiClient.Reponse statut(ApiClient api, Patient p, String rdvId, int decalage, String statut, boolean confirmer) {
        return PecApi.statutRdv(api, rdvId, rdv(p, rdvId, decalage).path("version").asLong(), statut, confirmer);
    }

    private PecAgendaPage agendaAuJour(int decalage) {
        PecAgendaPage agenda = new PecAgendaPage(driver);
        agenda.attendreCharge();
        agenda.allerAuJour(jour(decalage));
        return agenda;
    }

    @Test
    @DisplayName("S6a-12 / T8 Séance encaissée : changer son statut est refusé (409 SEANCE_ENCAISSEE, message à l'écran, rien d'écrit) ; paiement annulé, le changement passe et la créance est abandonnée ; rouverte, elle est OUVERTE avec un nouvel instantané")
    void garde_seance_encaissee_puis_abandon_et_reouverture() {
        Creance c = creancePec(0);
        FacturationApi.payerOk(kine, c.id(), 15_000, "ESPECES");
        String paiementId = relire(c).path("paiements").get(0).path("id").asText();

        kineConnecte();
        PecAgendaPage agenda = agendaAuJour(0);
        agenda.changerStatut("PLANIFIE", c.rdvId());
        attente().until(d -> agenda.erreurActionAffichee());
        assertThat(agenda.erreurAction()).contains("déjà un paiement");
        assertThat(agenda.statut(c.rdvId())).as("l'écran reste synchronisé : EFFECTUE").isEqualTo("EFFECTUE");
        assertThat(rdv(c.patient(), c.rdvId(), 0).path("statut").asText()).isEqualTo("EFFECTUE");
        ApiClient.Reponse api = statut(kine, c.patient(), c.rdvId(), 0, "ABSENT", false);
        assertThat(api.statut()).isEqualTo(409);
        assertThat(api.code()).isEqualTo("SEANCE_ENCAISSEE");
        assertThat(FacturationDb.statutEncaissement(c.id())).as("rien d'écrit sur la créance").isEqualTo("OUVERTE");

        // le paiement est annulé : la séance peut sortir d'EFFECTUE, la créance (sans paiement actif ni facture) est abandonnée dans la même transaction
        FacturationApi.annulerPaiementOk(kine, paiementId);
        driver.navigate().refresh();
        PecAgendaPage agenda2 = agendaAuJour(0);
        agenda2.changerStatut("PLANIFIE", c.rdvId());
        agenda2.attendreStatut(c.rdvId(), "PLANIFIE");
        assertThat(FacturationDb.statutEncaissement(c.id())).isEqualTo("ABANDONNEE");

        // réouverture : séance de nouveau EFFECTUE puis POST -> 201, OUVERTE, nouvel instantané (nouveau tarif)
        ApiClient.Reponse eff = statut(kine, c.patient(), c.rdvId(), 0, "EFFECTUE", false);
        assertThat(eff.statut()).isEqualTo(200);
        ApiClient.Reponse rouvre = FacturationApi.ouvrir(kine, c.rdvId(), 30_000L);
        assertThat(rouvre.statut()).as("réouverture d'une créance abandonnée").isEqualTo(201);
        assertThat(rouvre.json().path("id").asText()).isEqualTo(c.id());
        assertThat(FacturationDb.statutEncaissement(c.id())).isEqualTo("OUVERTE");
        assertThat(FacturationDb.ligneEncaissement(c.id()).subList(2, 6)).containsExactly("30000", "11500", "18500", "OUVERTE");
    }

    @Test
    @DisplayName("S6a-12 / T8 Séance facturée : changer son statut est refusé (409 SEANCE_FACTUREE, message à l'écran) ; la facture annulée par un avoir, le changement passe")
    void garde_seance_facturee() {
        Creance c = creanceHorsCnam(0, 11_500);
        String factureId = FacturationApi.emettreOk(kine, c.id()).path("id").asText();

        kineConnecte();
        PecAgendaPage agenda = agendaAuJour(0);
        agenda.changerStatut("ANNULE", c.rdvId());
        attente().until(d -> agenda.erreurActionAffichee());
        assertThat(agenda.erreurAction()).contains("sur une facture").contains("avoir");
        assertThat(rdv(c.patient(), c.rdvId(), 0).path("statut").asText()).isEqualTo("EFFECTUE");
        ApiClient.Reponse api = statut(kine, c.patient(), c.rdvId(), 0, "PLANIFIE", false);
        assertThat(api.statut()).isEqualTo(409);
        assertThat(api.code()).isEqualTo("SEANCE_FACTUREE");

        FacturationApi.avoirOk(kine, factureId, "ERREUR_MONTANT");
        assertThat(statut(kine, c.patient(), c.rdvId(), 0, "ANNULE", false).statut()).as("facture annulée par avoir : la sortie est permise").isEqualTo(200);
        assertThat(FacturationDb.statutEncaissement(c.id())).isEqualTo("ABANDONNEE");
    }

    @Test
    @DisplayName("S6a-12 / T8 Correction : refusée tant qu'un paiement non annulé existe (409 ENCAISSEMENT_NON_CORRIGEABLE, raison) ; faute de frappe du tarif corrigée par l'écran, audit {ancien, nouveau}, secrétaire 403")
    void correction_faute_de_frappe_et_refus() {
        Creance c = creanceHorsCnam(0, 26_500);
        long v = relire(c).path("version").asLong();
        long auditAvant = Db.compterAuditAction(cabinetA, "UPDATE_ENCAISSEMENT");

        ApiClient.Reponse refus = FacturationApi.corriger(secretaireApi, c.id(), v, 30_000L);
        assertThat(refus.statut()).as("ENCAISSEMENT_ANNULER requis").isEqualTo(403);
        assertThat(FacturationDb.ligneEncaissement(c.id()).get(2)).isEqualTo("26500");

        kineConnecte();
        EncaissementDetailPage detail = new EncaissementDetailPage(driver).ouvrir(c.id());
        assertThat(detail.corrigerPresent()).isTrue();
        assertThat(norm(detail.tarif())).isEqualTo("26,500DT");
        pages.CorrigerDialogPage d = detail.corriger();
        assertThat(d.aide()).contains("Laissez le tarif vide");
        d.saisirTarif("0").confirmer();
        d.attendreTarifErreur();
        assertThat(d.tarifErreurAffichee()).as("tarif nul refusé à l'écran").isTrue();
        assertThat(FacturationDb.ligneEncaissement(c.id()).get(2)).isEqualTo("26500");
        d.saisirTarif("30").confirmer();
        d.attendreFerme();
        detail.attendreMessage();
        assertThat(detail.message()).contains("Encaissement corrigé");
        assertThat(norm(detail.tarif())).isEqualTo("30,000DT");
        assertThat(norm(detail.reste())).isEqualTo("30,000DT");
        assertThat(FacturationDb.ligneEncaissement(c.id()).subList(2, 6)).containsExactly("30000", "0", "30000", "OUVERTE");
        assertThat(Db.compterAuditAction(cabinetA, "UPDATE_ENCAISSEMENT")).isEqualTo(auditAvant + 1);
        String audit = Db.auditsAction(cabinetA, "UPDATE_ENCAISSEMENT").get(0);
        assertThat(audit).contains("CORRECTION").contains("26500").contains("30000");

        // version périmée
        assertThat(FacturationApi.corriger(kine, c.id(), v, 31_000L).statut()).isEqualTo(409);

        // un paiement non annulé bloque la correction (API et écran)
        FacturationApi.payerOk(kine, c.id(), 5_000, "ESPECES");
        ApiClient.Reponse bloque = FacturationApi.corriger(kine, c.id(), relire(c).path("version").asLong(), 40_000L);
        assertThat(bloque.statut()).isEqualTo(409);
        assertThat(bloque.code()).isEqualTo("ENCAISSEMENT_NON_CORRIGEABLE");
        assertThat(bloque.json().path("raison").asText()).isEqualTo("PAIEMENT_ACTIF");
        assertThat(FacturationDb.ligneEncaissement(c.id()).get(2)).isEqualTo("30000");
        driver.navigate().refresh();
        detail.attendreCharge();
        assertThat(detail.corrigerPresent()).as("pas de bouton Corriger avec un paiement actif").isFalse();
    }

    @Test
    @DisplayName("T8b / D-31 La secrétaire ne peut pas confirmer une séance hors accord (API 403 ACCES_REFUSE) ; le front n'envoie confirmerHorsAccord qu'après le 409 ; le kiné peut")
    void t8b_la_secretaire_ne_confirme_pas_un_hors_accord() {
        Patient p = patient();
        String pec = pecAccordee(p, 1, false);
        FacturationApi.seanceEffectuee(kine, p.id(), jour(0), pec, false);
        JsonNode hors = FacturationApi.seancePlanifiee(kine, p.id(), jour(1), pec);
        String rdvId = hors.path("id").asText();

        // API : sans confirmation 409, avec confirmation la secrétaire est refusée (403), rien n'est écrit
        ApiClient.Reponse sans = statut(secretaireApi, p, rdvId, 1, "EFFECTUE", false);
        assertThat(sans.statut()).isEqualTo(409);
        assertThat(sans.code()).isEqualTo("HORS_ACCORD_CONFIRMATION_REQUISE");
        ApiClient.Reponse avec = statut(secretaireApi, p, rdvId, 1, "EFFECTUE", true);
        assertThat(avec.statut()).isEqualTo(403);
        assertThat(avec.code()).isEqualTo("ACCES_REFUSE");
        assertThat(rdv(p, rdvId, 1).path("statut").asText()).isEqualTo("PLANIFIE");
        // PUT /pec avec confirmation : refusé aussi (rattacher un autre rendez-vous hors accord)
        JsonNode autre = FacturationApi.seancePlanifiee(kine, p.id(), jour(2), null);
        ApiClient.Reponse rat = FacturationApi.rattacherRdv(secretaireApi, autre.path("id").asText(), autre.path("version").asLong(), pec, true);
        assertThat(rat.statut()).isEqualTo(403);
        assertThat(rat.code()).isEqualTo("ACCES_REFUSE");

        // écran de la secrétaire : espion des requêtes envoyées par le front
        secretaireConnectee();
        PecAgendaPage agenda = agendaAuJour(1);
        espionner();
        HorsAccordDialogPage dialogue = agenda.changerStatutAvecConfirmation("EFFECTUE", rdvId);
        assertThat(dialogue.ouvert()).as("la confirmation est demandée APRÈS un premier 409").isTrue();
        dialogue.confirmer();
        attente().until(dr -> agenda.erreurActionAffichee());
        assertThat(agenda.erreurAction()).contains("pas le droit");
        assertThat(agenda.statut(rdvId)).isEqualTo("PLANIFIE");
        assertThat(rdv(p, rdvId, 1).path("statut").asText()).isEqualTo("PLANIFIE");
        java.util.List<String> envoyees = requetesStatut();
        assertThat(envoyees).as("deux PUT /statut : sans puis avec confirmation").hasSize(2);
        assertThat(envoyees.get(0)).as("D-60 : la première requête ne porte pas confirmerHorsAccord").doesNotContain("confirmerHorsAccord");
        assertThat(envoyees.get(1)).contains("\"confirmerHorsAccord\":true");

        // le kiné, lui, confirme et la séance passe EFFECTUE
        org.openqa.selenium.WebDriver second = nouveauNavigateur();
        new pages.ConnexionPage(second).ouvrir().seConnecter(support.Config.KINE_A, support.Config.MDP_DEMO);
        PecAgendaPage agendaKine = new PecAgendaPage(second);
        agendaKine.attendreCharge();
        agendaKine.allerAuJour(jour(1));
        HorsAccordDialogPage d2 = agendaKine.changerStatutAvecConfirmation("EFFECTUE", rdvId);
        d2.confirmer();
        agendaKine.attendreStatut(rdvId, "EFFECTUE");
        assertThat(rdv(p, rdvId, 1).path("statut").asText()).isEqualTo("EFFECTUE");
        assertThat(rdv(p, rdvId, 1).path("horsAccord").asBoolean()).isTrue();
    }

    private void espionner() {
        ((JavascriptExecutor) driver).executeScript(
                "window.__espion = [];"
                + "const ouvrir = XMLHttpRequest.prototype.open, envoyer = XMLHttpRequest.prototype.send;"
                + "XMLHttpRequest.prototype.open = function(m, u) { this.__m = m; this.__u = u; return ouvrir.apply(this, arguments); };"
                + "XMLHttpRequest.prototype.send = function(b) { window.__espion.push(this.__m + ' ' + this.__u + ' ' + (b || '')); return envoyer.apply(this, arguments); };"
                + "const f = window.fetch; if (f) { window.fetch = function(i, o) { window.__espion.push('FETCH ' + (o && o.method || 'GET') + ' ' + (typeof i === 'string' ? i : i.url) + ' ' + ((o && o.body) || '')); return f.apply(this, arguments); }; }");
    }

    @SuppressWarnings("unchecked")
    private java.util.List<String> requetesStatut() {
        java.util.List<String> toutes = (java.util.List<String>) ((JavascriptExecutor) driver).executeScript("return window.__espion;");
        return toutes.stream().filter(s -> s.contains("PUT") && s.contains("/statut")).toList();
    }
}
