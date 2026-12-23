package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.AgendaPage;
import pages.ConnexionPage;
import pages.ShellPage;
import support.AgendaApi;
import support.AgendaE2EBase;
import support.ApiClient;
import support.Config;
import support.Fixtures;

/** S3 critère 6 : un utilisateur d'un autre cabinet ne voit jamais l'agenda de ce cabinet, ni par l'écran ni par l'API. */
class IsolationAgendaE2E extends AgendaE2EBase {

    private static final List<DayOfWeek> LMV = List.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY);

    @Test
    @DisplayName("Critère 6 (écran) : le kiné du cabinet B n'affiche aucun rendez-vous ni nom de patient du cabinet A, mais voit les siens")
    void critere6_ecran_le_cabinet_b_ne_voit_pas_l_agenda_du_cabinet_a() {
        Patient p = patientUnique();
        LocalDate lundi = AgendaApi.lundiDans(2);
        JsonNode serie = AgendaApi.creerSerie(kine, AgendaApi.serie(p.id(), 3, LMV, LocalTime.of(18, 0), 30, lundi));
        Set<String> idsA = rendezVous(p.id()).stream().map(n -> n.path("id").asText()).collect(Collectors.toSet());
        assertThat(idsA).hasSize(3);

        ApiClient b = Fixtures.kineB();
        JsonNode sb1 = AgendaApi.listerPeriode(b, AgendaApi.aujourdhui().minusDays(30), AgendaApi.aujourdhui().plusDays(60), "").stream()
                .findFirst().orElseThrow(() -> new IllegalStateException("la démo du cabinet B devrait avoir des rendez-vous (SB1)"));

        // 1) la semaine où A a ses séances : B ne voit ni les cartes ni le nom du patient de A
        ShellPage shell = new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_B, Config.MDP_KINE_B);
        AgendaPage agenda = shell.ouvrirAgenda().allerAuJour(lundi);
        assertThat(agenda.idsAffiches()).doesNotContainAnyElementsOf(idsA);
        assertThat(driver.getPageSource()).doesNotContain(p.nom());

        // 2) témoin positif : B voit bien SES rendez-vous (sinon le test ne prouverait rien)
        LocalDate jourB = AgendaApi.listerPeriode(b, AgendaApi.aujourdhui(), AgendaApi.aujourdhui().plusDays(60), "").stream()
                .map(AgendaE2EBase::jourLocal).min(LocalDate::compareTo).orElse(null);
        if (jourB != null) {
            agenda.allerAuJour(jourB);
            assertThat(agenda.idsAffiches()).isNotEmpty().doesNotContainAnyElementsOf(idsA);
        }
        assertThat(sb1.path("patient").path("nom").asText()).isNotEqualTo(p.nom());
        assertThat(serie.path("rendezVous")).hasSize(3);
    }

    @Test
    @DisplayName("Critère 6 (API) : le cabinet B ne liste, ne lit, ne modifie ni ne planifie rien dans l'agenda du cabinet A ; l'agenda de A reste intact")
    void critere6_api_aucune_fuite_ni_ecriture_entre_cabinets() {
        Patient p = patientUnique();
        LocalDate lundi = AgendaApi.lundiDans(3);
        JsonNode serie = AgendaApi.creerSerie(kine, AgendaApi.serie(p.id(), 3, LMV, LocalTime.of(18, 0), 30, lundi));
        List<JsonNode> avant = rendezVous(p.id());
        String idA = avant.get(0).path("id").asText();
        ApiClient b = Fixtures.kineB();
        LocalDate de = AgendaApi.aujourdhui().minusDays(60);
        LocalDate a = AgendaApi.aujourdhui().plusDays(400);

        // liste : ni par patient, ni sur la période
        assertThat(AgendaApi.rendezVousDuPatient(b, p.id(), de, a)).as("filtre par patient d'un autre cabinet").isEmpty();
        assertThat(AgendaApi.listerPeriode(b, de, a, "").stream().map(n -> n.path("id").asText())).doesNotContain(idA);
        assertThat(AgendaApi.listerPeriode(b, de, a, "").stream().map(n -> n.path("patient").path("id").asText())).doesNotContain(p.id().toString());
        // et inversement : A ne voit pas les patients de B (B01 de la démo)
        assertThat(AgendaApi.rendezVousDuPatient(kine, Fixtures.idDemo("B01"), de, a)).isEmpty();

        // écriture : 404 (ressource inconnue de ce cabinet), jamais 200
        long version = avant.get(0).path("version").asLong();
        assertThat(b.ecrire("PUT", "/api/v1/rendez-vous/" + idA + "/statut", Map.of("statut", "ANNULE", "version", version)).statut()).isEqualTo(404);
        assertThat(b.ecrire("PATCH", "/api/v1/rendez-vous/" + idA, Map.of("dureeMinutes", 90, "version", version)).statut()).isEqualTo(404);
        // planification d'une série pour un patient d'un autre cabinet : refusée, rien n'est créé
        ApiClient.Reponse creation = b.ecrire("POST", "/api/v1/series", AgendaApi.serie(p.id(), 2, LMV, LocalTime.of(18, 0), 30, lundi.plusWeeks(10)));
        assertThat(creation.statut()).isIn(400, 404);
        ApiClient.Reponse simulation = b.ecrire("POST", "/api/v1/series/simulation", AgendaApi.serie(p.id(), 2, LMV, LocalTime.of(18, 0), 30, lundi));
        assertThat(simulation.statut()).isIn(400, 404);

        // l'agenda de A est strictement inchangé
        List<JsonNode> apres = rendezVous(p.id());
        assertThat(apres).hasSize(3);
        for (int i = 0; i < 3; i++) {
            assertThat(apres.get(i).path("statut").asText()).isEqualTo("PLANIFIE");
            assertThat(apres.get(i).path("dureeMinutes").asInt()).isEqualTo(30);
            assertThat(apres.get(i).path("version").asLong()).isEqualTo(avant.get(i).path("version").asLong());
        }
        assertThat(serie.path("serieId").asText()).isNotBlank();
    }

    @Test
    @DisplayName("Critère 6 (créneaux) : le même horaire dans les deux cabinets ne crée aucun conflit (le conflit est propre au cabinet)")
    void critere6_meme_creneau_dans_deux_cabinets_sans_conflit() {
        // la démo place déjà une série du cabinet B les lundis et mercredis à 09h00 (SB1) et SA1 chez A : les deux coexistent
        ApiClient b = Fixtures.kineB();
        LocalDate auj = AgendaApi.aujourdhui();
        List<JsonNode> sb = AgendaApi.listerPeriode(b, auj.minusDays(30), auj.plusDays(60), "");
        List<JsonNode> sa = AgendaApi.listerPeriode(kine, auj.minusDays(30), auj.plusDays(60), "");
        assertThat(sb).as("démo du cabinet B").isNotEmpty();
        boolean memeCreneau = sb.stream().anyMatch(rb -> sa.stream().anyMatch(ra -> ra.path("debut").asText().equals(rb.path("debut").asText())));
        assertThat(memeCreneau).as("la démo prévoit des créneaux identiques dans les deux cabinets").isTrue();
        assertThat(sa.stream().map(n -> n.path("patient").path("id").asText()).collect(Collectors.toSet()))
                .doesNotContainAnyElementsOf(sb.stream().map(n -> n.path("patient").path("id").asText()).collect(Collectors.toSet()));
    }
}
