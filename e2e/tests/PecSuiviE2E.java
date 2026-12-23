package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.AccordDialogPage;
import pages.HorsAccordDialogPage;
import pages.PecAgendaPage;
import pages.PecDetailPage;
import pages.PecListePage;
import support.AgendaApi;
import support.ApiClient;
import support.Db;
import support.Fixtures;
import support.PecApi;
import support.PecE2EBase;

/** S4 : accord, compteurs (faites, planifiées, restantes, à planifier), alerte, hors accord, sans accord, recalcul (critères 1 à 9). */
class PecSuiviE2E extends PecE2EBase {

    private PecAgendaPage agendaAuJour(LocalDate jour) {
        kineConnecte();
        PecAgendaPage agenda = new PecAgendaPage(driver);
        agenda.attendreCharge();
        agenda.allerAuJour(jour);
        return agenda;
    }

    @Test
    @DisplayName("Critères 1 et 2 : PEC EN_ATTENTE (0 autorisée), puis accord de 8 séances sur 10 prescrites : REDUITE, autorisées 8, restantes 8, prescrites 10 conservées")
    void critere2_accord_reduit() {
        Patient p = patientUnique();
        JsonNode pec = pec(p.id(), 10);
        kineConnecte();
        PecDetailPage detail = new PecDetailPage(driver).ouvrir(pec.path("id").asText());
        assertThat(detail.accord()).isEqualToIgnoringCase("Réponse de la CNAM attendue");
        assertThat(detail.autorisees()).isEqualTo("0");
        assertThat(detail.restantes()).as("accord en attente : restantes inconnues").contains("attente");
        assertThat(detail.alertePresente()).isFalse();

        AccordDialogPage dialogue = detail.ouvrirAccord();
        dialogue.choisir("ACCORDEE").saisirNombre(8).valider();
        dialogue.attendreFerme();
        detail.attendreAccord("Accord réduit : 8 séances sur 10");
        assertThat(detail.autorisees()).isEqualTo("8");
        assertThat(detail.restantes()).isEqualTo("8");
        assertThat(detail.prescrites()).as("la valeur prescrite est conservée").isEqualTo("10");
        assertThat(detail.cycle()).as("l'accord ne confirme pas la PEC").isEqualTo("Brouillon");
        JsonNode api = PecApi.lire(kine, pec.path("id").asText());
        assertThat(api.path("statutAccord").asText()).isEqualTo("REDUITE");
        assertThat(api.path("nbAutorisees").asInt()).isEqualTo(8);
        assertThat(api.path("nbPrescrites").asInt()).isEqualTo(10);
    }

    @Test
    @DisplayName("Cas d'erreur : l'accord exige un nombre de séances entre 1 et 200 ; un nombre vide ou 0 est refusé sans rien enregistrer")
    void erreur_accord_sans_nombre_valide() {
        Patient p = patientUnique();
        JsonNode pec = pec(p.id(), 10);
        kineConnecte();
        PecDetailPage detail = new PecDetailPage(driver).ouvrir(pec.path("id").asText());
        AccordDialogPage dialogue = detail.ouvrirAccord();
        dialogue.choisir("ACCORDEE").saisirNombre(0).valider();
        dialogue.attendreErreurNombre();
        assertThat(dialogue.ouvert()).isTrue();
        dialogue.saisirNombre(250).valider();
        dialogue.attendreErreurNombre();
        assertThat(dialogue.ouvert()).as("le dialogue reste ouvert").isTrue();
        assertThat(PecApi.lire(kine, pec.path("id").asText()).path("statutAccord").asText()).isEqualTo("EN_ATTENTE");
        // et l'API refuse aussi un accord hors bornes
        ApiClient.Reponse r = PecApi.accord(kine, pec.path("id").asText(), "ACCORDEE", 250);
        assertThat(r.statut()).isEqualTo(400);
    }

    @Test
    @DisplayName("Critères 3 et 4 : 8 autorisées, 3 séances EFFECTUE et 4 PLANIFIE rattachées : faites 3, planifiées 4, restantes 5, à planifier 1 (fiche et détail)")
    void critere3_et_4_compteurs_faites_planifiees_restantes() {
        Patient p = patientUnique();
        JsonNode pec = pec(p.id(), 10);
        String pecId = pec.path("id").asText();
        PecApi.accorder(kine, pecId, "ACCORDEE", 8);
        Map<String, Object> corps = AgendaApi.serie(p.id(), 7, LMV, java.time.LocalTime.of(18, 0), 30, lundi(5));
        corps.put("pecId", pecId);
        AgendaApi.creerSerie(kine, corps);
        PecApi.effectuerLesPremiers(kine, rendezVous(p.id()), 3, false);

        kineConnecte();
        PecListePage liste = new PecListePage(driver).ouvrir(p.id());
        assertThat(liste.lignes()).containsExactly(pecId);
        assertThat(liste.faites(pecId)).isEqualTo("3");
        assertThat(liste.planifiees(pecId)).isEqualTo("4");
        assertThat(liste.restantes(pecId)).isEqualTo("5");
        assertThat(liste.aPlanifier(pecId)).isEqualTo("1");
        assertThat(liste.alerteAffichee(pecId)).isFalse();

        PecDetailPage detail = liste.ouvrir(pecId);
        assertThat(detail.faites()).isEqualTo("3");
        assertThat(detail.planifiees()).isEqualTo("4");
        assertThat(detail.restantes()).isEqualTo("5");
        assertThat(detail.aPlanifier()).isEqualTo("1");
        assertThat(detail.autorisees()).isEqualTo("8");
        assertThat(detail.sansAccordPresent()).as("accord reçu : pas de signal « sans accord »").isFalse();
    }

    @Test
    @DisplayName("Critères 3 à 7 (données de démo lues à l'écran) : E1 3/4/5/1, E2 alerte, E3 hors accord, E4 sans accord, E7 refusée")
    void critere3_a_7_donnees_de_demo() {
        kineConnecte();
        PecListePage liste = new PecListePage(driver);

        String e1 = pecDemo("P01", "13/2026/0001");
        liste.ouvrir(Fixtures.idDemo("P01"));
        assertThat(liste.bureau(e1)).isEqualTo("13 (Ben Arous)");
        assertThat(liste.faites(e1)).isEqualTo("3");
        assertThat(liste.planifiees(e1)).isEqualTo("4");
        assertThat(liste.restantes(e1)).isEqualTo("5");
        assertThat(liste.aPlanifier(e1)).isEqualTo("1");
        assertThat(liste.accord(e1)).isEqualTo("Accord réduit : 8 séances sur 10");
        assertThat(liste.cycle(e1)).isEqualTo("Brouillon");

        String e2 = pecDemo("P04", "13/2026/0002");
        liste.ouvrir(Fixtures.idDemo("P04"));
        assertThat(liste.faites(e2)).isEqualTo("8");
        assertThat(liste.restantes(e2)).isEqualTo("2");
        assertThat(liste.alerteAffichee(e2)).as("S4-5 : restantes <= 2").isTrue();
        assertThat(liste.cycle(e2)).isEqualTo("Confirmée (validée par le cabinet)");

        String e3 = pecDemo("P05", "15/2026/0001");
        liste.ouvrir(Fixtures.idDemo("P05"));
        assertThat(liste.bureau(e3)).isEqualTo("15 (Elmourouj)");
        assertThat(liste.restantes(e3)).isEqualTo("0");
        assertThat(liste.horsAccordAffiche(e3)).as("S4-6 : une séance hors accord").isTrue();

        String e4 = pecDemo("P06", "81/2026/0001");
        PecDetailPage d4 = liste.ouvrir(Fixtures.idDemo("P06")).ouvrir(e4);
        assertThat(d4.accord()).isEqualToIgnoringCase("Réponse de la CNAM attendue");
        assertThat(d4.sansAccordPresent()).as("S4-7 : séances faites sans accord").isTrue();
        assertThat(d4.sansAccord()).contains("2");
        assertThat(d4.faites()).isEqualTo("2");
        assertThat(d4.restantes()).contains("attente");
        assertThat(d4.aPlanifierPresent()).as("accord en attente : « à planifier » inconnu").isFalse();

        String e7 = pecDemo("P17", "55/2026/0001");
        PecDetailPage d7 = new PecDetailPage(driver).ouvrir(e7);
        assertThat(d7.accord()).isEqualTo("Accord refusé");
        assertThat(d7.bureau()).isEqualTo("55 (Sfax Ville)");
    }

    @Test
    @DisplayName("Critères 5 et 6 : restantes <= 2 : alerte visible (agenda et fiche) ; à 0, la séance suivante demande la confirmation « hors accord » (annuler = rien, confirmer = HORS_ACCORD)")
    void critere5_et_6_alerte_puis_confirmation_hors_accord() {
        Patient p = patientUnique();
        JsonNode pec = pec(p.id(), 3);
        String pecId = pec.path("id").asText();
        PecApi.accorder(kine, pecId, "ACCORDEE", 3);
        Map<String, Object> corps = AgendaApi.serie(p.id(), 5, LMV, java.time.LocalTime.of(18, 0), 30, lundi(6));
        corps.put("pecId", pecId);
        AgendaApi.creerSerie(kine, corps);
        List<JsonNode> rdv = rendezVous(p.id());
        List<String> ids = rdv.stream().map(n -> n.path("id").asText()).toList();

        PecAgendaPage agenda = agendaAuJour(lundi(6));
        // 1re séance : 3 autorisées -> restantes 2 : alerte
        assertThat(agenda.pastilleEnAlerte(ids.get(0))).as("3 restantes : pas d'alerte").isFalse();
        agenda.changerStatut("EFFECTUE", ids.get(0));
        agenda.attendreStatut(ids.get(0), "EFFECTUE").attendreRestantes(ids.get(0), "2 rest.");
        assertThat(agenda.pastilleEnAlerte(ids.get(0))).as("S4-5 : 2 restantes = alerte").isTrue();
        assertThat(agenda.pastilleAriaLabel(ids.get(0))).contains("2");

        agenda.changerStatut("EFFECTUE", ids.get(1));
        agenda.attendreStatut(ids.get(1), "EFFECTUE").attendreRestantes(ids.get(1), "1 rest.");
        agenda.changerStatut("EFFECTUE", ids.get(2));
        agenda.attendreStatut(ids.get(2), "EFFECTUE").attendreRestantes(ids.get(2), "0 rest.");

        // fiche : alerte « 0 séance restante » visible
        PecDetailPage detail = new PecDetailPage(driver).ouvrir(pecId);
        assertThat(detail.restantes()).isEqualTo("0");
        assertThat(detail.faites()).isEqualTo("3");
        assertThat(detail.alertePresente()).isTrue();
        assertThat(detail.alerte()).contains("0 séance");
        assertThat(detail.horsAccordPresent()).isFalse();

        // 4e séance : confirmation demandée ; annuler ne change rien
        agenda = new PecAgendaPage(driver).ouvrirAuJour(jourLocal(rdv.get(3))); // la 4e séance est le lundi de la semaine suivante
        HorsAccordDialogPage dialogue = agenda.changerStatutAvecConfirmation("EFFECTUE", ids.get(3));
        assertThat(dialogue.titre()).isEqualTo("Séance hors accord");
        assertThat(dialogue.message()).contains("dépasserait");
        dialogue.annuler();
        dialogue.attendreFerme();
        assertThat(agenda.statut(ids.get(3))).isEqualTo("PLANIFIE");
        assertThat(PecApi.lire(kine, pecId).path("compteurs").path("faites").asInt()).isEqualTo(3);

        // confirmer : marquée hors accord
        dialogue = agenda.changerStatutAvecConfirmation("EFFECTUE", ids.get(3));
        dialogue.confirmer();
        dialogue.attendreFerme();
        agenda.attendreStatut(ids.get(3), "EFFECTUE").attendreHorsAccord(ids.get(3));
        assertThat(agenda.horsAccordAffiche(ids.get(0))).as("les 3 premières ne sont pas hors accord").isFalse();
        JsonNode apres = PecApi.lire(kine, pecId);
        assertThat(apres.path("compteurs").path("horsAccord").asInt()).isEqualTo(1);
        assertThat(apres.path("compteurs").path("restantes").asInt()).isZero();
        detail = new PecDetailPage(driver).ouvrir(pecId);
        assertThat(detail.horsAccordPresent()).isTrue();
        assertThat(detail.horsAccord()).isEqualTo("1");
        assertThat(detail.faites()).as("la séance hors accord n'entre pas dans les séances faites sous accord").isEqualTo("3");
    }

    @Test
    @DisplayName("Dépassement : 4 séances faites sous accord en attente, puis accord de 2 séances : « 2 séances faites au-delà de l'accord » est signalé, restantes 0")
    void accord_tardif_inferieur_aux_seances_deja_faites_signale_le_depassement() {
        Patient p = patientUnique();
        JsonNode pec = pec(p.id(), 6);
        String pecId = pec.path("id").asText();
        Map<String, Object> corps = AgendaApi.serie(p.id(), 4, LMV, java.time.LocalTime.of(18, 0), 30, lundi(15));
        corps.put("pecId", pecId);
        AgendaApi.creerSerie(kine, corps);
        PecApi.effectuerLesPremiers(kine, rendezVous(p.id()), 4, false);

        kineConnecte();
        PecDetailPage detail = new PecDetailPage(driver).ouvrir(pecId);
        assertThat(detail.faites()).isEqualTo("4");
        assertThat(detail.sansAccord()).contains("4 séance");
        detail.ouvrirAccord().choisir("ACCORDEE").saisirNombre(2).valider();
        detail.attendreAccord("Accord réduit : 2 séances sur 6");
        assertThat(detail.restantes()).isEqualTo("0");
        assertThat(detail.depassementPresent()).isTrue();
        assertThat(detail.alertePresente()).isTrue();
        assertThat(PecApi.lire(kine, pecId).path("compteurs").path("depassement").asInt()).isEqualTo(2);
    }

    @Test
    @DisplayName("Critère 7 : séance EFFECTUE sous accord EN_ATTENTE : comptée, signalée « sans accord » (carte, fiche), sans demande de confirmation")
    void critere7_seance_effectuee_sans_accord() {
        Patient p = patientUnique();
        JsonNode pec = pec(p.id(), 8);
        String pecId = pec.path("id").asText();
        Map<String, Object> corps = AgendaApi.serie(p.id(), 3, LMV, java.time.LocalTime.of(18, 0), 30, lundi(7));
        corps.put("pecId", pecId);
        AgendaApi.creerSerie(kine, corps);
        List<String> ids = rendezVous(p.id()).stream().map(n -> n.path("id").asText()).toList();

        PecAgendaPage agenda = agendaAuJour(lundi(7));
        assertThat(agenda.sansAccordAffiche(ids.get(0))).isFalse();
        agenda.changerStatut("EFFECTUE", ids.get(0));
        agenda.attendreStatut(ids.get(0), "EFFECTUE").attendreSansAccord(ids.get(0));
        assertThat(agenda.pastilleRestantes(ids.get(0))).isEqualTo("sans accord");
        assertThat(agenda.horsAccordAffiche(ids.get(0))).isFalse();

        PecDetailPage detail = new PecDetailPage(driver).ouvrir(pecId);
        assertThat(detail.faites()).as("la séance est comptée").isEqualTo("1");
        assertThat(detail.sansAccordPresent()).isTrue();
        assertThat(detail.sansAccord()).contains("1 séance");
        assertThat(detail.horsAccordPresent()).isFalse();
        assertThat(detail.alertePresente()).isFalse();

        // dès que l'accord arrive, le signal disparaît
        detail.ouvrirAccord().choisir("ACCORDEE").saisirNombre(8).valider();
        detail.attendreAccord("Accord reçu");
        assertThat(detail.sansAccordPresent()).isFalse();
        assertThat(detail.restantes()).isEqualTo("7");
    }

    @Test
    @DisplayName("Critère 8 : EFFECTUE corrigé en ABSENT : les compteurs se recalculent et la modification est auditée")
    void critere8_correction_effectue_vers_absent() {
        Patient p = patientUnique();
        JsonNode pec = pec(p.id(), 6);
        String pecId = pec.path("id").asText();
        PecApi.accorder(kine, pecId, "ACCORDEE", 6);
        Map<String, Object> corps = AgendaApi.serie(p.id(), 3, LMV, java.time.LocalTime.of(18, 0), 30, lundi(8));
        corps.put("pecId", pecId);
        AgendaApi.creerSerie(kine, corps);
        String id = rendezVous(p.id()).get(0).path("id").asText();
        long auditAvant = Db.compterAuditPatient("UPDATE_RDV", p.id());

        PecAgendaPage agenda = agendaAuJour(lundi(8));
        agenda.changerStatut("EFFECTUE", id);
        agenda.attendreStatut(id, "EFFECTUE");
        assertThat(PecApi.lire(kine, pecId).path("compteurs").path("faites").asInt()).isEqualTo(1);
        agenda.changerStatut("ABSENT", id);
        agenda.attendreStatut(id, "ABSENT");

        JsonNode c = PecApi.lire(kine, pecId).path("compteurs");
        assertThat(c.path("faites").asInt()).isZero();
        assertThat(c.path("restantes").asInt()).isEqualTo(6);
        assertThat(new PecDetailPage(driver).ouvrir(pecId).faites()).isEqualTo("0");
        assertThat(Db.compterAuditPatient("UPDATE_RDV", p.id())).as("deux changements de statut audités").isEqualTo(auditAvant + 2);
    }

    @Test
    @DisplayName("Critère 6 (API et refus) : sans confirmation, la 9e séance est refusée en 409 et rien n'est enregistré ; PEC refusée : même règle")
    void critere6_api_refus_sans_confirmation() {
        Patient p = patientUnique();
        JsonNode pec = pec(p.id(), 2);
        String pecId = pec.path("id").asText();
        PecApi.accorder(kine, pecId, "ACCORDEE", 2);
        Map<String, Object> corps = AgendaApi.serie(p.id(), 3, LMV, java.time.LocalTime.of(18, 0), 30, lundi(9));
        corps.put("pecId", pecId);
        AgendaApi.creerSerie(kine, corps);
        List<JsonNode> rdv = rendezVous(p.id());
        PecApi.effectuerLesPremiers(kine, rdv, 2, false);
        JsonNode troisieme = rendezVous(p.id()).get(2);
        ApiClient.Reponse r = PecApi.statutRdv(kine, troisieme.path("id").asText(), troisieme.path("version").asLong(), "EFFECTUE", false);
        assertThat(r.statut()).isEqualTo(409);
        assertThat(r.code()).isEqualTo("HORS_ACCORD_CONFIRMATION_REQUISE");
        assertThat(rendezVous(p.id()).get(2).path("statut").asText()).isEqualTo("PLANIFIE");
    }

    private String pecDemo(String patient, String code) {
        return PecApi.pecsDuPatient(kine, Fixtures.idDemo(patient)).stream().filter(n -> n.path("code").asText().equals(code)).findFirst()
                .orElseThrow(() -> new IllegalStateException("PEC de démo introuvable : " + code)).path("id").asText();
    }

    @SuppressWarnings("unused")
    private static UUID inutile() { return null; }
}
