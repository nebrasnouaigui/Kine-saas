package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.AgendaFeriePage;
import pages.ConnexionPage;
import pages.JoursFeriesPage;
import support.AgendaApi;
import support.AgendaE2EBase;
import support.ApiClient;
import support.Config;
import support.Db;
import support.Fixtures;
import support.JoursFeriesApi;
import support.JoursFeriesE2EBase;

/** S3b-1 critère 6 et S3b-2 critère 7 : un kiné ne voit jamais les jours fériés d'un autre cabinet, ni ne les supprime, ni ne les subit dans ses séries. */
class IsolationJoursFeriesE2E extends JoursFeriesE2EBase {

    private static final List<DayOfWeek> LMV = List.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY);

    @Test
    @DisplayName("S3b-1 critère 6 (API) : B ne liste aucun férié de A ; DELETE d'un férié de A depuis B : 404 identique à un identifiant inconnu, ligne intacte ; le même jour est permis dans B ; aucune écriture dans le journal de B")
    void critere6_api_le_cabinet_b_ne_voit_ni_ne_supprime_les_feries_de_a() {
        LocalDate jour = JoursFeriesApi.mercrediDans(30);
        String libA = JoursFeriesApi.libelleUnique();
        String idA = JoursFeriesApi.creerOk(kine, jour, libA).path("id").asText();
        ApiClient b = Fixtures.kineB();
        long auditBAvant = Db.compterAuditCabinet(cabinetB);

        // lecture : B ne voit rien (ni le libellé, ni la date, ni l'identifiant)
        ApiClient.Reponse liste = JoursFeriesApi.lire(b, jour.minusDays(30), jour.plusDays(30));
        assertThat(liste.statut()).isEqualTo(200);
        assertThat(liste.corps()).doesNotContain(libA).doesNotContain(idA).isEqualTo("[]");

        // suppression : 404 uniforme (identique à un identifiant qui n'existe nulle part), rien n'est supprimé
        ApiClient.Reponse deB = JoursFeriesApi.supprimer(b, idA);
        ApiClient.Reponse inconnu = JoursFeriesApi.supprimer(b, UUID.randomUUID().toString());
        assertThat(deB.statut()).isEqualTo(404);
        assertThat(inconnu.statut()).isEqualTo(404);
        assertThat(deB.code()).isEqualTo(inconnu.code());
        assertThat(deB.json().path("message").asText()).isEqualTo(inconnu.json().path("message").asText());
        assertThat(Db.compterJourFerie(cabinetA, jour.toString())).as("le férié de A est intact").isEqualTo(1);
        assertThat(Db.libelleJourFerie(idA)).isEqualTo(libA);
        assertThat(JoursFeriesApi.lister(kine, jour, jour)).extracting(n -> n.path("libelle").asText()).containsExactly(libA);

        // le même jour dans B : accepté, sans conflit avec A ; un doublon dans B reste refusé
        String libB = JoursFeriesApi.libelleUnique();
        JsonNode cree = JoursFeriesApi.creerOk(b, jour, libB);
        assertThat(cree.path("id").asText()).isNotEqualTo(idA);
        assertThat(JoursFeriesApi.creer(b, jour, JoursFeriesApi.libelleUnique()).statut()).isEqualTo(409);
        assertThat(JoursFeriesApi.lister(b, jour, jour)).extracting(n -> n.path("libelle").asText()).containsExactly(libB);
        assertThat(JoursFeriesApi.lister(kine, jour, jour)).as("A ne voit pas le férié de B").extracting(n -> n.path("libelle").asText()).containsExactly(libA);
        assertThat(Db.compterJourFerie(cabinetA, jour.toString())).isEqualTo(1);
        assertThat(Db.compterJourFerie(cabinetB, jour.toString())).isEqualTo(1);

        // A ne peut pas supprimer celui de B non plus
        assertThat(JoursFeriesApi.supprimer(kine, cree.path("id").asText()).statut()).isEqualTo(404);
        assertThat(Db.compterJourFerie(cabinetB, jour.toString())).isEqualTo(1);

        // journaux : la tentative de B n'a rien écrit chez A, les écritures de B sont dans le journal de B seulement
        assertThat(Db.auditsAction(cabinetB, "DELETE_JOUR_FERIE")).isEmpty();
        assertThat(Db.auditsAction(cabinetB, "CREATE_JOUR_FERIE")).anyMatch(a -> a.contains(libB)).noneMatch(a -> a.contains(libA));
        assertThat(Db.auditsAction(cabinetA, "CREATE_JOUR_FERIE")).anyMatch(a -> a.contains(libA)).noneMatch(a -> a.contains(libB));
        assertThat(Db.compterAuditCabinet(cabinetB)).isGreaterThan(auditBAvant);
    }

    @Test
    @DisplayName("S3b-1 critère 6 (écran) : le kiné du cabinet B n'affiche aucun férié de A dans Paramètres ni de bandeau dans son agenda, mais voit les siens")
    void critere6_ecran_le_cabinet_b_ne_voit_pas_les_feries_de_a() {
        LocalDate jourA = JoursFeriesApi.mercrediDans(7);
        LocalDate jourB = jourA.plusDays(1);
        String libA = JoursFeriesApi.libelleUnique();
        String libB = JoursFeriesApi.libelleUnique();
        JoursFeriesApi.creerOk(kine, jourA, libA);
        ApiClient b = Fixtures.kineB();

        new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_B, Config.MDP_KINE_B);
        JoursFeriesPage page = new JoursFeriesPage(driver).ouvrir();
        assertThat(page.vide()).as("B n'a aucun férié : la liste est vide").isTrue();
        assertThat(page.ligneAffichee(libA)).isFalse();
        assertThat(driver.getPageSource()).doesNotContain(libA);

        // B ajoute SON férié (écran), la ligne apparaît ; A n'est pas touché
        page.ajouter(jourB, libB).attendreMessage();
        page.attendreLigne(libB);
        assertThat(page.ligneAffichee(libA)).isFalse();
        assertThat(Db.compterJourFerie(cabinetB, jourB.toString())).isEqualTo(1);
        assertThat(Db.compterJourFerie(cabinetA, jourB.toString())).isZero();
        assertThat(JoursFeriesApi.lister(kine, jourA, jourB)).extracting(n -> n.path("libelle").asText()).containsExactly(libA);

        // agenda de B : bandeau du jour de B (témoin positif), aucun bandeau pour le jour de A, même semaine
        AgendaFeriePage agenda = new AgendaFeriePage(driver);
        agenda.ouvrirUrl("/agenda");
        agenda.attendreCharge();
        agenda.allerAuJour(jourB);
        agenda.attendreBandeau(jourB);
        assertThat(agenda.bandeau(jourB)).contains(libB);
        assertThat(agenda.bandeauAffiche(jourA)).as("le férié de A ne marque pas l'agenda de B").isFalse();
        assertThat(driver.getPageSource()).doesNotContain(libA);
        assertThat(b.get("/api/v1/cabinet/jours-feries?from=" + jourA + "&to=" + jourB).corps()).doesNotContain(libA);
    }

    @Test
    @DisplayName("S3b-2 critère 7 : une série du cabinet B aux mêmes dates que le férié de A ne saute rien (10 séances, le mercredi inclus) ; celle de A le saute")
    void critere7_serie_du_cabinet_b_ne_saute_pas_les_feries_de_a() {
        LocalDate lundi = AgendaApi.lundiDans(31);
        LocalDate ferie = lundi.plusDays(2);
        JoursFeriesApi.creerOk(kine, ferie, JoursFeriesApi.libelleUnique());
        Patient pA = patientUnique();
        ApiClient b = Fixtures.kineB();
        String nomB = Fixtures.nomUnique();
        UUID patientB = UUID.fromString(Fixtures.creerPatient(b, nomB, "Seance").path("id").asText());
        try {
            Map<String, Object> corpsA = AgendaApi.serie(pA.id(), 10, LMV, LocalTime.of(20, 0), 30, lundi);
            Map<String, Object> corpsB = AgendaApi.serie(patientB, 10, LMV, LocalTime.of(20, 0), 30, lundi);

            ApiClient.Reponse simB = b.ecrire("POST", "/api/v1/series/simulation", corpsB);
            assertThat(simB.statut()).isEqualTo(200);
            assertThat(simB.json().path("joursFeriesSautes")).as("B ne saute rien").isEmpty();
            assertThat(simB.json().path("occurrences")).hasSize(10);
            ApiClient.Reponse creeB = b.ecrire("POST", "/api/v1/series", corpsB);
            assertThat(creeB.statut()).isEqualTo(201);
            assertThat(creeB.json().path("rendezVous")).hasSize(10);
            assertThat(creeB.json().path("joursFeriesSautes")).isEmpty();
            // le deuxième rendez-vous de B tombe bien le mercredi qui est férié chez A
            assertThat(jourLocal(creeB.json().path("rendezVous").get(1))).isEqualTo(ferie);

            ApiClient.Reponse simA = kine.ecrire("POST", "/api/v1/series/simulation", corpsA);
            assertThat(simA.statut()).isEqualTo(200);
            assertThat(simA.json().path("joursFeriesSautes")).hasSize(1);
            assertThat(simA.json().path("joursFeriesSautes").get(0).path("jour").asText()).isEqualTo(ferie.toString());
            ApiClient.Reponse creeA = kine.ecrire("POST", "/api/v1/series", corpsA);
            assertThat(creeA.statut()).isEqualTo(201);
            assertThat(creeA.json().path("rendezVous")).hasSize(10);
            assertThat(rendezVous(pA.id()).stream().map(AgendaE2EBase::jourLocal).toList()).doesNotContain(ferie);
        } finally {
            AgendaApi.annulerTout(b, patientB);
        }
    }
}
