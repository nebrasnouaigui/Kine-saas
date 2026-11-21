package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.AgendaPage;
import pages.DeplacerDialogPage;
import pages.DureeDialogPage;
import pages.PatientDetailPage;
import pages.SerieDialogPage;
import pages.ShellPage;
import support.AgendaApi;
import support.AgendaE2EBase;
import support.ApiClient;
import support.Config;
import support.Db;
import support.Fixtures;

/**
 * S3 (agenda avec série de séances, durée variable), critères 1 à 5, 8 à 16, en secrétaire du cabinet A. Les dates sont toujours calculées
 * à partir de l'horloge (AgendaApi) ; les créneaux de test sont à 13h00, 18h00 et après 19h00, que la démo n'occupe jamais (sauf le créneau
 * de 09h00 de la série SA1, utilisé exprès pour le critère 14). Chaque test annule ce qu'il a créé (AgendaE2EBase).
 */
class AgendaE2E extends AgendaE2EBase {

    private static final List<DayOfWeek> LMV = List.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY);

    // ------------------------------------------------------------------ critères 1 et 11

    @Test
    @DisplayName("Critères 1 et 11 : 10 séances lun/mer/ven créées depuis la fiche patient, aux bonnes dates, durée par défaut du cabinet (30 min) sans la saisir")
    void critere1_et_11_serie_de_10_aux_bonnes_dates_avec_la_duree_par_defaut() {
        Patient p = patientUnique();
        LocalDate lundi = AgendaApi.lundiDans(2);
        secretaireConnectee();

        SerieDialogPage dialogue = new PatientDetailPage(driver).ouvrir(p.id()).ouvrirNouvelleSerie();
        assertThat(dialogue.patientDejaChoisi()).isTrue();
        assertThat(dialogue.patientChoisi()).contains(p.nom());
        assertThat(dialogue.dureeAffichee()).as("durée préremplie avec la durée par défaut du cabinet").isEqualTo("30");
        assertThat(dialogue.aideDuree()).contains("30");

        dialogue.nombre(10).jours(LMV).heure(LocalTime.of(18, 0)).dateDebut(lundi); // la durée n'est PAS touchée
        dialogue.verifier();
        dialogue.attendreSimulation();
        assertThat(dialogue.nombreOccurrences()).isEqualTo(10);
        assertThat(dialogue.aucunConflitAffiche()).isTrue();
        assertThat(dialogue.resume()).contains("10").contains("30");
        assertThat(rendezVous(p.id())).as("la simulation n'écrit rien").isEmpty();

        dialogue.creer();
        dialogue.attendreFerme();
        AgendaPage agenda = new AgendaPage(driver).attendreCharge();
        assertThat(agenda.message()).contains("10");

        List<JsonNode> rdvs = rendezVous(p.id());
        assertThat(rdvs).hasSize(10);
        assertThat(rdvs.stream().map(AgendaE2EBase::jourLocal).toList()).isEqualTo(datesAttendues(lundi, lunMerVen(), 10));
        assertThat(rdvs).allSatisfy(n -> {
            assertThat(heureLocale(n)).isEqualTo(LocalTime.of(18, 0));
            assertThat(n.path("dureeMinutes").asInt()).isEqualTo(30);
            assertThat(n.path("statut").asText()).isEqualTo("PLANIFIE");
        });

        // visibles dans l'agenda : la première semaine affiche les 3 premiers rendez-vous à 18:00, 30 min
        agenda.allerAuJour(lundi);
        for (int i = 0; i < 3; i++) {
            String id = rdvs.get(i).path("id").asText();
            agenda.attendreCarte(id);
            assertThat(agenda.idsDuJour(jourLocal(rdvs.get(i)))).contains(id);
            assertThat(agenda.heure(id)).isEqualTo("18:00");
            assertThat(agenda.dureeTexte(id)).contains("30");
        }
    }

    // ------------------------------------------------------------------ critères 12 et 15 (P08 hors CNAM)

    @Test
    @DisplayName("Critères 12 et 15 : série de 10 séances de 45 min pour P08 (hors CNAM), sans PEC et sans aucun compteur PEC")
    void critere12_et_15_serie_de_10_a_45_min_sans_pec_et_sans_compteur() {
        UUID p08 = Fixtures.idDemo("P08");
        suivre(p08); // P08 a déjà la série SA4 de la démo : on n'annule que ce que ce test crée
        LocalDate lundi = AgendaApi.lundiDans(3);
        secretaireConnectee();

        PatientDetailPage fiche = new PatientDetailPage(driver).ouvrir(p08);
        assertThat(fiche.blocCnamAffiche()).as("P08 est hors CNAM").isFalse();
        SerieDialogPage dialogue = fiche.ouvrirNouvelleSerie();
        dialogue.nombre(10).jours(LMV).heure(LocalTime.of(13, 0)).duree(45).dateDebut(lundi);
        dialogue.verifier();
        dialogue.attendreSimulation();
        assertThat(dialogue.resume()).contains("10").contains("45");
        assertThat(dialogue.aucunConflitAffiche()).isTrue();
        dialogue.creer();
        dialogue.attendreFerme();

        AgendaPage agenda = new AgendaPage(driver).attendreCharge();
        List<JsonNode> creees = rendezVous(p08).stream().filter(n -> n.path("statut").asText().equals("PLANIFIE")
                && jourLocal(n).compareTo(lundi) >= 0 && heureLocale(n).equals(LocalTime.of(13, 0))).toList();
        assertThat(creees).hasSize(10);
        assertThat(creees).allSatisfy(n -> {
            assertThat(n.path("dureeMinutes").asInt()).isEqualTo(45);
            assertThat(n.has("pecId") && !n.path("pecId").isNull()).as("aucun rattachement PEC").isFalse();
            assertThat(n.has("pec") && !n.path("pec").isNull()).as("aucun bloc PEC").isFalse();
        });
        // chaque séance affichée dure 45 min (critère 12), à 13:00
        agenda.allerAuJour(lundi);
        String premier = creees.get(0).path("id").asText();
        agenda.attendreCarte(premier);
        assertThat(agenda.dureeTexte(premier)).contains("45");
        assertThat(agenda.dureeMinutes(premier)).isEqualTo("45");
        assertThat(agenda.heure(premier)).isEqualTo("13:00");

        // critère 15 (adapté S4 : la démo contient désormais des PEC d'autres patients, et l'action « Rattacher à une PEC » existe) :
        // ni pastille, ni compteur, ni alerte PEC dans les cartes de P08, ni sur sa fiche (seul le bloc « Prises en charge » vide et « Créer une PEC »)
        for (JsonNode n : creees) {
            String id = n.path("id").asText();
            assertThat(driver.findElements(org.openqa.selenium.By.cssSelector("[data-testid='rdv-" + id + "'] [data-testid^='pec-'], [data-testid='rdv-" + id
                    + "'] [data-testid^='rdv-sans-accord'], [data-testid='rdv-" + id + "'] [data-testid^='rdv-hors-accord']"))).as("aucun élément PEC dans la carte de P08").isEmpty();
        }
        assertThat(agenda.texte("rdv-" + premier).toLowerCase()).doesNotContain("restante").doesNotContain("sans accord").doesNotContain("hors accord");
        fiche.ouvrir(p08);
        pages.PecListePage pecs = new pages.PecListePage(driver).attendreCharge();
        assertThat(pecs.lignes()).as("P08 n'a aucune PEC (aucun pec-ligne-*)").isEmpty();
        assertThat(pecs.aucune()).as("pec-aucune présent").isTrue();
        assertThat(driver.findElements(org.openqa.selenium.By.cssSelector(
                "[data-testid='pec-compteurs'], [data-testid='pec-alerte'], [data-testid='pec-depassement'], [data-testid*='restantes' i]"))).isEmpty();
        assertThat(driver.getPageSource().toLowerCase()).doesNotContain("séances restantes");
    }

    // ------------------------------------------------------------------ critère 2

    @Test
    @DisplayName("Critère 2 : la simulation signale les dates en conflit sans rien créer ; Ajuster puis créer ; ou Créer en sautant les conflits ; REFUSER par défaut côté API")
    void critere2_conflits_signales_ajustement_saut_et_refus() {
        Patient x = patientUnique(); // occupe les lundis 13h00
        Patient y = patientUnique(); // sera ajusté à 18h30
        Patient z = patientUnique(); // sautera les conflits
        Patient w = patientUnique(); // refus côté API
        LocalDate lundi = AgendaApi.lundiDans(4);
        AgendaApi.creerSerie(kine, AgendaApi.serie(x.id(), 3, List.of(DayOfWeek.MONDAY), LocalTime.of(13, 0), 30, lundi));
        secretaireConnectee();

        // 6 séances lun/mer/ven à 13h00 : les lundis d0 et d7 (index 0 et 3) heurtent la série de X
        AgendaPage agenda = new ShellPage(driver).ouvrirAgenda();
        SerieDialogPage d = agenda.nouvelleSerie();
        d.choisirPatient(y.nom(), y.id());
        d.nombre(6).jours(LMV).heure(LocalTime.of(13, 0)).duree(30).dateDebut(lundi);
        d.verifier();
        d.attendreSimulation();
        assertThat(d.nombreOccurrences()).isEqualTo(6);
        assertThat(d.compteurConflitsAffiche()).isTrue();
        assertThat(d.texteConflits()).contains("2");
        assertThat(d.occurrenceEnConflit(0)).isTrue();
        assertThat(d.occurrenceEnConflit(3)).isTrue();
        assertThat(d.occurrenceEnConflit(1)).isFalse();
        assertThat(d.boutonCreerPresent()).as("pas de création simple tant que des conflits existent").isFalse();
        assertThat(d.boutonCreerSauterPresent()).isTrue();
        assertThat(rendezVous(y.id())).as("rien n'est créé tant que les conflits ne sont pas ajustés ou confirmés").isEmpty();

        // ajuster : changer l'heure, plus de conflit, création complète (6 séances)
        d.ajuster().heure(LocalTime.of(18, 30));
        d.verifier();
        d.attendreSimulation();
        assertThat(d.aucunConflitAffiche()).isTrue();
        d.creer();
        d.attendreFerme();
        agenda.attendreCharge();
        assertThat(rendezVous(y.id())).hasSize(6);

        // confirmer : SAUTER (les 2 dates en conflit ne sont pas créées)
        SerieDialogPage d2 = agenda.nouvelleSerie();
        d2.choisirPatient(z.nom(), z.id());
        d2.nombre(6).jours(LMV).heure(LocalTime.of(13, 0)).duree(30).dateDebut(lundi);
        d2.verifier();
        d2.attendreSimulation();
        assertThat(d2.texteConflits()).contains("2");
        d2.creerEnSautant();
        d2.attendreFerme();
        agenda.attendreCharge();
        assertThat(agenda.message()).contains("sautée");
        List<JsonNode> creeesZ = rendezVous(z.id());
        assertThat(creeesZ).as("6 demandées, 2 en conflit sautées").hasSize(4);
        assertThat(creeesZ.stream().map(AgendaE2EBase::jourLocal)).doesNotContain(lundi, lundi.plusDays(7));
        assertThat(rendezVous(x.id())).as("la série de X est intacte").hasSize(3);

        // REFUSER (défaut de l'API) : 409 CRENEAU_OCCUPE avec la liste des conflits, rien n'est créé
        ApiClient.Reponse refus = secretaireApi.ecrire("POST", "/api/v1/series",
                AgendaApi.serie(w.id(), 6, LMV, LocalTime.of(13, 0), 30, lundi));
        assertThat(refus.statut()).isEqualTo(409);
        assertThat(refus.code()).isEqualTo("CRENEAU_OCCUPE");
        // à ce stade les 6 créneaux de 13h00 sont pris : 2 lundis par X, les 4 autres dates par Z
        assertThat(refus.json().path("conflits").size()).as("les dates concernées sont listées").isEqualTo(6);
        assertThat(rendezVous(w.id())).isEmpty();
    }

    // ------------------------------------------------------------------ critère 3

    @Test
    @DisplayName("Critère 3 : ABSENT ou ANNULE reste dans l'historique mais libère le créneau, qui est reprenable")
    void critere3_absent_et_annule_liberent_le_creneau() {
        Patient a = patientUnique();
        Patient b = patientUnique();
        LocalDate mardi = AgendaApi.lundiDans(5).plusDays(1);
        JsonNode serie = AgendaApi.creerSerie(kine, AgendaApi.serie(a.id(), 2, List.of(DayOfWeek.TUESDAY), LocalTime.of(13, 0), 30, mardi));
        String id1 = serie.path("rendezVous").get(0).path("id").asText();
        String id2 = serie.path("rendezVous").get(1).path("id").asText();
        secretaireConnectee();

        AgendaPage agenda = new ShellPage(driver).ouvrirAgenda().allerAuJour(mardi);
        agenda.attendreCarte(id1);
        agenda.changerStatut("ABSENT", id1);
        agenda.attendreStatut(id1, "ABSENT");
        assertThat(agenda.carteAffichee(id1)).as("reste dans l'historique").isTrue();
        assertThat(agenda.statutTexte(id1)).isEqualTo("Absent");
        agenda.allerAuJour(mardi.plusDays(7));
        agenda.attendreCarte(id2);
        agenda.changerStatut("ANNULE", id2);
        agenda.attendreStatut(id2, "ANNULE");
        assertThat(agenda.carteAffichee(id2)).isTrue();
        assertThat(agenda.statutTexte(id2)).isEqualTo("Annulé");
        assertThat(rendezVous(a.id())).extracting(n -> n.path("statut").asText()).containsExactly("ABSENT", "ANNULE");

        // les deux créneaux (mardi d0 et d7, 13h00) sont libres : une série de 2 séances pour B passe sans conflit
        SerieDialogPage d = agenda.nouvelleSerie();
        d.choisirPatient(b.nom(), b.id());
        d.nombre(2).jours(List.of(DayOfWeek.TUESDAY)).heure(LocalTime.of(13, 0)).duree(30).dateDebut(mardi);
        d.verifier();
        d.attendreSimulation();
        assertThat(d.aucunConflitAffiche()).as("créneaux repris").isTrue();
        d.creer();
        d.attendreFerme();
        agenda.attendreCharge();
        assertThat(rendezVous(b.id())).hasSize(2).allSatisfy(n -> assertThat(n.path("statut").asText()).isEqualTo("PLANIFIE"));
        assertThat(rendezVous(a.id())).as("l'historique de A est intact").hasSize(2);
    }

    // ------------------------------------------------------------------ critère 4

    @Test
    @DisplayName("Critère 4 : déplacer une séance ne change qu'elle (la série reste intacte) ; déplacement sur un créneau occupé refusé")
    void critere4_deplacer_une_seance_et_refus_sur_creneau_occupe() {
        Patient p = patientUnique();
        LocalDate lundi = AgendaApi.lundiDans(6);
        JsonNode serie = AgendaApi.creerSerie(kine, AgendaApi.serie(p.id(), 3, LMV, LocalTime.of(13, 0), 30, lundi));
        String serieId = serie.path("serieId").asText();
        List<JsonNode> avant = rendezVous(p.id());
        String idMercredi = avant.get(1).path("id").asText();
        LocalDate mercredi = lundi.plusDays(2);
        LocalDate jeudi = lundi.plusDays(3);
        secretaireConnectee();

        AgendaPage agenda = new ShellPage(driver).ouvrirAgenda().allerAuJour(mercredi);
        agenda.attendreCarte(idMercredi);
        DeplacerDialogPage dep = agenda.deplacer(idMercredi);
        assertThat(dep.dateAffichee()).isEqualTo(mercredi.toString());
        assertThat(dep.heureAffichee()).isEqualTo("13:00");
        dep.date(jeudi).heure(LocalTime.of(13, 30));
        dep.valider();
        dep.attendreFerme();
        assertThat(agenda.message()).contains("mis à jour");
        agenda.attendreCarte(idMercredi);
        assertThat(agenda.idsDuJour(jeudi)).contains(idMercredi);
        assertThat(agenda.idsDuJour(mercredi)).doesNotContain(idMercredi);
        assertThat(agenda.heure(idMercredi)).isEqualTo("13:30");

        List<JsonNode> apres = rendezVous(p.id());
        assertThat(apres).hasSize(3);
        JsonNode deplace = apres.stream().filter(n -> n.path("id").asText().equals(idMercredi)).findFirst().orElseThrow();
        assertThat(jourLocal(deplace)).isEqualTo(jeudi);
        assertThat(heureLocale(deplace)).isEqualTo(LocalTime.of(13, 30));
        for (JsonNode n : apres) {
            assertThat(n.path("serieId").asText()).as("la série reste intacte").isEqualTo(serieId);
            if (n.path("id").asText().equals(idMercredi)) continue;
            JsonNode origine = avant.stream().filter(o -> o.path("id").asText().equals(n.path("id").asText())).findFirst().orElseThrow();
            assertThat(n.path("debut").asText()).isEqualTo(origine.path("debut").asText());
            assertThat(n.path("dureeMinutes").asInt()).isEqualTo(origine.path("dureeMinutes").asInt());
        }

        // cas d'erreur : déplacer le vendredi sur le lundi 13h00 (déjà pris par la même série) est refusé, rien ne change
        String idVendredi = avant.get(2).path("id").asText();
        agenda.allerAuJour(lundi.plusDays(4));
        agenda.attendreCarte(idVendredi);
        DeplacerDialogPage refus = agenda.deplacer(idVendredi);
        refus.date(lundi);
        refus.valider();
        assertThat(refus.erreur()).contains("déjà occupé");
        assertThat(refus.conflitAffiche()).isTrue();
        assertThat(rendezVous(p.id()).stream().filter(n -> n.path("id").asText().equals(idVendredi)).findFirst().orElseThrow()
                .path("debut").asText()).isEqualTo(avant.get(2).path("debut").asText());
    }

    // ------------------------------------------------------------------ critère 5

    @Test
    @DisplayName("Critère 5 : la semaine groupe les rendez-vous par jour avec le nom du patient et l'heure ; un lien ouvre la fiche patient")
    void critere5_semaine_groupee_par_jour_et_lien_vers_la_fiche() {
        Patient p = patientUnique();
        LocalDate lundi = AgendaApi.lundiDans(7);
        AgendaApi.creerSerie(kine, AgendaApi.serie(p.id(), 3, LMV, LocalTime.of(19, 0), 30, lundi));
        List<JsonNode> rdvs = rendezVous(p.id());
        secretaireConnectee();

        AgendaPage agenda = new ShellPage(driver).ouvrirAgenda().allerAuJour(lundi);
        for (JsonNode n : rdvs) {
            String id = n.path("id").asText();
            agenda.attendreCarte(id);
            assertThat(agenda.idsDuJour(jourLocal(n))).as("groupé sous son jour (d'autres rendez-vous, même annulés, peuvent y figurer)").contains(id);
            assertThat(agenda.patient(id)).isEqualTo(p.nom() + " " + p.prenom());
            assertThat(agenda.heure(id)).isEqualTo("19:00");
        }
        assertThat(agenda.idsDuJour(lundi.plusDays(1))).as("aucune séance de ce patient le mardi").doesNotContainAnyElementsOf(
                rdvs.stream().map(n -> n.path("id").asText()).toList());

        agenda.cliquerPatient(rdvs.get(0).path("id").asText());
        agenda.attendreUrlContient("/patients/" + p.id());
        PatientDetailPage fiche = new PatientDetailPage(driver).attendreCharge();
        assertThat(fiche.ficheAffichee()).isTrue();
        assertThat(fiche.nomComplet()).contains(p.nom());
    }

    // ------------------------------------------------------------------ critère 8 (et 9 côté API)

    @Test
    @DisplayName("Critère 8 : un seul kiné : aucun sélecteur de praticien (agenda et dialogue), la série est rattachée à ce kiné sans le préciser")
    void critere8_un_seul_kine_aucun_selecteur_et_praticien_rempli() {
        Patient p = patientUnique();
        LocalDate lundi = AgendaApi.lundiDans(8);
        secretaireConnectee();
        AgendaPage agenda = new ShellPage(driver).ouvrirAgenda();
        assertThat(agenda.selecteurPraticienPresent()).isFalse();
        SerieDialogPage d = agenda.nouvelleSerie();
        assertThat(d.selecteurPraticienPresent()).isFalse();
        d.choisirPatient(p.nom(), p.id());
        d.nombre(2).jours(List.of(DayOfWeek.MONDAY)).heure(LocalTime.of(19, 30)).duree(30).dateDebut(lundi);
        d.verifier();
        d.attendreSimulation();
        d.creer();
        d.attendreFerme();

        String kineId = Db.idUtilisateur(Config.KINE_A);
        assertThat(secretaireApi.get("/api/v1/praticiens").json()).hasSize(1);
        List<JsonNode> rdvs = rendezVous(p.id());
        assertThat(rdvs).hasSize(2).allSatisfy(n -> assertThat(n.path("praticien").path("id").asText()).isEqualTo(kineId));
        agenda.allerAuJour(lundi);
        agenda.attendreCarte(rdvs.get(0).path("id").asText());
        assertThat(agenda.selecteurPraticienPresent()).isFalse();
    }

    @Test
    @DisplayName("Critère 9 (partie testable) : un praticien inexistant ou d'un autre cabinet est refusé en 400 et rien n'est créé")
    void critere9_praticien_invalide_refuse_en_400() {
        Patient p = patientUnique();
        LocalDate lundi = AgendaApi.lundiDans(8);
        List<String> invalides = List.of(UUID.randomUUID().toString(), Db.idUtilisateur(Config.KINE_B));
        for (String praticien : invalides) {
            Map<String, Object> corps = new java.util.LinkedHashMap<>(AgendaApi.serie(p.id(), 2, List.of(DayOfWeek.MONDAY), LocalTime.of(19, 30), 30, lundi));
            corps.put("praticienId", praticien);
            ApiClient.Reponse r = secretaireApi.ecrire("POST", "/api/v1/series", corps);
            assertThat(r.statut()).as("praticien " + praticien).isEqualTo(400);
        }
        assertThat(rendezVous(p.id())).isEmpty();
    }

    // ------------------------------------------------------------------ critère 10

    @Test
    @DisplayName("Critère 10 : deux créations simultanées du même créneau chez le même praticien : une seule passe (la base protège le créneau)")
    void critere10_creation_simultanee_une_seule_passe() throws Exception {
        List<String> anomalies = new java.util.ArrayList<>();
        int tours = Integer.getInteger("e2e.tours10", 10); // -De2e.tours10=30 pour un test de charge
        for (int semaine = 9; semaine < 9 + tours; semaine++) {
            Patient p1 = patientUnique();
            Patient p2 = patientUnique();
            LocalDate jour = AgendaApi.lundiDans(semaine).plusDays(3);
            ApiClient a1 = new ApiClient().connecte(Config.SECRETAIRE_A, Config.MDP_DEMO);
            ApiClient a2 = new ApiClient().connecte(Config.SECRETAIRE_A, Config.MDP_DEMO);
            CountDownLatch depart = new CountDownLatch(1);
            ExecutorService pool = Executors.newFixedThreadPool(2);
            try {
                Future<Integer> f1 = pool.submit(() -> {
                    depart.await();
                    return a1.ecrire("POST", "/api/v1/series", AgendaApi.serie(p1.id(), 1, List.of(DayOfWeek.THURSDAY), LocalTime.of(19, 0), 30, jour)).statut();
                });
                Future<Integer> f2 = pool.submit(() -> {
                    depart.await();
                    return a2.ecrire("POST", "/api/v1/series", AgendaApi.serie(p2.id(), 1, List.of(DayOfWeek.THURSDAY), LocalTime.of(19, 0), 30, jour)).statut();
                });
                depart.countDown();
                List<Integer> statuts = new java.util.ArrayList<>(List.of(f1.get(), f2.get()));
                java.util.Collections.sort(statuts);
                if (!statuts.equals(List.of(201, 409))) anomalies.add("tour " + (semaine - 8) + " : statuts " + statuts);
            } finally {
                pool.shutdownNow();
            }
            assertThat(rendezVous(p1.id()).size() + rendezVous(p2.id()).size()).as("jamais deux rendez-vous sur le même créneau").isEqualTo(1);
        }
        assertThat(anomalies).as("chaque tour doit donner exactement un 201 et un 409 (jamais de 500)").isEmpty();
    }

    // ------------------------------------------------------------------ critère 13

    @Test
    @DisplayName("Critère 13 : modifier la durée d'une séance à 60 min ne change qu'elle ; le conflit est recalculé (refus si le créneau suivant est pris)")
    void critere13_duree_par_seance_et_conflit_recalcule() {
        Patient p = patientUnique();
        Patient voisin = patientUnique();
        LocalDate lundi = AgendaApi.lundiDans(12);
        LocalDate mercredi = lundi.plusDays(2);
        JsonNode serie = AgendaApi.creerSerie(kine, AgendaApi.serie(p.id(), 4, LMV, LocalTime.of(13, 0), 45, lundi));
        // le voisin occupe le mercredi de 13h45 à 14h15 : la séance du mercredi ne peut pas passer à 60 min
        AgendaApi.creerSerie(kine, AgendaApi.serie(voisin.id(), 1, List.of(DayOfWeek.WEDNESDAY), LocalTime.of(13, 45), 30, mercredi));
        List<JsonNode> avant = rendezVous(p.id());
        String serieId = serie.path("serieId").asText();
        String idLundi = avant.get(0).path("id").asText();
        String idMercredi = avant.get(1).path("id").asText();
        secretaireConnectee();

        AgendaPage agenda = new ShellPage(driver).ouvrirAgenda().allerAuJour(lundi);
        agenda.attendreCarte(idLundi);
        assertThat(agenda.dureeMinutes(idLundi)).isEqualTo("45");
        DureeDialogPage d = agenda.modifierDuree(idLundi);
        assertThat(d.aide()).containsIgnoringCase("seule cette séance");
        d.choisirRapide(60);
        assertThat(d.valeur()).isEqualTo("60");
        d.valider();
        d.attendreFerme();
        agenda.attendreDuree(idLundi, 60);
        assertThat(agenda.dureeTexte(idLundi)).contains("60");

        List<JsonNode> apres = rendezVous(p.id());
        assertThat(apres).extracting(n -> n.path("dureeMinutes").asInt()).containsExactly(60, 45, 45, 45);
        assertThat(apres).extracting(n -> n.path("serieId").asText()).containsOnly(serieId);
        assertThat(apres).extracting(n -> n.path("debut").asText()).isEqualTo(avant.stream().map(n -> n.path("debut").asText()).toList());

        // conflit recalculé sur la durée réelle : 13h00 + 60 min chevauche la séance du voisin (13h45)
        agenda.attendreCarte(idMercredi);
        DureeDialogPage refus = agenda.modifierDuree(idMercredi);
        refus.choisirRapide(60);
        refus.valider();
        assertThat(refus.erreur()).contains("déjà occupé");
        assertThat(agenda.dureeMinutes(idMercredi)).as("durée inchangée après le refus").isEqualTo("45");
        assertThat(rendezVous(p.id()).get(1).path("dureeMinutes").asInt()).isEqualTo(45);

        // 45 min exactement (adjacence avec le voisin de 13h45) reste accepté
        refus.saisirDuree(45);
        refus.valider();
        refus.attendreFerme();
    }

    // ------------------------------------------------------------------ critère 14

    @Test
    @DisplayName("Critère 14 : face à la séance de 09h00 (30 min) du mercredi/lundi/vendredi de la démo, 09h15 est refusé puis 09h30 accepté (adjacence)")
    void critere14_09h15_refuse_puis_09h30_accepte() {
        JsonNode sa1 = prochainPlanifie(secretaireApi, "P01");
        LocalDate jour = jourLocal(sa1);
        assertThat(heureLocale(sa1)).as("séance de démo SA1").isEqualTo(LocalTime.of(9, 0));
        assertThat(sa1.path("dureeMinutes").asInt()).isEqualTo(30);
        Patient p = patientUnique();
        secretaireConnectee();

        AgendaPage agenda = new ShellPage(driver).ouvrirAgenda();
        SerieDialogPage d = agenda.nouvelleSerie();
        d.choisirPatient(p.nom(), p.id());
        d.nombre(1).jours(List.of(jour.getDayOfWeek())).heure(LocalTime.of(9, 15)).duree(30).dateDebut(jour);
        d.verifier();
        d.attendreSimulation();
        assertThat(d.compteurConflitsAffiche()).as("09h15-09h45 chevauche 09h00-09h30").isTrue();
        assertThat(d.occurrenceEnConflit(0)).isTrue();
        assertThat(d.boutonCreerPresent()).isFalse();
        assertThat(rendezVous(p.id())).isEmpty();

        d.ajuster().heure(LocalTime.of(9, 30));
        d.verifier();
        d.attendreSimulation();
        assertThat(d.aucunConflitAffiche()).as("09h30 : la séance précédente finit à 09h30, accolée mais pas chevauchante").isTrue();
        d.creer();
        d.attendreFerme();
        agenda.attendreCharge();
        List<JsonNode> creees = rendezVous(p.id());
        assertThat(creees).hasSize(1);
        assertThat(heureLocale(creees.get(0))).isEqualTo(LocalTime.of(9, 30));
        assertThat(jourLocal(creees.get(0))).isEqualTo(jour);
        // la séance de démo n'a pas bougé
        assertThat(AgendaApi.lire(kine, Fixtures.idDemo("P01"), sa1.path("id").asText(), jour, jour).path("debut").asText()).isEqualTo(sa1.path("debut").asText());
    }

    // ------------------------------------------------------------------ critère 16

    @Test
    @DisplayName("Critère 16 : durée nulle, négative ou au-delà de 8 h : refusée avec un message sur le champ, rien n'est créé ; bornes 5 et 480 min acceptées")
    void critere16_duree_hors_bornes_refusee_par_champ() {
        Patient p = patientUnique();
        LocalDate lundi = AgendaApi.lundiDans(13);
        secretaireConnectee();
        AgendaPage agenda = new ShellPage(driver).ouvrirAgenda();
        SerieDialogPage d = agenda.nouvelleSerie();
        d.choisirPatient(p.nom(), p.id());
        d.nombre(2).jours(List.of(DayOfWeek.MONDAY)).heure(LocalTime.of(19, 0)).dateDebut(lundi);
        for (int invalide : new int[] {0, -5, 481, 600}) {
            d.duree(invalide);
            d.verifier();
            assertThat(d.erreurChamp("dureeMinutes")).as("durée " + invalide).isNotBlank();
            assertThat(d.erreurChampAffichee("nombre")).isFalse(); // un message PAR champ : seul le champ durée est en cause
        }
        assertThat(rendezVous(p.id())).isEmpty();

        // même refus côté serveur (le client ne fait pas foi) : 400 avec le champ dureeMinutes
        for (int invalide : new int[] {0, -5, 481}) {
            ApiClient.Reponse r = secretaireApi.ecrire("POST", "/api/v1/series/simulation",
                    AgendaApi.serie(p.id(), 2, List.of(DayOfWeek.MONDAY), LocalTime.of(19, 0), invalide, lundi));
            assertThat(r.statut()).as("durée " + invalide).isEqualTo(400);
            assertThat(r.corps()).contains("dureeMinutes");
        }
        // bornes incluses
        for (int valide : new int[] {5, 480}) {
            ApiClient.Reponse r = secretaireApi.ecrire("POST", "/api/v1/series/simulation",
                    AgendaApi.serie(p.id(), 1, List.of(DayOfWeek.MONDAY), LocalTime.of(19, 0), valide, lundi));
            assertThat(r.statut()).as("durée " + valide).isEqualTo(200);
        }
        // une durée valide saisie après les refus passe
        d.duree(30);
        d.verifier();
        d.attendreSimulation();
        assertThat(d.aucunConflitAffiche()).isTrue();
    }
}
