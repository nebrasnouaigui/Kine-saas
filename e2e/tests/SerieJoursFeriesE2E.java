package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.AgendaFeriePage;
import pages.SerieDialogPage;
import pages.ShellPage;
import support.AgendaApi;
import support.AgendaE2EBase;
import support.ApiClient;
import support.Db;
import support.JoursFeriesApi;
import support.JoursFeriesE2EBase;

/**
 * S3b-2 : une série saute les jours fériés du cabinet (le nombre de séances est conservé, la série se termine plus tard). Dates relatives à
 * l'horloge (semaines 10 à 19 à partir d'aujourd'hui, une semaine de départ distincte par test), séries à 20h00 (créneau que la démo n'occupe pas).
 */
class SerieJoursFeriesE2E extends JoursFeriesE2EBase {

    private static final List<DayOfWeek> LMV = List.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY);
    private static final LocalTime HEURE = LocalTime.of(20, 0);

    /** Les n premières dates lun/mer/ven à partir de {@code debut}, SANS celles des fériés donnés (ce que doit produire la série). */
    private List<LocalDate> attendues(LocalDate debut, int n, LocalDate... feries) {
        List<LocalDate> sautes = List.of(feries);
        List<LocalDate> res = new ArrayList<>();
        for (LocalDate d = debut; res.size() < n; d = d.plusDays(1)) {
            if (lunMerVen().contains(d.getDayOfWeek()) && !sautes.contains(d)) res.add(d);
        }
        return res;
    }

    private List<LocalDate> jours(List<JsonNode> rdvs) {
        return rdvs.stream().map(AgendaE2EBase::jourLocal).toList();
    }

    private static List<LocalDate> joursDeOccurrences(JsonNode occurrences) {
        List<LocalDate> res = new ArrayList<>();
        occurrences.forEach(o -> res.add(Instant.parse(o.path("debut").asText()).atZone(TUNIS).toLocalDate()));
        return res;
    }

    private ApiClient.Reponse simuler(ApiClient api, Map<String, Object> corps) {
        return api.ecrire("POST", "/api/v1/series/simulation", corps);
    }

    private ApiClient.Reponse creer(ApiClient api, Map<String, Object> corps) {
        return api.ecrire("POST", "/api/v1/series", corps);
    }

    // ------------------------------------------------------------------ critères 1 et 11 (écran)

    @Test
    @DisplayName("S3b-2 critères 1 et 11 (écran) : la secrétaire simule une série lun/mer/ven de 10 séances avec un férié : le férié est listé à part avec son libellé, 10 séances annoncées ; créée : 10 séances, aucune le férié, fin décalée")
    void critere1_et_11_la_serie_saute_le_ferie() {
        Patient p = patientUnique();
        LocalDate lundi = AgendaApi.lundiDans(10);
        LocalDate ferie = lundi.plusDays(2);
        String libelle = JoursFeriesApi.libelleUnique();
        JoursFeriesApi.creerOk(kine, ferie, libelle);
        List<LocalDate> sansFerie = attendues(lundi, 10);
        List<LocalDate> attendues = attendues(lundi, 10, ferie);
        assertThat(attendues).doesNotContain(ferie).hasSize(10);
        assertThat(attendues.get(9)).as("la série finit plus tard qu'en l'absence de férié").isAfter(sansFerie.get(9));

        secretaireConnectee();
        var agenda = new ShellPage(driver).ouvrirAgenda();
        SerieDialogPage d = agenda.nouvelleSerie();
        assertThat(d.caseSauterFeriesCochee()).as("case cochée par défaut").isTrue();
        d.choisirPatient(p.nom(), p.id());
        d.nombre(10).jours(LMV).heure(HEURE).duree(30).dateDebut(lundi);
        d.verifier();
        d.attendreSimulation();
        assertThat(d.nombreOccurrences()).as("10 séances malgré le férié").isEqualTo(10);
        assertThat(d.resume()).contains("10");
        assertThat(d.feriesSautesAffiches()).isTrue();
        assertThat(d.nombreFeriesSautes()).isEqualTo(1);
        assertThat(d.ferieSauteAffiche(ferie)).isTrue();
        assertThat(d.ferieSaute(ferie)).contains(libelle);
        assertThat(d.aucunConflitAffiche()).as("un férié n'est pas un conflit").isTrue();
        assertThat(d.compteurConflitsAffiche()).isFalse();
        assertThat(d.boutonCreerPresent()).isTrue();
        assertThat(rendezVous(p.id())).as("rien n'est créé avant « Créer »").isEmpty();

        d.creer();
        d.attendreFerme();
        agenda.attendreCharge();
        assertThat(agenda.message()).contains("10");

        List<JsonNode> rdvs = rendezVous(p.id());
        assertThat(rdvs).hasSize(10);
        assertThat(rdvs).allMatch(n -> n.path("statut").asText().equals("PLANIFIE"));
        assertThat(jours(rdvs)).containsExactlyElementsOf(attendues).doesNotContain(ferie);
        assertThat(rdvs.stream().map(AgendaE2EBase::jourLocal).toList().get(9)).isAfter(sansFerie.get(9));
        String serieId = rdvs.get(0).path("serieId").asText();
        assertThat(Db.nombreDeLaSerie(serieId)).as("serie_seances.nombre = nombre demandé").isEqualTo(10);
        assertThat(Db.compterRendezVousDeLaSerie(serieId)).isEqualTo(10);
        // vue semaine du férié : aucune séance ce mercredi
        agenda.allerAuJour(ferie);
        List<String> ids = rdvs.stream().map(n -> n.path("id").asText()).toList();
        assertThat(agenda.idsDuJour(ferie)).as("aucune séance de la série ce mercredi").doesNotContainAnyElementsOf(ids);
        assertThat(agenda.idsDuJour(ferie.plusDays(2))).as("le vendredi suivant garde sa séance").containsAnyElementsOf(ids);
    }

    // ------------------------------------------------------------------ critère 1 (API) et audit

    @Test
    @DisplayName("S3b-2 critère 1 (API) : simulation et création donnent les mêmes 10 dates et le même joursFeriesSautes ; champ sauterJoursFeries absent = vrai ; le journal de la série ne contient ni date ni libellé du férié")
    void critere1_api_simulation_et_creation_concordent() {
        Patient p = patientUnique();
        LocalDate lundi = AgendaApi.lundiDans(11);
        LocalDate ferie = lundi.plusDays(2);
        String libelle = JoursFeriesApi.libelleUnique();
        JoursFeriesApi.creerOk(kine, ferie, libelle);
        Map<String, Object> corps = AgendaApi.serie(p.id(), 10, LMV, HEURE, 30, lundi);

        ApiClient.Reponse sim = simuler(secretaireApi, corps);
        assertThat(sim.statut()).isEqualTo(200);
        assertThat(sim.json().path("occurrences")).hasSize(10);
        assertThat(sim.json().path("nombreConflits").asInt()).isZero();
        assertThat(sim.json().path("joursFeriesSautes")).hasSize(1);
        assertThat(sim.json().path("joursFeriesSautes").get(0).path("jour").asText()).isEqualTo(ferie.toString());
        assertThat(sim.json().path("joursFeriesSautes").get(0).path("libelle").asText()).isEqualTo(libelle);
        assertThat(joursDeOccurrences(sim.json().path("occurrences"))).containsExactlyElementsOf(attendues(lundi, 10, ferie));
        assertThat(rendezVous(p.id())).as("la simulation n'écrit rien").isEmpty();

        ApiClient.Reponse cree = creer(secretaireApi, corps);
        assertThat(cree.statut()).isEqualTo(201);
        assertThat(cree.json().path("rendezVous")).hasSize(10);
        assertThat(cree.json().path("joursFeriesSautes")).hasSize(1);
        assertThat(cree.json().path("joursFeriesSautes").get(0).path("jour").asText()).isEqualTo(ferie.toString());
        assertThat(cree.json().path("datesSautees")).as("datesSautees = conflits seulement").isEmpty();
        List<LocalDate> creees = new ArrayList<>();
        cree.json().path("rendezVous").forEach(n -> creees.add(jourLocal(n)));
        assertThat(creees).containsExactlyElementsOf(joursDeOccurrences(sim.json().path("occurrences")));
        assertThat(Db.nombreDeLaSerie(cree.json().path("serieId").asText())).isEqualTo(10);

        // journal : un nombre de fériés sautés (entier), jamais la date ni le libellé
        String audit = Db.auditsAction(cabinetA, "CREATE_SERIE").get(0);
        assertThat(audit).contains("joursFeriesSautes").doesNotContain(libelle).doesNotContain(ferie.toString());
    }

    // ------------------------------------------------------------------ critère 2

    @Test
    @DisplayName("S3b-2 critère 2 : un rendez-vous déjà posé le jour férié ne gêne pas : la série est créée en REFUSER, sans erreur")
    void critere2_un_rendez_vous_le_jour_ferie_n_est_pas_un_conflit() {
        Patient occupant = patientUnique();
        Patient p = patientUnique();
        LocalDate lundi = AgendaApi.lundiDans(12);
        LocalDate ferie = lundi.plusDays(2);
        // rendez-vous isolé POSÉ le jour férié (série de 1 avec la case décochée), à la même heure que la série
        Map<String, Object> pose = AgendaApi.serie(occupant.id(), 1, List.of(DayOfWeek.WEDNESDAY), HEURE, 30, ferie);
        pose.put("sauterJoursFeries", false);
        assertThat(creer(kine, pose).statut()).isEqualTo(201);
        JoursFeriesApi.creerOk(kine, ferie, JoursFeriesApi.libelleUnique());

        ApiClient.Reponse r = creer(kine, AgendaApi.serie(p.id(), 10, LMV, HEURE, 30, lundi));
        assertThat(r.statut()).as("REFUSER par défaut : le férié n'est pas un conflit").isEqualTo(201);
        assertThat(r.json().path("rendezVous")).hasSize(10);
        assertThat(rendezVous(p.id()).stream().map(AgendaE2EBase::jourLocal).toList()).doesNotContain(ferie);
        assertThat(rendezVous(occupant.id())).hasSize(1);
    }

    // ------------------------------------------------------------------ critère 3 (cas d'erreur)

    @Test
    @DisplayName("S3b-2 critère 3 (erreur) : un conflit le vendredi en plus du férié : REFUSER = 409 CRENEAU_OCCUPE avec le seul vendredi et rien d'écrit ; SAUTER = 9 séances, datesSautees = [vendredi], joursFeriesSautes = [férié]")
    void critere3_ferie_et_conflit() {
        Patient occupant = patientUnique();
        Patient p = patientUnique();
        LocalDate lundi = AgendaApi.lundiDans(13);
        LocalDate ferie = lundi.plusDays(2);
        LocalDate vendredi = lundi.plusDays(4);
        assertThat(creer(kine, AgendaApi.serie(occupant.id(), 1, List.of(DayOfWeek.FRIDAY), HEURE, 30, vendredi)).statut()).isEqualTo(201);
        String libelle = JoursFeriesApi.libelleUnique();
        JoursFeriesApi.creerOk(kine, ferie, libelle);
        Map<String, Object> corps = AgendaApi.serie(p.id(), 10, LMV, HEURE, 30, lundi);

        ApiClient.Reponse refus = creer(secretaireApi, corps);
        assertThat(refus.statut()).isEqualTo(409);
        assertThat(refus.code()).isEqualTo("CRENEAU_OCCUPE");
        JsonNode conflits = refus.json().path("conflits");
        assertThat(conflits).as("seul le vendredi est un conflit, pas le férié").hasSize(1);
        assertThat(jourLocal(conflits.get(0))).isEqualTo(vendredi);
        assertThat(rendezVous(p.id())).as("rien d'écrit").isEmpty();

        Map<String, Object> sauter = AgendaApi.serie(p.id(), 10, LMV, HEURE, 30, lundi);
        sauter.put("surConflit", "SAUTER");
        ApiClient.Reponse ok = creer(secretaireApi, sauter);
        assertThat(ok.statut()).isEqualTo(201);
        assertThat(ok.json().path("rendezVous")).as("10 occurrences moins le vendredi en conflit").hasSize(9);
        assertThat(ok.json().path("datesSautees")).hasSize(1);
        assertThat(jourLocal(ok.json().path("datesSautees").get(0))).isEqualTo(vendredi);
        assertThat(ok.json().path("joursFeriesSautes")).hasSize(1);
        assertThat(ok.json().path("joursFeriesSautes").get(0).path("jour").asText()).isEqualTo(ferie.toString());
    }

    // ------------------------------------------------------------------ critères 4, 8 (écran) et S3b-3

    @Test
    @DisplayName("S3b-2 critères 4 et 8 : case « Sauter les jours fériés » décochée, un rendez-vous isolé est posé le jour férié (pas de liste de fériés sautés) ; l'agenda affiche « 1 séance planifiée ce jour » et la séance reste actionnable")
    void critere4_et_8_case_decochee_rendez_vous_pose_le_jour_ferie() {
        Patient p = patientUnique();
        LocalDate ferie = JoursFeriesApi.mercrediDans(14);
        String libelle = JoursFeriesApi.libelleUnique();
        JoursFeriesApi.creerOk(kine, ferie, libelle);

        secretaireConnectee();
        AgendaFeriePage agenda = new AgendaFeriePage(driver);
        new ShellPage(driver).ouvrirAgenda();
        SerieDialogPage d = agenda.nouvelleSerie();
        d.choisirPatient(p.nom(), p.id());
        d.nombre(1).jours(List.of(DayOfWeek.WEDNESDAY)).heure(HEURE).duree(30).dateDebut(ferie);
        d.decocherSauterFeries();
        d.verifier();
        d.attendreSimulation();
        assertThat(d.nombreOccurrences()).isEqualTo(1);
        assertThat(d.feriesSautesAffiches()).as("case décochée : aucun férié sauté").isFalse();
        d.creer();
        d.attendreFerme();
        agenda.attendreCharge();

        List<JsonNode> rdvs = rendezVous(p.id());
        assertThat(rdvs).hasSize(1);
        assertThat(jours(rdvs)).containsExactly(ferie);

        // l'agenda : bandeau avec le nombre de séances, la séance reste affichée et actionnable
        agenda.allerAuJour(ferie);
        agenda.attendreBandeau(ferie);
        assertThat(agenda.bandeau(ferie)).contains("Férié : " + libelle);
        assertThat(agenda.seances(ferie)).isEqualTo("1 séance planifiée ce jour");
        String id = rdvs.get(0).path("id").asText();
        agenda.attendreCarte(id);
        assertThat(agenda.actionPresente("EFFECTUE", id)).isTrue();
        agenda.changerStatut("EFFECTUE", id);
        agenda.attendreStatut(id, "EFFECTUE");
        assertThat(rendezVous(p.id()).get(0).path("statut").asText()).isEqualTo("EFFECTUE");
    }

    @Test
    @DisplayName("S3b-2 critères 4 (champ absent) et 8 : rendez-vous isolé un jour férié : décalé au mercredi suivant par défaut, posé le jour même avec sauterJoursFeries = false")
    void critere8_rendez_vous_isole_sur_un_ferie_api() {
        Patient p = patientUnique();
        Patient q = patientUnique();
        LocalDate ferie = JoursFeriesApi.mercrediDans(15);
        String libelle = JoursFeriesApi.libelleUnique();
        JoursFeriesApi.creerOk(kine, ferie, libelle);

        ApiClient.Reponse defaut = creer(kine, AgendaApi.serie(p.id(), 1, List.of(DayOfWeek.WEDNESDAY), HEURE, 30, ferie));
        assertThat(defaut.statut()).isEqualTo(201);
        assertThat(jourLocal(defaut.json().path("rendezVous").get(0))).isEqualTo(ferie.plusDays(7));
        assertThat(defaut.json().path("joursFeriesSautes")).hasSize(1);

        Map<String, Object> pas = AgendaApi.serie(q.id(), 1, List.of(DayOfWeek.WEDNESDAY), HEURE, 30, ferie);
        pas.put("sauterJoursFeries", false);
        ApiClient.Reponse pose = creer(kine, pas);
        assertThat(pose.statut()).isEqualTo(201);
        assertThat(jourLocal(pose.json().path("rendezVous").get(0))).isEqualTo(ferie);
        assertThat(pose.json().path("joursFeriesSautes")).isEmpty();
    }

    // ------------------------------------------------------------------ critère 5

    @Test
    @DisplayName("S3b-2 critère 5 : un férié un jour non demandé (mardi), avant la date de début ou après la dernière séance n'est pas listé et la série est identique à celle d'un cabinet sans férié")
    void critere5_les_feries_hors_serie_ne_sont_pas_listes() {
        Patient p = patientUnique();
        LocalDate lundi = AgendaApi.lundiDans(16);
        LocalDate mardi = lundi.plusDays(1);
        LocalDate avant = lundi.minusDays(5); // mercredi précédent
        LocalDate apres = lundi.plusDays(7 * 6 + 2); // mercredi bien après la 10e séance
        String libelle = JoursFeriesApi.libelleUnique();
        JoursFeriesApi.creerOk(kine, mardi, libelle);
        JoursFeriesApi.creerOk(kine, avant, libelle + "-av");
        JoursFeriesApi.creerOk(kine, apres, libelle + "-ap");

        ApiClient.Reponse sim = simuler(kine, AgendaApi.serie(p.id(), 10, LMV, HEURE, 30, lundi));
        assertThat(sim.statut()).isEqualTo(200);
        assertThat(sim.json().path("joursFeriesSautes")).isEmpty();
        assertThat(joursDeOccurrences(sim.json().path("occurrences"))).containsExactlyElementsOf(attendues(lundi, 10));
        assertThat(sim.json().path("nombreConflits").asInt()).isZero();
    }

    // ------------------------------------------------------------------ critère 6 (non-régression)

    @Test
    @DisplayName("S3b-2 critère 6 : cabinet sans férié : la série lun/mer/ven de 10 séances est identique à S3 (écran : aucune liste de fériés ; API : joursFeriesSautes vide)")
    void critere6_non_regression_sans_ferie() {
        Patient p = patientUnique();
        Patient q = patientUnique();
        LocalDate lundi = AgendaApi.lundiDans(17);
        assertThat(JoursFeriesApi.lister(kine, lundi.minusDays(30), lundi.plusDays(120))).isEmpty();

        secretaireConnectee();
        var agenda = new ShellPage(driver).ouvrirAgenda();
        SerieDialogPage d = agenda.nouvelleSerie();
        assertThat(d.caseSauterFeriesCochee()).isTrue();
        d.choisirPatient(p.nom(), p.id());
        d.nombre(10).jours(LMV).heure(HEURE).duree(30).dateDebut(lundi);
        d.verifier();
        d.attendreSimulation();
        assertThat(d.nombreOccurrences()).isEqualTo(10);
        assertThat(d.feriesSautesAffiches()).isFalse();
        assertThat(d.aucunConflitAffiche()).isTrue();
        d.creer();
        d.attendreFerme();
        agenda.attendreCharge();
        assertThat(jours(rendezVous(p.id()))).containsExactlyElementsOf(attendues(lundi, 10));

        Map<String, Object> corps = AgendaApi.serie(q.id(), 10, LMV, HEURE.plusMinutes(30), 30, lundi);
        ApiClient.Reponse sim = simuler(kine, corps);
        assertThat(sim.json().path("joursFeriesSautes").isArray()).isTrue();
        assertThat(sim.json().path("joursFeriesSautes")).isEmpty();
        ApiClient.Reponse cree = creer(kine, corps);
        assertThat(cree.statut()).isEqualTo(201);
        assertThat(cree.json().path("joursFeriesSautes").isArray()).isTrue();
        assertThat(cree.json().path("joursFeriesSautes")).isEmpty();
        assertThat(jours(rendezVous(q.id()))).containsExactlyElementsOf(attendues(lundi, 10));
    }

    // ------------------------------------------------------------------ critère 9 (cas d'erreur)

    @Test
    @DisplayName("S3b-2 critère 9 (erreur) : tous les mercredis fériés sur plus de 400 jours : 400 TROP_DE_JOURS_FERIES sans création (API et message à l'écran) ; case décochée : possible")
    void critere9_trop_de_jours_feries() {
        Patient p = patientUnique();
        LocalDate debut = JoursFeriesApi.mercrediDans(18);
        // un mercredi sur deux est déjà de trop : on pose tous les mercredis de l'horizon (400 jours) et plus
        for (LocalDate d = debut; !d.isAfter(debut.plusDays(420)); d = d.plusDays(7)) JoursFeriesApi.creerOk(kine, d, JoursFeriesApi.libelleUnique());
        Map<String, Object> corps = AgendaApi.serie(p.id(), 3, List.of(DayOfWeek.WEDNESDAY), HEURE, 30, debut);

        ApiClient.Reponse sim = simuler(kine, corps);
        assertThat(sim.statut()).isEqualTo(400);
        assertThat(sim.code()).isEqualTo("VALIDATION_ERROR");
        assertThat(sim.corps()).contains("TROP_DE_JOURS_FERIES").contains("joursSemaine");
        ApiClient.Reponse cree = creer(kine, corps);
        assertThat(cree.statut()).isEqualTo(400);
        assertThat(cree.corps()).contains("TROP_DE_JOURS_FERIES");
        assertThat(rendezVous(p.id())).as("rien d'écrit").isEmpty();

        // écran : message d'erreur, aucune création
        kineConnecte();
        var agenda = new ShellPage(driver).ouvrirAgenda();
        SerieDialogPage d = agenda.nouvelleSerie();
        d.choisirPatient(p.nom(), p.id());
        d.nombre(3).jours(List.of(DayOfWeek.WEDNESDAY)).heure(HEURE).duree(30).dateDebut(debut);
        d.verifier();
        attente().until(x -> d.erreurAffichee());
        assertThat(d.erreur()).contains("Trop de jours fériés");
        assertThat(rendezVous(p.id())).isEmpty();

        // case décochée : les fériés sont ignorés, la simulation passe
        Map<String, Object> sans = AgendaApi.serie(p.id(), 3, List.of(DayOfWeek.WEDNESDAY), HEURE, 30, debut);
        sans.put("sauterJoursFeries", false);
        ApiClient.Reponse ok = simuler(kine, sans);
        assertThat(ok.statut()).isEqualTo(200);
        assertThat(ok.json().path("occurrences")).hasSize(3);
    }

    // ------------------------------------------------------------------ critère 10

    @Test
    @DisplayName("S3b-2 critère 10 : ajouter ou supprimer un férié après la création d'une série ne modifie ni la série ni ses rendez-vous (dates, versions, statuts, aucun UPDATE_RDV)")
    void critere10_aucun_effet_retroactif() {
        Patient p = patientUnique();
        LocalDate lundi = AgendaApi.lundiDans(19);
        LocalDate mercredi = lundi.plusDays(2);
        ApiClient.Reponse cree = creer(kine, AgendaApi.serie(p.id(), 10, LMV, HEURE, 30, lundi));
        assertThat(cree.statut()).isEqualTo(201);
        String serieId = cree.json().path("serieId").asText();
        List<String> avant = rendezVous(p.id()).stream().map(n -> n.path("id").asText() + n.path("debut").asText() + n.path("statut").asText() + n.path("version").asLong()).toList();
        long auditAvant = Db.compterAuditAction(cabinetA, "UPDATE_RDV");
        assertThat(jours(rendezVous(p.id()))).contains(mercredi);

        JsonNode ferie = JoursFeriesApi.creerOk(kine, mercredi, JoursFeriesApi.libelleUnique());
        assertThat(rendezVous(p.id()).stream().map(n -> n.path("id").asText() + n.path("debut").asText() + n.path("statut").asText() + n.path("version").asLong()).toList())
                .containsExactlyElementsOf(avant);
        assertThat(Db.compterRendezVousDeLaSerie(serieId)).isEqualTo(10);
        assertThat(Db.nombreDeLaSerie(serieId)).isEqualTo(10);
        assertThat(JoursFeriesApi.supprimer(kine, ferie.path("id").asText()).statut()).isEqualTo(204);
        assertThat(rendezVous(p.id()).stream().map(n -> n.path("id").asText() + n.path("debut").asText() + n.path("statut").asText() + n.path("version").asLong()).toList())
                .containsExactlyElementsOf(avant);
        assertThat(Db.compterAuditAction(cabinetA, "UPDATE_RDV")).isEqualTo(auditAvant);
    }
}
