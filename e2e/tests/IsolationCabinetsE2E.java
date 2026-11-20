package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.AuditPage;
import pages.ConnexionPage;
import pages.UtilisateursPage;
import support.ApiClient;
import support.Config;
import support.Db;
import support.E2EBase;
import support.Fixtures;

/**
 * S1 critère 4 : séparation entre cabinets. Il n'existe pas encore de patients (S2) : l'isolation est testée sur les deux
 * ressources existantes, utilisateur et audit_log, pour deux cabinets réels (A = démo, B = onboarding).
 */
class IsolationCabinetsE2E extends E2EBase {

    @Test
    @DisplayName("Critère 4 : un utilisateur du cabinet A qui vise une ressource du cabinet B reçoit 404 et rien n'est divulgué")
    void critere4_ressource_d_un_autre_cabinet_404_sans_fuite() {
        ApiClient kineA = Fixtures.kineA();
        ApiClient kineB = Fixtures.kineB();
        Fixtures.Secretaire secB = Fixtures.creerSecretaireActive(kineB);
        Fixtures.Secretaire secA = Fixtures.creerSecretaireActive(kineA);

        // A vise la secrétaire de B : 404 ; la réponse ne contient ni e-mail ni nom de B
        ApiClient.Reponse modif = kineA.ecrire("PATCH", "/api/v1/utilisateurs/" + secB.id(), Map.of("actif", false));
        assertThat(modif.statut()).isEqualTo(404);
        assertThat(modif.corps()).doesNotContain(secB.email()).doesNotContain("Cabinet B");
        // et inversement
        assertThat(kineB.ecrire("PATCH", "/api/v1/utilisateurs/" + secA.id(), Map.of("actif", false)).statut()).isEqualTo(404);
        // l'identifiant inexistant se comporte comme un identifiant de l'autre cabinet (pas d'oracle d'existence)
        ApiClient.Reponse inexistant = kineA.ecrire("PATCH", "/api/v1/utilisateurs/" + java.util.UUID.randomUUID(), Map.of("actif", false));
        assertThat(inexistant.statut()).isEqualTo(404);
        assertThat(inexistant.code()).isEqualTo(modif.code());

        // la secrétaire de B n'a pas été modifiée par la tentative de A
        assertThat(new ApiClient().login(secB.email(), secB.mdp()).statut()).isEqualTo(200);
        // la liste de A ne contient aucun compte de B et inversement
        Set<String> emailsA = emails(kineA.get("/api/v1/utilisateurs"));
        Set<String> emailsB = emails(kineB.get("/api/v1/utilisateurs"));
        assertThat(emailsA).contains(Config.KINE_A, secA.email()).doesNotContain(Config.KINE_B, secB.email());
        assertThat(emailsB).contains(Config.KINE_B, secB.email()).doesNotContain(Config.KINE_A, secA.email(), Config.SECRETAIRE_A);
    }

    @Test
    @DisplayName("Critère 4 (journal) : le journal d'un cabinet ne contient jamais de ligne de l'autre, même en filtrant par identifiant")
    void critere4_journal_audit_isole_par_cabinet() {
        ApiClient kineA = Fixtures.kineA();
        ApiClient kineB = Fixtures.kineB();
        Fixtures.creerSecretaire(kineA); // génère des lignes CREATE_UTILISATEUR côté A
        Fixtures.creerSecretaire(kineB);

        long totalA = Db.compterAuditCabinet(Db.cabinetDe(Config.KINE_A));
        long totalB = Db.compterAuditCabinet(Db.cabinetDe(Config.KINE_B));
        JsonNode pageA = kineA.get("/api/v1/audit-logs?size=100").json();
        JsonNode pageB = kineB.get("/api/v1/audit-logs?size=100").json();
        assertThat(pageA.path("totalElements").asLong()).as("total vu par A = total des lignes de A en base (+1 : la consultation elle-même)").isBetween(totalA, totalA + 1);
        assertThat(pageB.path("totalElements").asLong()).as("total vu par B = total des lignes de B en base (+1)").isBetween(totalB, totalB + 1);

        Set<String> idsA = ids(pageA, "utilisateurId");
        Set<String> idsB = ids(pageB, "utilisateurId");
        assertThat(idsA).isNotEmpty();
        assertThat(idsB).isNotEmpty();
        assertThat(idsA).doesNotContainAnyElementsOf(idsB);

        // B demande le journal filtré sur un identifiant utilisateur de A : aucune ligne
        String idKineA = idsA.iterator().next();
        JsonNode filtre = kineB.get("/api/v1/audit-logs?utilisateurId=" + idKineA).json();
        assertThat(filtre.path("totalElements").asLong()).isZero();
        assertThat(filtre.path("content")).isEmpty();
    }

    @Test
    @DisplayName("Critère 4 (écrans) : le kiné B ne voit dans ses écrans Utilisateurs et Journal aucun compte ni événement du cabinet A")
    void critere4_ecrans_du_cabinet_b_sans_donnees_du_cabinet_a() {
        Fixtures.Secretaire secA = Fixtures.creerSecretaireActive(Fixtures.kineA(), "Alphaunique");
        new ApiClient().connecte(secA.email(), secA.mdp()); // événement LOGIN d'un compte du cabinet A

        var shell = new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_B, Config.MDP_KINE_B);
        UtilisateursPage users = shell.ouvrirUtilisateurs();
        users.attendreLigne(Config.KINE_B);
        assertThat(users.emails()).contains(Config.KINE_B).doesNotContain(Config.KINE_A, Config.SECRETAIRE_A, secA.email());

        AuditPage audit = shell.ouvrirAudit();
        List<String> lignes = new ArrayList<>(audit.lignes());
        assertThat(lignes).isNotEmpty();
        assertThat(String.join("\n", lignes)).doesNotContain("Kiné Démo	").doesNotContain("Secrétaire Démo").doesNotContain("Alphaunique"); // le kiné de B s'appelle « Kiné Démo B » depuis S2
        assertThat(audit.libellePagination()).doesNotContain("0 of 0");
    }

    private static Set<String> emails(ApiClient.Reponse r) {
        Set<String> s = new java.util.HashSet<>();
        r.json().forEach(n -> s.add(n.path("email").asText()));
        return s;
    }

    private static Set<String> ids(JsonNode page, String champ) {
        Set<String> s = new java.util.HashSet<>();
        page.path("content").forEach(n -> {
            if (!n.path(champ).isNull() && !n.path(champ).isMissingNode()) s.add(n.path(champ).asText());
        });
        return s;
    }
}
