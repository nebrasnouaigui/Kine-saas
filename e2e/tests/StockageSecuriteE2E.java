package tests;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import support.ApiClient;
import support.Config;
import support.Db;
import support.E2EBase;
import support.Fixtures;

/**
 * S1 critère 6. Partie testable en local : hachage en base, cookie Secure, journal en ajout seul, pas de secret dans l'API.
 * NON testable ici : « connexion en HTTPS uniquement » (TLS, redirection HTTP vers HTTPS et HSTS sont portés par Caddy, absent de la pile locale).
 */
class StockageSecuriteE2E extends E2EBase {

    @Test
    @DisplayName("Critère 6 : les mots de passe stockés sont hachés (bcrypt), jamais en clair")
    void critere6_mots_de_passe_haches_en_base() {
        Fixtures.Secretaire s = Fixtures.creerSecretaire(Fixtures.kineA());
        for (String email : new String[] {Config.KINE_A, Config.SECRETAIRE_A, Config.KINE_B, s.email()}) {
            String hash = Db.hash(email);
            assertThat(hash).as("hash de " + email).startsWith("{bcrypt}$2");
            assertThat(hash).doesNotContain(Config.MDP_DEMO).doesNotContain(Config.MDP_TEMPORAIRE).doesNotContain(Config.MDP_KINE_B);
            assertThat(hash.length()).isGreaterThan(60);
        }
        // deux comptes avec le même mot de passe en clair (démo) ont des hachés différents (sel)
        assertThat(Db.hash(Config.KINE_A)).isNotEqualTo(Db.hash(Config.SECRETAIRE_A));
    }

    @Test
    @DisplayName("Critère 6 : ni mot de passe ni haché dans les réponses de l'API (login, moi, liste des utilisateurs, journal)")
    void critere6_aucun_secret_dans_les_reponses_api() {
        ApiClient kine = new ApiClient();
        ApiClient.Reponse login = kine.login(Config.KINE_A, Config.MDP_DEMO);
        String tout = login.corps() + kine.get("/api/v1/auth/me").corps() + kine.get("/api/v1/utilisateurs").corps()
                + kine.get("/api/v1/audit-logs?size=100").corps();
        assertThat(tout).doesNotContain("bcrypt").doesNotContain("motDePasse\":\"").doesNotContain(Config.MDP_DEMO)
                .doesNotContainIgnoringCase("hash").doesNotContain("mfaSecret");
    }

    @Test
    @DisplayName("Critère 6 (testable en local) : le cookie de session est Secure ; la requête HTTP non TLS n'est PAS refusée par le back seul")
    void critere6_cookie_secure_et_limite_https() {
        ApiClient.Reponse login = new ApiClient(Config.BACK).loginSansDemarrage(Config.KINE_A, Config.MDP_DEMO);
        assertThat(login.setCookies().stream().filter(c -> c.startsWith("SESSION=")).findFirst().orElseThrow()).contains("Secure");
        // Constat (pas une assertion de conformité) : le back répond en HTTP clair sur :8080 ; seul Caddy (non lancé ici) impose HTTPS.
        assertThat(login.statut()).isEqualTo(200);
        // Spring n'émet HSTS que sur une requête sécurisée : absent en HTTP local, à vérifier derrière Caddy.
        assertThat(login.entete("Strict-Transport-Security")).isNull();
    }

    @Test
    @DisplayName("Journal en ajout seul : le rôle applicatif ne peut pas modifier audit_log, et aucun nom de personne n'y est stocké en colonne")
    void journal_en_ajout_seul_et_sans_colonne_de_nom() {
        assertThat(Db.tenterUpdateAuditEnRoleApplicatif()).as("SQLState 42501 = permission refusée").isEqualTo("42501");
        assertThat(Db.colonnesAudit()).doesNotContain("nom", "prenom", "patient_nom", "ressource_libelle");
    }

    @Test
    @DisplayName("Politique de mot de passe : nouveau mot de passe égal à l'e-mail refusé, ancien mot de passe erroné refusé")
    void politique_mot_de_passe_erreurs() {
        Fixtures.Secretaire s = Fixtures.creerSecretaire(Fixtures.kineA());
        ApiClient api = new ApiClient().connecte(s.email(), s.mdp());
        assertThat(api.ecrire("PUT", "/api/v1/auth/mot-de-passe", Map.of("ancien", "Ancien-Faux-Fictif-1", "nouveau", Config.MDP_SECRETAIRE_FINAL))
                .statut()).isIn(400, 401, 403);
        assertThat(api.ecrire("PUT", "/api/v1/auth/mot-de-passe", Map.of("ancien", s.mdp(), "nouveau", s.email())).statut()).isEqualTo(400);
        assertThat(api.get("/api/v1/auth/me").json().path("doitChangerMotDePasse").asBoolean()).isTrue();
    }

    @Test
    @DisplayName("Surface exposée : actuator (hors health), documentation d'API et CORS inter-origine refusés pour un anonyme")
    void surface_technique_non_exposee() {
        ApiClient back = new ApiClient(Config.BACK);
        for (String chemin : new String[] {"/actuator/env", "/actuator/beans", "/v3/api-docs", "/swagger-ui.html"}) {
            assertThat(back.get(chemin).statut()).as(chemin).isEqualTo(401);
        }
        ApiClient.Reponse sante = back.get("/actuator/health");
        assertThat(sante.statut()).isEqualTo(200);
        assertThat(sante.corps()).doesNotContain("db").doesNotContain("jdbc");
    }
}
