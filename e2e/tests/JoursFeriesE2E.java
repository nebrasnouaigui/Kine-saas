package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.support.ui.WebDriverWait;
import pages.JoursFeriesPage;
import pages.ShellPage;
import support.AgendaApi;
import support.ApiClient;
import support.Config;
import support.Db;
import support.JoursFeriesApi;
import support.JoursFeriesE2EBase;

/**
 * S3b-1 (le kiné tient la liste des jours fériés de son cabinet) : saisie, doublon, validations, suppression avec confirmation,
 * avertissement des séances déjà planifiées, droits de la secrétaire, bornes de la liste. Libellés et dates FICTIFS (relatifs à l'horloge).
 */
class JoursFeriesE2E extends JoursFeriesE2EBase {

    /** Même année que {@code j} (le lendemain, sinon la veille) : l'ordre d'affichage est celui d'une seule année. */
    private static LocalDate voisinMemeAnnee(LocalDate j) {
        return j.plusDays(1).getYear() == j.getYear() ? j.plusDays(1) : j.minusDays(1);
    }

    private boolean avertissementAbsent(JoursFeriesPage p) {
        // négatif attendu : on laisse 3 secondes à la lecture de l'agenda du jour (attente explicite bornée, pas de Thread.sleep)
        try {
            new WebDriverWait(driver, Duration.ofSeconds(3)).until(d -> p.avertissementAffiche());
            return false;
        } catch (TimeoutException e) {
            return true;
        }
    }

    // ------------------------------------------------------------------ critère 1

    @Test
    @DisplayName("S3b-1 critère 1 : le kiné ajoute un férié (date + libellé) dans Paramètres ; la ligne apparaît triée par date, sans avertissement (0 séance) ; CREATE_JOUR_FERIE auditée sans patient")
    void critere1_le_kine_ajoute_un_jour_ferie() {
        LocalDate j1 = JoursFeriesApi.mercrediDans(20);
        LocalDate j2 = voisinMemeAnnee(j1);
        LocalDate tot = j1.isBefore(j2) ? j1 : j2;
        LocalDate tard = j1.isBefore(j2) ? j2 : j1;
        String libTard = JoursFeriesApi.libelleUnique();
        String libTot = JoursFeriesApi.libelleUnique();
        long avant = Db.compterJoursFeries(cabinetA);
        long auditAvant = Db.compterAuditAction(cabinetA, "CREATE_JOUR_FERIE");

        kineConnecte();
        JoursFeriesPage page = new JoursFeriesPage(driver).ouvrir();
        assertThat(page.formulairePresent()).isTrue();

        // on ajoute d'abord la date TARDIVE, puis la date précoce : la liste doit être triée par date
        page.ajouter(tard, libTard).attendreMessage();
        assertThat(page.message()).containsIgnoringCase("ajouté");
        String idTard = page.attendreLigne(libTard);
        assertThat(avertissementAbsent(page)).as("aucune séance ce jour : pas d'avertissement").isTrue();
        page.ajouter(tot, libTot);
        String idTot = page.attendreLigne(libTot);
        assertThat(page.idsLignes()).containsSubsequence(idTot, idTard);
        assertThat(page.idsLignes().indexOf(idTot)).isLessThan(page.idsLignes().indexOf(idTard));
        assertThat(page.ligneTexte(idTot)).contains(libTot);

        // base et API
        assertThat(Db.compterJoursFeries(cabinetA)).isEqualTo(avant + 2);
        assertThat(Db.libelleJourFerie(idTard)).isEqualTo(libTard);
        List<JsonNode> api = JoursFeriesApi.lister(kine, tot, tard);
        assertThat(api).extracting(n -> n.path("libelle").asText()).containsExactly(libTot, libTard);
        assertThat(api).extracting(n -> n.path("jour").asText()).containsExactly(tot.toString(), tard.toString());

        // journal : action, {jour, libelle}, aucun patient
        assertThat(Db.compterAuditAction(cabinetA, "CREATE_JOUR_FERIE")).isEqualTo(auditAvant + 2);
        String audit = Db.auditsAction(cabinetA, "CREATE_JOUR_FERIE").stream().filter(a -> a.contains(libTard)).findFirst().orElseThrow();
        assertThat(audit).contains(tard.toString()).contains("patientNul=true").contains("JOUR_FERIE");
    }

    // ------------------------------------------------------------------ critère 2 (cas d'erreur)

    @Test
    @DisplayName("S3b-1 critère 2 (erreur) : le même jour deux fois est refusé (409 JOUR_FERIE_DEJA_EXISTANT), message à l'écran, une seule ligne en base ; l'ancien libellé est conservé")
    void critere2_doublon_refuse() {
        LocalDate jour = JoursFeriesApi.mercrediDans(21);
        String libelle = JoursFeriesApi.libelleUnique();
        JoursFeriesApi.creerOk(kine, jour, libelle);
        assertThat(Db.compterJourFerie(cabinetA, jour.toString())).isEqualTo(1);

        // API : 409 avec le code attendu
        ApiClient.Reponse r = JoursFeriesApi.creer(kine, jour, JoursFeriesApi.libelleUnique());
        assertThat(r.statut()).isEqualTo(409);
        assertThat(r.code()).isEqualTo("JOUR_FERIE_DEJA_EXISTANT");

        // écran
        long auditAvant = Db.compterAuditAction(cabinetA, "CREATE_JOUR_FERIE");
        kineConnecte();
        JoursFeriesPage page = new JoursFeriesPage(driver).ouvrir();
        page.afficherAnnee(jour.getYear());
        page.attendreLigne(libelle);
        String autre = JoursFeriesApi.libelleUnique();
        page.ajouter(jour, autre).attendreErreur();
        assertThat(page.erreur()).contains("déjà dans la liste");
        assertThat(page.messageAffiche()).isFalse();
        assertThat(page.ligneAffichee(autre)).isFalse();
        assertThat(page.ligneAffichee(libelle)).as("l'ancien libellé reste").isTrue();

        assertThat(Db.compterJourFerie(cabinetA, jour.toString())).as("rien de plus en base").isEqualTo(1);
        assertThat(Db.compterAuditAction(cabinetA, "CREATE_JOUR_FERIE")).as("un refus n'est pas audité comme une création").isEqualTo(auditAvant);
        assertThat(JoursFeriesApi.lister(kine, jour, jour)).extracting(n -> n.path("libelle").asText()).containsExactly(libelle);
    }

    // ------------------------------------------------------------------ critère 3 (cas d'erreur)

    @Test
    @DisplayName("S3b-1 critère 3 (erreur) : formulaire vide ou libellé d'espaces refusé par champ sans appel ; l'API refuse libellé vide, 81 caractères, date absente ou hors 2000 à 2100 ; l'arabe est relu à l'identique")
    void critere3_validations() {
        long avant = Db.compterJoursFeries(cabinetA);
        LocalDate jour = JoursFeriesApi.mercrediDans(22);

        // écran : tout vide
        kineConnecte();
        JoursFeriesPage page = new JoursFeriesPage(driver).ouvrir();
        page.cliquerAjouter();
        attente().until(d -> page.erreurJourAffichee() && page.erreurLibelleAffichee());
        assertThat(page.messageAffiche()).isFalse();
        // écran : date saisie, libellé d'espaces seulement
        page.saisirJour(jour).saisirLibelle("     ").cliquerAjouter();
        attente().until(d -> page.erreurLibelleAffichee());
        assertThat(Db.compterJoursFeries(cabinetA)).as("aucun appel n'a créé de ligne").isEqualTo(avant);

        // API : champs en erreur, par champ
        ApiClient.Reponse vide = kine.ecrire("POST", "/api/v1/cabinet/jours-feries", Map.of("jour", jour.toString(), "libelle", "   "));
        assertThat(vide.statut()).isEqualTo(400);
        assertThat(vide.code()).isEqualTo("VALIDATION_ERROR");
        assertThat(vide.corps()).contains("libelle");
        ApiClient.Reponse long81 = kine.ecrire("POST", "/api/v1/cabinet/jours-feries", Map.of("jour", jour.toString(), "libelle", "x".repeat(81)));
        assertThat(long81.statut()).isEqualTo(400);
        assertThat(long81.corps()).contains("libelle").contains("INVALID_LENGTH");
        ApiClient.Reponse sansDate = kine.ecrire("POST", "/api/v1/cabinet/jours-feries", Map.of("libelle", "Sans date"));
        assertThat(sansDate.statut()).isEqualTo(400);
        assertThat(sansDate.corps()).contains("jour").contains("REQUIRED");
        ApiClient.Reponse trop = kine.ecrire("POST", "/api/v1/cabinet/jours-feries", Map.of("jour", "1999-12-31", "libelle", "Trop ancien"));
        assertThat(trop.statut()).isEqualTo(400);
        assertThat(trop.corps()).contains("OUT_OF_RANGE");
        ApiClient.Reponse tropLoin = kine.ecrire("POST", "/api/v1/cabinet/jours-feries", Map.of("jour", "2101-01-01", "libelle", "Trop loin"));
        assertThat(tropLoin.statut()).isEqualTo(400);
        ApiClient.Reponse malForme = kine.ecrire("POST", "/api/v1/cabinet/jours-feries", Map.of("jour", "2026-13-45", "libelle", "Mal forme"));
        assertThat(malForme.statut()).isEqualTo(400);
        assertThat(Db.compterJoursFeries(cabinetA)).as("aucune de ces requêtes n'a écrit").isEqualTo(avant);

        // limite : 80 caractères acceptés ; libellé arabe de 40 caractères accepté et relu à l'identique
        ApiClient.Reponse quatreVingts = JoursFeriesApi.creer(kine, jour, JoursFeriesApi.PREFIXE + "y".repeat(80 - JoursFeriesApi.PREFIXE.length()));
        assertThat(quatreVingts.statut()).isEqualTo(201);
        String arabe = JoursFeriesApi.PREFIXE + " " + "عيد".repeat(8); // fictif, 40 caractères au plus
        assertThat(arabe.length()).isLessThanOrEqualTo(80);
        LocalDate jourArabe = jour.plusDays(1);
        JsonNode cree = JoursFeriesApi.creerOk(kine, jourArabe, arabe);
        assertThat(cree.path("libelle").asText()).isEqualTo(arabe);
        assertThat(JoursFeriesApi.lister(kine, jourArabe, jourArabe)).extracting(n -> n.path("libelle").asText()).containsExactly(arabe);
        assertThat(Db.libelleJourFerie(cree.path("id").asText())).isEqualTo(arabe);
    }

    // ------------------------------------------------------------------ critère 4

    @Test
    @DisplayName("S3b-1 critère 4 : supprimer demande une confirmation (Annuler ne supprime rien), puis la ligne disparaît (SQL) et DELETE_JOUR_FERIE est auditée ; supprimer deux fois : 404")
    void critere4_suppression_avec_confirmation() {
        LocalDate jour = JoursFeriesApi.mercrediDans(23);
        String libelle = JoursFeriesApi.libelleUnique();
        String id = JoursFeriesApi.creerOk(kine, jour, libelle).path("id").asText();
        long auditAvant = Db.compterAuditAction(cabinetA, "DELETE_JOUR_FERIE");

        kineConnecte();
        JoursFeriesPage page = new JoursFeriesPage(driver).ouvrir();
        page.afficherAnnee(jour.getYear());
        assertThat(page.attendreLigne(libelle)).isEqualTo(id);

        // Annuler : rien n'est supprimé
        page.demanderSuppression(id);
        assertThat(page.confirmationAffichee(id)).isTrue();
        page.annulerSuppression(id);
        assertThat(page.ligneAffichee(libelle)).isTrue();
        assertThat(Db.compterJourFerie(cabinetA, jour.toString())).isEqualTo(1);
        assertThat(Db.compterAuditAction(cabinetA, "DELETE_JOUR_FERIE")).isEqualTo(auditAvant);

        // Confirmer
        page.demanderSuppression(id).confirmerSuppression(id);
        page.attendreLigneDisparue(libelle);
        page.attendreMessage();
        assertThat(page.message()).containsIgnoringCase("supprimé");
        assertThat(Db.compterJourFerie(cabinetA, jour.toString())).as("suppression physique").isZero();
        assertThat(Db.compterAuditAction(cabinetA, "DELETE_JOUR_FERIE")).isEqualTo(auditAvant + 1);
        String audit = Db.auditsAction(cabinetA, "DELETE_JOUR_FERIE").get(0);
        assertThat(audit).contains(jour.toString()).contains(libelle).contains("patientNul=true");

        // deuxième suppression : 404
        assertThat(JoursFeriesApi.supprimer(kine, id).statut()).isEqualTo(404);
        // la page rechargée ne le montre plus (un témoin de la même année prouve que la liste est chargée)
        String temoin = JoursFeriesApi.libelleUnique();
        JoursFeriesApi.creerOk(kine, voisinMemeAnnee(jour), temoin);
        page.ouvrir();
        page.afficherAnnee(jour.getYear());
        page.attendreLigne(temoin);
        assertThat(page.ligneAffichee(libelle)).isFalse();
    }

    // ------------------------------------------------------------------ S3b-3 critère 4 (saisie)

    @Test
    @DisplayName("S3b-3 critère 4 : l'ajout d'un férié sur un jour qui contient déjà des séances l'annonce sans rien modifier (ANNULE exclu) ; 0 séance : rien")
    void s3b3_critere4_avertissement_des_seances_deja_planifiees() {
        Patient p1 = patientUnique();
        Patient p2 = patientUnique();
        Patient p3 = patientUnique();
        Patient p4 = patientUnique();
        LocalDate jourUne = JoursFeriesApi.mercrediDans(24);
        LocalDate jourDeux = JoursFeriesApi.mercrediDans(25);
        LocalDate jourZero = JoursFeriesApi.mercrediDans(26);
        // jourUne : 1 séance ; jourDeux : 3 séances dont 1 annulée => 2 comptées
        AgendaApi.creerSerie(kine, AgendaApi.serie(p1.id(), 1, List.of(jourUne.getDayOfWeek()), LocalTime.of(20, 0), 30, jourUne));
        AgendaApi.creerSerie(kine, AgendaApi.serie(p2.id(), 1, List.of(jourDeux.getDayOfWeek()), LocalTime.of(20, 0), 30, jourDeux));
        AgendaApi.creerSerie(kine, AgendaApi.serie(p3.id(), 1, List.of(jourDeux.getDayOfWeek()), LocalTime.of(20, 30), 30, jourDeux));
        AgendaApi.creerSerie(kine, AgendaApi.serie(p4.id(), 1, List.of(jourDeux.getDayOfWeek()), LocalTime.of(21, 0), 30, jourDeux));
        JsonNode aAnnuler = rendezVous(p4.id()).get(0);
        assertThat(kine.ecrire("PUT", "/api/v1/rendez-vous/" + aAnnuler.path("id").asText() + "/statut",
                Map.of("statut", "ANNULE", "version", aAnnuler.path("version").asLong())).statut()).isEqualTo(200);
        List<JsonNode> avantP1 = rendezVous(p1.id());
        List<JsonNode> avantP2 = rendezVous(p2.id());
        long auditRdvAvant = Db.compterAuditAction(cabinetA, "UPDATE_RDV");

        kineConnecte();
        JoursFeriesPage page = new JoursFeriesPage(driver).ouvrir();
        String l1 = JoursFeriesApi.libelleUnique();
        page.ajouter(jourUne, l1).attendreAvertissement();
        assertThat(page.avertissement()).contains("1 séance déjà planifiée").contains("pas modifiée");

        String l2 = JoursFeriesApi.libelleUnique();
        page.ajouter(jourDeux, l2);
        attente().until(d -> page.avertissementAffiche() && page.avertissement().contains("2 séances"));
        assertThat(page.avertissement()).contains("2 séances déjà planifiées").contains("ne sont pas modifiées");

        String l0 = JoursFeriesApi.libelleUnique();
        page.ajouter(jourZero, l0);
        page.attendreLigne(l0);
        assertThat(avertissementAbsent(page)).as("aucune séance ce jour : l'avertissement précédent disparaît et rien n'est affiché").isTrue();

        // rien n'a bougé dans les séances (ni date, ni statut, ni version), aucun audit de rendez-vous
        assertThat(rendezVous(p1.id())).extracting(n -> n.path("debut").asText() + n.path("statut").asText() + n.path("version").asLong())
                .containsExactlyElementsOf(avantP1.stream().map(n -> n.path("debut").asText() + n.path("statut").asText() + n.path("version").asLong()).toList());
        assertThat(rendezVous(p2.id())).extracting(n -> n.path("debut").asText() + n.path("statut").asText() + n.path("version").asLong())
                .containsExactlyElementsOf(avantP2.stream().map(n -> n.path("debut").asText() + n.path("statut").asText() + n.path("version").asLong()).toList());
        assertThat(Db.compterAuditAction(cabinetA, "UPDATE_RDV")).isEqualTo(auditRdvAvant);
    }

    // ------------------------------------------------------------------ critère 5

    @Test
    @DisplayName("S3b-1 critère 5 : la secrétaire lit (API 200) mais ne peut ni ajouter ni supprimer (403) ; l'écran de gestion lui est refusé (ni menu, ni formulaire, ni bouton) ; non authentifié : 401")
    void critere5_secretaire_en_lecture_seule() {
        LocalDate jour = JoursFeriesApi.mercrediDans(27);
        String libelle = JoursFeriesApi.libelleUnique();
        String id = JoursFeriesApi.creerOk(kine, jour, libelle).path("id").asText();
        long auditAvant = Db.compterAuditAction(cabinetA, "DELETE_JOUR_FERIE") + Db.compterAuditAction(cabinetA, "CREATE_JOUR_FERIE");

        // API
        assertThat(JoursFeriesApi.lister(secretaireApi, jour, jour)).extracting(n -> n.path("libelle").asText()).containsExactly(libelle);
        assertThat(JoursFeriesApi.creer(secretaireApi, jour.plusDays(1), JoursFeriesApi.libelleUnique()).statut()).isEqualTo(403);
        assertThat(JoursFeriesApi.supprimer(secretaireApi, id).statut()).isEqualTo(403);
        assertThat(Db.compterJourFerie(cabinetA, jour.toString())).as("le férié est intact").isEqualTo(1);
        assertThat(Db.compterJourFerie(cabinetA, jour.plusDays(1).toString())).isZero();

        // non authentifié
        ApiClient anonyme = new ApiClient().demarrer();
        assertThat(JoursFeriesApi.lire(anonyme, jour, jour).statut()).isEqualTo(401);
        assertThat(JoursFeriesApi.creer(anonyme, jour.plusDays(1), "Anonyme").statut()).isEqualTo(401);
        assertThat(JoursFeriesApi.supprimer(anonyme, id).statut()).isEqualTo(401);

        // écran : aucun accès à la gestion
        ShellPage shell = secretaireConnectee();
        assertThat(shell.menuParametresPresent()).isFalse();
        shell.ouvrirUrl("/parametres");
        new pages.AccesRefusePage(driver).attendreAffichee(); // S-UI-3a U3a.7 : page « Accès réservé », plus de redirection vers l'agenda
        JoursFeriesPage page = new JoursFeriesPage(driver);
        assertThat(page.sectionPresente()).isFalse();
        assertThat(page.formulairePresent()).isFalse();
        assertThat(page.nombreBoutonsSupprimer()).isZero();

        assertThat(Db.compterAuditAction(cabinetA, "DELETE_JOUR_FERIE") + Db.compterAuditAction(cabinetA, "CREATE_JOUR_FERIE"))
                .as("aucune écriture de la secrétaire").isEqualTo(auditAvant);
    }

    // ------------------------------------------------------------------ critère 8

    @Test
    @DisplayName("S3b-1 critère 8 (erreur) : from après to ou écart de plus de 366 jours : 400 ; 366 jours : 200")
    void critere8_periode_invalide() {
        LocalDate de = JoursFeriesApi.mercrediDans(28);
        assertThat(JoursFeriesApi.lire(kine, de.plusDays(1), de).statut()).isEqualTo(400);
        assertThat(JoursFeriesApi.lire(kine, de, de.plusDays(367)).statut()).isEqualTo(400);
        assertThat(JoursFeriesApi.lire(kine, de, de.plusDays(366)).statut()).isEqualTo(200);
        assertThat(JoursFeriesApi.lire(kine, de, de).statut()).isEqualTo(200);
        assertThat(JoursFeriesApi.lire(secretaireApi, de.plusDays(1), de).statut()).isEqualTo(400);
    }

    // ------------------------------------------------------------------ critère 7

    @Test
    @DisplayName("S3b-1 critère 7 : base de démonstration sans aucun jour férié préchargé (liste vide, message « aucun jour férié »)")
    void critere7_aucun_ferie_precharge() {
        // le balayage d'avant-test a retiré les fériés de test ; la démo n'en a jamais posé (ligne hors test éventuelle = anomalie)
        long horsTest = JoursFeriesApi.lister(kine, AgendaApi.aujourdhui().minusDays(30), AgendaApi.aujourdhui().plusDays(330)).size();
        assertThat(horsTest).as("aucun férié hors tests (démo : table vide)").isZero();
        assertThat(Db.compterJoursFeries(cabinetA)).isZero();
        assertThat(Db.compterJoursFeries(cabinetB)).isZero();
        kineConnecte();
        JoursFeriesPage page = new JoursFeriesPage(driver).ouvrir();
        assertThat(page.vide()).isTrue();
        assertThat(page.idsLignes()).isEmpty();
    }
}
