package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.AuditPage;
import pages.ConnexionPage;
import pages.ShellPage;
import support.ApiClient;
import support.Config;
import support.Db;
import support.E2EBase;
import support.Fixtures;

/**
 * S1 critère 7 (journal filtrable) et critère 10 (partie sans patient : 403 pour la secrétaire, consultation auditée).
 * Les critères 8 et 9 (nom du patient) exigent S2 : non testés ici.
 */
class JournalAuditE2E extends E2EBase {

    private static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");

    @Test
    @DisplayName("Critère 7 : le kiné voit pour chaque événement l'utilisateur, l'action, la ressource et l'horodatage")
    void critere7_colonnes_utilisateur_action_ressource_horodatage() {
        new ApiClient().connecte(Config.KINE_A, Config.MDP_DEMO); // garantit au moins une ligne LOGIN récente
        ShellPage shell = new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO);
        AuditPage audit = shell.ouvrirAudit();

        List<String> lignes = audit.lignes();
        assertThat(lignes).isNotEmpty();
        // depuis S3, la connexion mène à l'agenda dont la consultation est journalisée : la ligne la plus récente n'est plus forcément la connexion
        assertThat(lignes.stream().limit(5)).as("la connexion qui vient d'avoir lieu figure parmi les lignes les plus récentes")
                .anyMatch(l -> l.contains("Démo") && l.contains("Connexion") && l.contains("Utilisateur"));
        String premiere = lignes.get(0);
        assertThat(premiere).contains("Démo");
        assertThat(premiere).containsPattern("\\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}:\\d{2}");
        // tri décroissant par horodatage
        JsonNode contenu = Fixtures.kineA().get("/api/v1/audit-logs?size=100").json().path("content");
        for (int i = 1; i < contenu.size(); i++) {
            assertThat(contenu.get(i - 1).path("occurredAt").asText()).isGreaterThanOrEqualTo(contenu.get(i).path("occurredAt").asText());
        }
        JsonNode e = contenu.get(0);
        assertThat(e.has("utilisateurId") && e.has("utilisateurNom") && e.has("action") && e.has("ressourceType") && e.has("occurredAt")).isTrue();
    }

    @Test
    @DisplayName("Critère 7 : le journal est filtrable par date (interface et API)")
    void critere7_filtre_par_date() {
        ShellPage shell = new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO);
        AuditPage audit = shell.ouvrirAudit();
        LocalDate aujourdhui = LocalDate.now(TUNIS);

        // période antérieure au jeu de démonstration (qui remplit les 30 derniers jours) : aucune ligne
        audit.filtrerDates(aujourdhui.minusDays(200).toString(), aujourdhui.minusDays(100).toString());
        audit.attendreAucunEvenement();
        assertThat(audit.nombreLignes()).isZero();

        // aujourd'hui : des lignes
        audit.filtrerDates(aujourdhui.toString(), aujourdhui.toString());
        attente().until(d -> audit.nombreLignes() > 0);

        // API : mêmes bornes, bornes inclusives dans le fuseau du cabinet
        ApiClient kine = Fixtures.kineA();
        assertThat(kine.get("/api/v1/audit-logs?from=" + aujourdhui.minusDays(200) + "&to=" + aujourdhui.minusDays(100)).json()
                .path("totalElements").asLong()).isZero();
        assertThat(kine.get("/api/v1/audit-logs?from=" + aujourdhui + "&to=" + aujourdhui).json().path("totalElements").asLong()).isPositive();
        assertThat(kine.get("/api/v1/audit-logs?from=" + aujourdhui.plusDays(1)).json().path("totalElements").asLong()).isZero();
        // erreur : date invalide
        assertThat(kine.get("/api/v1/audit-logs?from=pas-une-date").statut()).isEqualTo(400);
    }

    @Test
    @DisplayName("Critère 7 : le journal est filtrable par action (interface et API) et affiche l'échec de connexion")
    void critere7_filtre_par_action() {
        Fixtures.Secretaire s = Fixtures.creerSecretaireActive(Fixtures.kineA());
        assertThat(new ApiClient().login(s.email(), "Mauvais-Mot-De-Passe-1").statut()).isEqualTo(401);

        AuditPage audit = new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO).ouvrirAudit();
        audit.filtrerAction("Échec de connexion");
        attente().until(d -> audit.nombreLignes() > 0 && audit.lignes().stream().allMatch(l -> l.contains("Échec de connexion")));
        assertThat(audit.lignes().stream().anyMatch(l -> l.contains("Fictive"))).isTrue();

        ApiClient kine = Fixtures.kineA();
        JsonNode contenu = kine.get("/api/v1/audit-logs?action=LOGIN_ECHEC&size=100").json().path("content");
        assertThat(contenu).isNotEmpty();
        contenu.forEach(n -> assertThat(n.path("action").asText()).isEqualTo("LOGIN_ECHEC"));
        // filtre par utilisateur
        String idSecretaire = s.id();
        JsonNode parUtilisateur = kine.get("/api/v1/audit-logs?utilisateurId=" + idSecretaire).json().path("content");
        assertThat(parUtilisateur).isNotEmpty();
        parUtilisateur.forEach(n -> assertThat(n.path("utilisateurId").asText()).isEqualTo(idSecretaire));
        // erreur : action inconnue
        assertThat(kine.get("/api/v1/audit-logs?action=ACTION_INCONNUE").statut()).isEqualTo(400);
    }

    @Test
    @DisplayName("Critère 7 : pagination du journal (20 lignes par page, page suivante, bornes de taille)")
    void critere7_pagination() {
        ApiClient kine = Fixtures.kineA();
        // au moins 21 lignes dans ce cabinet
        for (int i = 0; kine.get("/api/v1/audit-logs?size=1").json().path("totalElements").asLong() < 22 && i < 30; i++) {
            new ApiClient().connecte(Config.KINE_A, Config.MDP_DEMO);
        }
        long total = kine.get("/api/v1/audit-logs?size=1").json().path("totalElements").asLong();
        assertThat(total).isGreaterThan(21);

        AuditPage audit = new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO).ouvrirAudit();
        assertThat(audit.nombreLignes()).isEqualTo(20);
        assertThat(audit.pageSuivanteActive()).isTrue();
        audit.pageSuivante();
        attente().until(d -> audit.libellePagination().startsWith("21"));
        assertThat(audit.nombreLignes()).isBetween(1, 20);

        // API : taille et numéro de page, bornes
        JsonNode p0 = kine.get("/api/v1/audit-logs?page=0&size=5").json();
        JsonNode p1 = kine.get("/api/v1/audit-logs?page=1&size=5").json();
        assertThat(p0.path("content")).hasSize(5);
        assertThat(p1.path("content").get(0).path("id").asText()).isNotEqualTo(p0.path("content").get(0).path("id").asText());
        assertThat(kine.get("/api/v1/audit-logs?size=101").statut()).as("taille max 100").isEqualTo(400);
        assertThat(kine.get("/api/v1/audit-logs?page=-1").statut()).isEqualTo(400);
    }

    @Test
    @DisplayName("Critère 10 (sans patient) : la secrétaire reçoit 403 sur l'API du journal, sans aucune donnée ; le kiné qui ouvre le journal est audité")
    void critere10_secretaire_403_et_consultation_du_journal_auditee() {
        // secrétaire : 403
        Fixtures.Secretaire s = Fixtures.creerSecretaireActive(Fixtures.kineA());
        ApiClient sec = new ApiClient().connecte(s.email(), s.mdp());
        ApiClient.Reponse r = sec.get("/api/v1/audit-logs");
        assertThat(r.statut()).isEqualTo(403);
        assertThat(r.code()).isEqualTo("ACCES_REFUSE");
        assertThat(r.corps()).doesNotContain("content").doesNotContain("utilisateurNom").doesNotContain("totalElements");

        // kiné : l'ouverture du journal ajoute une ligne READ_AUDIT
        long avant = Db.compterAudit(Config.KINE_A, "READ_AUDIT");
        AuditPage audit = new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO).ouvrirAudit();
        attente().until(d -> Db.compterAudit(Config.KINE_A, "READ_AUDIT") == avant + 1);
        // la consultation est visible dans le journal à la consultation suivante
        audit.filtrerAction("Consultation du journal");
        attente().until(d -> audit.nombreLignes() > 0 && audit.lignes().stream().allMatch(l -> l.contains("Consultation du journal")));
    }

    @Test
    @DisplayName("Démo S1 de bout en bout : kiné crée une secrétaire, se connecte avec elle, puis retrouve ces connexions dans le journal")
    void demo_s1_de_bout_en_bout() {
        String email = Fixtures.emailUnique("demo-bout-en-bout");
        ShellPage kine = new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO);
        kine.ouvrirUtilisateurs().creerSecretaire("Fictive", "Demo", email, Config.MDP_TEMPORAIRE);
        kine.deconnecter();

        var connexion = new ConnexionPage(driver);
        connexion.soumettre(email, Config.MDP_TEMPORAIRE);
        attente().until(d -> connexion.chemin().startsWith("/changer-mot-de-passe"));
        ShellPage sec = new pages.ChangerMotDePassePage(driver).attendreAffichee().changer(Config.MDP_TEMPORAIRE, Config.MDP_SECRETAIRE_FINAL);
        assertThat(sec.menuAuditPresent() || sec.menuUtilisateursPresent()).isFalse();
        sec.deconnecter();

        AuditPage audit = new ConnexionPage(driver).seConnecter(Config.KINE_A, Config.MDP_DEMO).ouvrirAudit();
        String journal = String.join("\n", audit.lignes());
        assertThat(journal).contains("Création d'utilisateur").contains("Fictive Demo").contains("Déconnexion");
        assertThat(Db.compterAudit(email, "LOGIN")).isEqualTo(1);
    }
}
