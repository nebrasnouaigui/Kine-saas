package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.AgendaFeriePage;
import pages.ShellPage;
import support.AgendaApi;
import support.ApiClient;
import support.JoursFeriesApi;
import support.JoursFeriesE2EBase;

/**
 * S3b-3 : l'agenda montre les jours fériés (bandeau « Férié : libellé » en texte, avec le nombre de séances planifiées ce jour-là) en vues
 * semaine et jour, pour le kiné comme pour la secrétaire. Rien n'est déplacé ni bloqué.
 */
class AgendaFerieE2E extends JoursFeriesE2EBase {

    /** Pose un rendez-vous isolé le jour férié (case « sauter » désactivée) ; retourne son identifiant. */
    private String poserSeance(Patient p, LocalDate jour, LocalTime heure) {
        Map<String, Object> corps = AgendaApi.serie(p.id(), 1, List.of(jour.getDayOfWeek()), heure, 30, jour);
        corps.put("sauterJoursFeries", false);
        ApiClient.Reponse r = kine.ecrire("POST", "/api/v1/series", corps);
        assertThat(r.statut()).isEqualTo(201);
        return r.json().path("rendezVous").get(0).path("id").asText();
    }

    /** Change le statut d'un rendez-vous de ce patient (version lue dans la liste du patient). */
    private void changerStatutApi(Patient p, String id, String statut) {
        JsonNode rdv = rendezVous(p.id()).stream().filter(n -> n.path("id").asText().equals(id)).findFirst().orElseThrow();
        ApiClient.Reponse r = kine.ecrire("PUT", "/api/v1/rendez-vous/" + id + "/statut", Map.of("statut", statut, "version", rdv.path("version").asLong()));
        assertThat(r.statut()).isEqualTo(200);
    }

    // ------------------------------------------------------------------ critères 1, 2 et 3 (vue semaine)

    @Test
    @DisplayName("S3b-3 critères 1, 2 et 3 : en vue semaine le jour férié porte « Férié : libellé » en texte avec « 2 séances planifiées ce jour » (ANNULE et ABSENT exclus), ses séances restent affichées et actionnables ; le jour voisin n'a pas de bandeau ; la navigation recharge les fériés")
    void critere1_2_3_bandeau_en_vue_semaine() {
        LocalDate ferie = JoursFeriesApi.mercrediDans(8);
        LocalDate suivant = ferie.plusDays(7);
        String libelle = JoursFeriesApi.libelleUnique();
        String libelleSuivant = JoursFeriesApi.libelleUnique();
        Patient p1 = patientUnique();
        Patient p2 = patientUnique();
        Patient p3 = patientUnique();
        Patient p4 = patientUnique();
        String planifie = poserSeance(p1, ferie, LocalTime.of(20, 0));
        String effectue = poserSeance(p2, ferie, LocalTime.of(20, 30));
        changerStatutApi(p2, effectue, "EFFECTUE");
        String annule = poserSeance(p3, ferie, LocalTime.of(21, 0));
        changerStatutApi(p3, annule, "ANNULE");
        String absent = poserSeance(p4, ferie, LocalTime.of(21, 30));
        changerStatutApi(p4, absent, "ABSENT");
        JoursFeriesApi.creerOk(kine, ferie, libelle);
        JoursFeriesApi.creerOk(kine, suivant, libelleSuivant);

        kineConnecte();
        AgendaFeriePage agenda = new AgendaFeriePage(driver);
        new ShellPage(driver).ouvrirAgenda();
        agenda.allerAuJour(ferie);
        agenda.attendreBandeau(ferie);

        // texte (pas seulement une couleur), nombre de séances actives, rôle et nom accessible
        assertThat(agenda.bandeau(ferie)).contains("Férié : " + libelle);
        assertThat(agenda.seancesAffichees(ferie)).isTrue();
        assertThat(agenda.seances(ferie)).isEqualTo("2 séances planifiées ce jour");
        assertThat(agenda.roleBandeau(ferie)).isEqualTo("note");
        assertThat(agenda.nomAccessibleJour(ferie)).isNotBlank();
        // le jour voisin (même requête de fériés, donc chargée) n'a pas de bandeau
        assertThat(agenda.bandeauAffiche(ferie.minusDays(1))).isFalse();
        assertThat(agenda.bandeauAffiche(ferie.plusDays(1))).isFalse();

        // rendez-vous : tous affichés (historique compris), actionnables, aucun déplacé
        agenda.attendreCarte(planifie);
        assertThat(agenda.idsDuJour(ferie)).contains(planifie, effectue, annule, absent);
        assertThat(agenda.actionPresente("EFFECTUE", planifie)).isTrue();
        assertThat(agenda.boutonDeplacerPresent(planifie)).isTrue();
        assertThat(agenda.statut(annule)).isEqualTo("ANNULE");
        assertThat(rendezVous(p1.id()).get(0).path("statut").asText()).isEqualTo("PLANIFIE");
        assertThat(jourLocal(rendezVous(p1.id()).get(0))).isEqualTo(ferie);

        // navigation : suivant charge les fériés de la nouvelle semaine ; précédent revient
        agenda.suivant();
        agenda.attendreBandeau(suivant);
        assertThat(agenda.bandeau(suivant)).contains("Férié : " + libelleSuivant);
        assertThat(agenda.seancesAffichees(suivant)).as("aucune séance ce jour-là : pas de compte").isFalse();
        assertThat(agenda.bandeauAffiche(ferie)).isFalse();
        agenda.precedent();
        agenda.attendreBandeau(ferie);
        assertThat(agenda.bandeau(ferie)).contains(libelle);
    }

    // ------------------------------------------------------------------ critère 1 (vue jour)

    @Test
    @DisplayName("S3b-3 critère 1 (vue jour) : le titre du jour d'aujourd'hui, s'il est férié, porte le bandeau « Férié : libellé » ; il disparaît à la suppression du férié")
    void critere1_bandeau_en_vue_jour_puis_suppression() {
        LocalDate aujourdhui = AgendaApi.aujourdhui();
        // témoin dans la MÊME semaine (lundi à dimanche) quel que soit le jour d'exécution : demain, sauf le dimanche (hier)
        LocalDate demain = aujourdhui.getDayOfWeek() == java.time.DayOfWeek.SUNDAY ? aujourdhui.minusDays(1) : aujourdhui.plusDays(1);
        String libelle = JoursFeriesApi.libelleUnique();
        String id = JoursFeriesApi.creerOk(kine, aujourdhui, libelle).path("id").asText();

        kineConnecte();
        AgendaFeriePage agenda = new AgendaFeriePage(driver);
        new ShellPage(driver).ouvrirAgenda();
        agenda.modeJour();
        agenda.aujourdhui();
        agenda.attendreBandeau(aujourdhui);
        assertThat(agenda.bandeau(aujourdhui)).contains("Férié : " + libelle);
        assertThat(agenda.jourAffiche(demain)).as("vue jour : un seul jour affiché").isFalse();

        // suppression du férié (API), puis rechargement : plus de bandeau ; un témoin (autre férié le lendemain) prouve que les fériés sont chargés
        JoursFeriesApi.creerOk(kine, demain, libelle + "-t");
        assertThat(JoursFeriesApi.supprimer(kine, id).statut()).isEqualTo(204);
        agenda.ouvrir();
        agenda.modeSemaine();
        agenda.attendreBandeau(demain);
        assertThat(agenda.bandeauAffiche(aujourdhui)).isFalse();
    }

    // ------------------------------------------------------------------ critère 5

    @Test
    @DisplayName("S3b-3 critère 5 : la secrétaire voit les bandeaux de l'agenda (lecture AGENDA_LIRE) avec le nombre de séances")
    void critere5_la_secretaire_voit_les_bandeaux() {
        LocalDate ferie = JoursFeriesApi.mercrediDans(9);
        String libelle = JoursFeriesApi.libelleUnique();
        Patient p = patientUnique();
        poserSeance(p, ferie, LocalTime.of(20, 0));
        JoursFeriesApi.creerOk(kine, ferie, libelle);

        secretaireConnectee();
        AgendaFeriePage agenda = new AgendaFeriePage(driver);
        new ShellPage(driver).ouvrirAgenda();
        agenda.allerAuJour(ferie);
        agenda.attendreBandeau(ferie);
        assertThat(agenda.bandeau(ferie)).contains("Férié : " + libelle);
        assertThat(agenda.seances(ferie)).isEqualTo("1 séance planifiée ce jour");
    }

    // ------------------------------------------------------------------ critère 6 (RTL)

    @Test
    @Disabled("L'arabe est désactivé (environment.arabeActif = false) : aucun bouton de bascule dans l'application servie. Test prêt à écrire avec le lot arabe ; couvert par le test de composant (S3b plan, test 21).")
    @DisplayName("S3b-3 critère 6 : agenda en arabe, dir=rtl, bandeau lisible, aucun débordement")
    void critere6_bandeau_rtl() {
        // volontairement vide : ignoré tant que l'arabe est masqué (comme S2 à S4)
    }
}
