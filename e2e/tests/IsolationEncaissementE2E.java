package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.CaissePage;
import pages.EncaissementDetailPage;
import pages.ImpayesPage;
import pages.PatientDetailPage;
import pages.RecuPage;
import support.AgendaApi;
import support.ApiClient;
import support.Fixtures;
import support.FacturationApi;
import support.FacturationDb;
import support.Lot2E2EBase;

/**
 * S6a T9 : séparation entre cabinets pour les encaissements, paiements, reçus, factures, caisse, impayés et solde. Un kiné ne voit jamais les
 * données de l'autre cabinet : 404 identique à un identifiant inexistant, aucune écriture, aucun nom de patient à l'écran.
 */
class IsolationEncaissementE2E extends Lot2E2EBase {

    private static void assertIntrouvable(ApiClient.Reponse r, String nomInterdit) {
        assertThat(r.statut()).isEqualTo(404);
        assertThat(r.code()).isEqualTo("RESSOURCE_INTROUVABLE");
        assertThat(r.corps()).doesNotContain(nomInterdit);
    }

    @Test
    @DisplayName("T9 Le kiné du cabinet B reçoit 404 sur l'encaissement, le paiement, le reçu, la facture et le solde du cabinet A, sans écriture")
    void cabinet_b_ne_voit_pas_les_encaissements_de_a_api() {
        Creance pec = creancePec(0);
        JsonNode emis = FacturationApi.payerOk(kine, pec.id(), 6_000, "ESPECES");
        String paiementId = emis.path("paiement").path("id").asText();
        String recuId = emis.path("recu").path("id").asText();
        Creance hors = creanceHorsCnam(1, 11_500);
        String factureId = FacturationApi.emettreOk(kine, hors.id()).path("id").asText();
        long paiementsAvant = FacturationDb.compterPaiements(pec.id());
        long facturesAvant = FacturationDb.compterFacturesCabinet(cabinetA);
        long numerosAvant = FacturationDb.dernierRecu(cabinetA, anneeCourante());
        ApiClient b = kineB();
        long version = FacturationApi.lireEncaissement(kine, pec.id()).json().path("version").asLong();
        String nom = pec.patient().nom();
        UUID inconnu = UUID.randomUUID();

        // référence : le 404 d'un identifiant inexistant
        ApiClient.Reponse ref = FacturationApi.lireEncaissement(b, inconnu.toString());
        assertThat(ref.statut()).isEqualTo(404);

        assertIntrouvable(FacturationApi.lireEncaissement(b, pec.id()), nom);
        assertIntrouvable(FacturationApi.payer(b, pec.id(), 1_000, "ESPECES", version), nom);
        assertIntrouvable(FacturationApi.corriger(b, hors.id(), 1, 30_000L), nom);
        assertIntrouvable(FacturationApi.emettre(b, hors.id()), nom);
        assertIntrouvable(FacturationApi.annulerPaiement(b, paiementId), nom);
        assertIntrouvable(FacturationApi.lireRecu(b, recuId), nom);
        assertIntrouvable(FacturationApi.lireFacture(b, factureId), nom);
        assertIntrouvable(FacturationApi.avoir(b, factureId, "ERREUR_MONTANT"), nom);
        assertIntrouvable(FacturationApi.solde(b, pec.patient().id()), nom);
        ApiClient.Reponse ouvrir = FacturationApi.ouvrir(b, hors.rdvId(), 11_500L);
        assertThat(ouvrir.statut()).as("ouvrir l'encaissement d'une séance du cabinet A depuis B").isEqualTo(404);
        assertThat(ouvrir.corps()).doesNotContain(nom);
        assertThat(ref.json().path("code").asText()).isEqualTo(ouvrir.json().path("code").asText());

        // listes et caisse de B sans aucune ligne de A
        String liste = FacturationApi.impayes(b, "soldeRestant=true&size=50").corps();
        assertThat(liste).doesNotContain(pec.id()).doesNotContain(hors.id()).doesNotContain(nom).doesNotContain(hors.patient().nom());
        String caisse = FacturationApi.caisse(b, null).corps();
        assertThat(caisse).doesNotContain(paiementId).doesNotContain(nom);
        assertThat(FacturationApi.impayes(b, "soldeRestant=true&patientId=" + pec.patient().id()).json().path("totalElements").asLong()).isZero();

        // aucune écriture
        assertThat(FacturationDb.compterPaiements(pec.id())).isEqualTo(paiementsAvant);
        assertThat(FacturationDb.compterFacturesCabinet(cabinetA)).isEqualTo(facturesAvant);
        assertThat(FacturationDb.dernierRecu(cabinetA, anneeCourante())).isEqualTo(numerosAvant);
        assertThat(FacturationDb.ligneFacture(factureId).get(2)).isEqualTo("EMISE");
        assertThat(FacturationApi.lireEncaissement(kine, pec.id()).json().path("soldeMillimes").asLong()).isEqualTo(9_000);
    }

    @Test
    @DisplayName("T9 L'inverse : le kiné du cabinet A ne voit ni l'encaissement, ni le paiement, ni la facture du cabinet B ; numérotation et caisse indépendantes")
    void cabinet_a_ne_voit_pas_les_encaissements_de_b() {
        Patient pb = patientB();
        JsonNode rdv = FacturationApi.seanceEffectuee(kineB(), pb.id(), jour(0));
        String encB = FacturationApi.ouvrirOk(kineB(), rdv.path("id").asText(), 11_500).path("id").asText();
        int annee = anneeCourante();
        long maxEssaiB = FacturationDb.numeros(cabinetB, true, annee).stream().mapToLong(Integer::longValue).max().orElse(0);
        JsonNode emis = FacturationApi.payerOk(kineB(), encB, 11_500, "VIREMENT");
        String paiementB = emis.path("paiement").path("id").asText();
        String factureB = emis.path("facture").path("id").asText();
        assertThat(emis.path("facture").path("numero").asLong()).as("numérotation du cabinet B indépendante : sa propre suite").isEqualTo(maxEssaiB + 1);
        assertThat(FacturationApi.caisse(kineB(), null).corps()).contains(paiementB);

        assertIntrouvable(FacturationApi.lireEncaissement(kine, encB), pb.nom());
        assertIntrouvable(FacturationApi.payer(kine, encB, 1_000, "ESPECES", 0), pb.nom());
        assertIntrouvable(FacturationApi.annulerPaiement(kine, paiementB), pb.nom());
        assertIntrouvable(FacturationApi.lireFacture(kine, factureB), pb.nom());
        assertIntrouvable(FacturationApi.avoir(kine, factureB, "ERREUR_MONTANT"), pb.nom());
        assertIntrouvable(FacturationApi.solde(kine, pb.id()), pb.nom());
        assertThat(FacturationApi.caisse(kine, null).corps()).doesNotContain(paiementB).doesNotContain(pb.nom());
        assertThat(FacturationApi.impayes(kine, "soldeRestant=false&size=50").corps()).doesNotContain(encB);
        assertThat(FacturationDb.compterPaiements(encB)).isEqualTo(1);
        assertThat(FacturationDb.ligneFacture(factureB).get(2)).isEqualTo("EMISE");
    }

    @Test
    @DisplayName("T9 Écrans : le kiné de B ouvrant l'encaissement, le reçu, la caisse, les impayés ou la fiche patient de A ne voit ni nom ni montant de A")
    void cabinet_b_ne_voit_rien_de_a_a_l_ecran() {
        Creance c = creancePec(0);
        JsonNode emis = FacturationApi.payerOk(kine, c.id(), 6_000, "ESPECES");
        String recuId = emis.path("recu").path("id").asText();
        String paiementId = emis.path("paiement").path("id").asText();
        String nom = c.patient().nom();

        new pages.ConnexionPage(driver).ouvrir().seConnecter(support.Config.KINE_B, support.Config.MDP_KINE_B);
        EncaissementDetailPage detail = new EncaissementDetailPage(driver);
        detail.ouvrirUrl("/encaissements/" + c.id());
        detail.attendreCharge().attendreErreur();
        assertThat(detail.resumeAffiche()).isFalse();
        String texte = driver.findElement(org.openqa.selenium.By.tagName("body")).getText();
        assertThat(texte).doesNotContain(nom).doesNotContain("6,000").doesNotContain("15,000");

        RecuPage recu = new RecuPage(driver);
        recu.ouvrirUrl("/recus/" + recuId);
        recu.attendreErreur();
        assertThat(recu.documentAffiche()).isFalse();
        assertThat(recu.texteComplet()).doesNotContain(nom).doesNotContain("R-");

        CaissePage caisse = new CaissePage(driver).ouvrir();
        assertThat(caisse.ligne(paiementId)).isFalse();
        assertThat(caisse.texteComplet()).doesNotContain(nom);

        ImpayesPage impayes = new ImpayesPage(driver).ouvrir("patientId=" + c.patient().id());
        assertThat(impayes.ligne(c.id())).isFalse();
        assertThat(impayes.texteComplet()).doesNotContain(nom);

        PatientDetailPage fiche = new PatientDetailPage(driver);
        fiche.ouvrirUrl("/patients/" + c.patient().id());
        fiche.attendreCharge();
        assertThat(fiche.introuvableAffiche()).isTrue();
        assertThat(fiche.solde().panneauPresent()).as("pas de panneau de solde pour un patient d'un autre cabinet").isFalse();
        assertThat(driver.findElement(org.openqa.selenium.By.tagName("body")).getText()).doesNotContain(nom);
        // la démo de B n'est pas modifiée par ces lectures
        assertThat(FacturationDb.compterEncaissementsRdv(c.rdvId())).isEqualTo(1);
        assertThat(List.of(Fixtures.class, AgendaApi.class)).isNotEmpty();
    }
}
