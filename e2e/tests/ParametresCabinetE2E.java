package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.chrome.ChromeDriver;
import pages.AgendaPage;
import pages.ParametresPage;
import pages.SerieDialogPage;
import pages.ShellPage;
import support.AgendaApi;
import support.AgendaE2EBase;
import support.ApiClient;
import support.Fixtures;

/**
 * S3 critères 11 et 12 (durée par défaut du cabinet), permissions du paramétrage (KINE seulement) et affichage au fuseau du cabinet
 * (Africa/Tunis) quel que soit le fuseau du navigateur.
 */
class ParametresCabinetE2E extends AgendaE2EBase {

    /** Durée de chaque rendez-vous des patients de démonstration SA1, SA2, SA3 (30, 45 et 20 min) : instantané avant/après. */
    private Map<String, Integer> dureesDemo() {
        LocalDate auj = AgendaApi.aujourdhui();
        Map<String, Integer> m = new TreeMap<>();
        for (String code : List.of("P01", "P04", "P05")) {
            for (JsonNode n : AgendaApi.rendezVousDuPatient(kine, Fixtures.idDemo(code), auj.minusDays(120), auj.plusDays(120))) {
                m.put(n.path("id").asText(), n.path("dureeMinutes").asInt());
            }
        }
        return m;
    }

    @Test
    @DisplayName("Critères 11 et 12 : le kiné règle la durée par défaut à 20 min ; les séries existantes ne changent pas ; une nouvelle série sans durée dure 20 min")
    void critere11_et_12_duree_par_defaut_20_les_series_existantes_ne_changent_pas() {
        Patient existant = patientUnique();
        AgendaApi.creerSerie(kine, AgendaApi.serie(existant.id(), 4, List.of(DayOfWeek.TUESDAY), LocalTime.of(19, 0), 45, AgendaApi.lundiDans(2).plusDays(1)));
        Map<String, Integer> avant = dureesDemo();
        assertThat(avant.values()).contains(30, 45, 20).as("la démo contient des séries de 30, 45 et 20 min");
        List<JsonNode> serieAvant = rendezVous(existant.id());

        ShellPage kineShell = kineConnecte();
        ParametresPage parametres = kineShell.ouvrirParametres();
        assertThat(parametres.duree()).isEqualTo("30");
        assertThat(parametres.aideDuree()).containsIgnoringCase("ne modifie pas les séries");
        parametres.saisirDuree(20).enregistrer().attendreEnregistre();
        assertThat(AgendaApi.dureeParDefaut(kine)).isEqualTo(20);

        // rien n'a bougé dans l'existant
        assertThat(dureesDemo()).isEqualTo(avant);
        assertThat(rendezVous(existant.id())).extracting(n -> n.path("dureeMinutes").asInt()).containsOnly(45).hasSize(4);
        assertThat(rendezVous(existant.id())).extracting(n -> n.path("debut").asText())
                .isEqualTo(serieAvant.stream().map(n -> n.path("debut").asText()).toList());
        // et la série existante s'affiche toujours à 45 min dans l'agenda
        AgendaPage agendaKine = kineShell.ouvrirAgenda().allerAuJour(jourLocal(serieAvant.get(0)));
        String idExistant = serieAvant.get(0).path("id").asText();
        agendaKine.attendreCarte(idExistant);
        assertThat(agendaKine.dureeMinutes(idExistant)).isEqualTo("45");
        kineShell.deconnecter();

        // la secrétaire : la durée préremplie devient 20 ; sans la modifier, les rendez-vous créés durent 20 min
        Patient nouveau = patientUnique();
        LocalDate lundi = AgendaApi.lundiDans(3);
        new pages.ConnexionPage(driver).seConnecter(support.Config.SECRETAIRE_A, support.Config.MDP_DEMO);
        SerieDialogPage d = new ShellPage(driver).ouvrirAgenda().nouvelleSerie();
        assertThat(d.dureeAffichee()).isEqualTo("20");
        assertThat(d.aideDuree()).contains("20");
        d.choisirPatient(nouveau.nom(), nouveau.id());
        d.nombre(3).jours(List.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)).heure(LocalTime.of(18, 0)).dateDebut(lundi);
        d.verifier();
        d.attendreSimulation();
        assertThat(d.resume()).contains("20");
        d.creer();
        d.attendreFerme();
        assertThat(rendezVous(nouveau.id())).hasSize(3).allSatisfy(n -> assertThat(n.path("dureeMinutes").asInt()).isEqualTo(20));
        assertThat(dureesDemo()).as("toujours inchangé après la création").isEqualTo(avant);
    }

    @Test
    @DisplayName("Paramètres, cas d'erreur : une durée par défaut hors bornes est refusée (écran et API) et la valeur reste inchangée")
    void parametres_duree_hors_bornes_refusee() {
        ParametresPage parametres = kineConnecte().ouvrirParametres();
        parametres.saisirDuree(481).enregistrer();
        assertThat(parametres.erreurDureeAffichee()).isTrue();
        parametres.saisirDuree(0).enregistrer();
        assertThat(parametres.erreurDureeAffichee()).isTrue();
        assertThat(AgendaApi.dureeParDefaut(kine)).isEqualTo(30);
        for (int invalide : new int[] {0, 4, 481, -10}) {
            assertThat(kine.ecrire("PATCH", "/api/v1/cabinet/parametres", Map.of("dureeSeanceDefautMinutes", invalide)).statut())
                    .as("durée " + invalide).isEqualTo(400);
        }
        assertThat(AgendaApi.dureeParDefaut(kine)).isEqualTo(30);
    }

    @Test
    @DisplayName("Permissions : la secrétaire ne voit pas le menu Paramètres, est renvoyée par l'URL directe et reçoit 403 sur la modification (lecture permise)")
    void permissions_la_secretaire_ne_peut_pas_modifier_les_parametres() {
        ShellPage secretaire = secretaireConnectee();
        assertThat(secretaire.menuAgendaPresent()).isTrue();
        assertThat(secretaire.menuParametresPresent()).isFalse();
        secretaire.ouvrirUrl("/parametres");
        new pages.AccesRefusePage(driver).attendreAffichee(); // S-UI-3a U3a.7 : page « Accès réservé », plus de renvoi silencieux à l'agenda
        assertThat(driver.findElements(org.openqa.selenium.By.cssSelector("[data-testid='parametres-duree']"))).isEmpty();

        assertThat(secretaireApi.get("/api/v1/cabinet/parametres").statut()).isEqualTo(200);
        ApiClient.Reponse r = secretaireApi.ecrire("PATCH", "/api/v1/cabinet/parametres", Map.of("dureeSeanceDefautMinutes", 20));
        assertThat(r.statut()).isEqualTo(403);
        assertThat(r.code()).isEqualTo("ACCES_REFUSE");
        assertThat(AgendaApi.dureeParDefaut(kine)).as("valeur inchangée").isEqualTo(30);
        // la secrétaire garde le droit d'écrire dans l'agenda
        assertThat(secretaire.menuAgendaPresent()).isTrue();
        assertThat(new ShellPage(driver).ouvrirAgenda().boutonNouvelleSeriePresent()).isTrue();

        // le kiné, lui, voit le menu
        secretaire.deconnecter();
        assertThat(kineConnecte().menuParametresPresent()).isTrue();
    }

    @Test
    @DisplayName("Fuseau : l'agenda et la création de série utilisent l'heure de Tunis même si le navigateur est à Hawaï (UTC-10)")
    void fuseau_du_cabinet_independant_du_fuseau_du_navigateur() {
        ((ChromeDriver) driver).executeCdpCommand("Emulation.setTimezoneOverride", Map.of("timezoneId", "Pacific/Honolulu"));
        assertThat(((org.openqa.selenium.JavascriptExecutor) driver).executeScript("return Intl.DateTimeFormat().resolvedOptions().timeZone"))
                .as("l'émulation de fuseau est active").isEqualTo("Pacific/Honolulu");

        JsonNode sa1 = prochainPlanifie(secretaireApi, "P01");
        assertThat(sa1.path("debut").asText()).as("09h00 à Tunis = 08h00 UTC").contains("T08:00");
        String id = sa1.path("id").asText();
        Patient p = patientUnique();
        LocalDate mardi = AgendaApi.lundiDans(4).plusDays(1);

        ShellPage kineShell = kineConnecte();
        assertThat(kineShell.ouvrirParametres().fuseau()).isEqualTo("Africa/Tunis");
        AgendaPage agenda = kineShell.ouvrirAgenda().allerAuJour(jourLocal(sa1));
        agenda.attendreCarte(id);
        assertThat(agenda.heure(id)).as("heure de Tunis, pas celle du navigateur").isEqualTo("09:00");
        assertThat(agenda.idsDuJour(jourLocal(sa1))).contains(id);

        // création : 19h00 saisie = 19h00 à Tunis (18h00 UTC), pas 19h00 à Hawaï
        SerieDialogPage d = agenda.nouvelleSerie();
        d.choisirPatient(p.nom(), p.id());
        d.nombre(1).jours(List.of(DayOfWeek.TUESDAY)).heure(LocalTime.of(19, 0)).duree(30).dateDebut(mardi);
        d.verifier();
        d.attendreSimulation();
        d.creer();
        d.attendreFerme();
        List<JsonNode> creees = rendezVous(p.id());
        assertThat(creees).hasSize(1);
        assertThat(creees.get(0).path("debut").asText()).contains(mardi + "T18:00");
        assertThat(heureLocale(creees.get(0))).isEqualTo(LocalTime.of(19, 0));
        String idCree = creees.get(0).path("id").asText();
        agenda.allerAuJour(mardi);
        agenda.attendreCarte(idCree);
        assertThat(agenda.heure(idCree)).isEqualTo("19:00");
    }
}
