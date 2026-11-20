package tests;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.AuditPage;
import pages.ChangerMotDePassePage;
import pages.ConnexionPage;
import pages.ShellPage;
import support.ApiClient;
import support.Config;
import support.Db;
import support.E2EBase;
import support.Fixtures;
import support.JarRunner;

/** Re-recette de S1 après les corrections de la revue (B-1, B-2, B-3, mineurs 2 et 8, M-6, accessibilité). */
class RevueS1E2E extends E2EBase {

    @Test
    @DisplayName("B-2 : 5 anciens mots de passe faux au changement de mot de passe verrouillent le compte, la session est révoquée, le login est refusé")
    void b2_cinq_anciens_mots_de_passe_faux_verrouillent_le_compte() {
        Fixtures.Secretaire s = Fixtures.creerSecretaireActive(Fixtures.kineA());
        ApiClient api = new ApiClient().connecte(s.email(), s.mdp());
        String cookie = api.cookie("SESSION");
        long echecsAvant = Db.compterAudit(s.email(), "LOGIN_ECHEC");

        for (int i = 1; i <= 4; i++) {
            ApiClient.Reponse r = api.ecrire("PUT", "/api/v1/auth/mot-de-passe", Map.of("ancien", "Faux-Ancien-" + i, "nouveau", "Nouveau-Fictif-2026-x"));
            assertThat(r.statut()).as("echec " + i).isEqualTo(400);
        }
        assertThat(Db.compterAudit(s.email(), "COMPTE_VERROUILLE")).isZero();
        // 5e échec : verrou
        ApiClient.Reponse cinquieme = api.ecrire("PUT", "/api/v1/auth/mot-de-passe", Map.of("ancien", "Faux-Ancien-5", "nouveau", "Nouveau-Fictif-2026-x"));
        assertThat(cinquieme.statut()).isIn(400, 401, 403, 423);
        assertThat(Db.compterAudit(s.email(), "LOGIN_ECHEC") - echecsAvant).isEqualTo(5);
        assertThat(Db.compterAudit(s.email(), "COMPTE_VERROUILLE")).isEqualTo(1);

        // session révoquée : 401 ensuite, et la ligne de session a disparu
        assertThat(api.get("/api/v1/auth/me").statut()).isEqualTo(401);
        assertThat(Db.compterSessions(cookie)).isZero();

        // le bon mot de passe est refusé (compte verrouillé), même message qu'un échec ordinaire
        ConnexionPage page = new ConnexionPage(driver).ouvrir();
        page.soumettre(s.email(), s.mdp());
        assertThat(page.messageErreur()).contains("Identifiants invalides");
        assertThat(page.chemin()).startsWith("/connexion");
        assertThat(new ApiClient().login(s.email(), s.mdp()).statut()).isEqualTo(401);
    }

    @Test
    @DisplayName("B-2 (erreur) : par l'écran de changement de mot de passe, un ancien mot de passe faux affiche une erreur, compte 1 échec et ne verrouille pas")
    void b2_ecran_ancien_mot_de_passe_faux_message_et_pas_de_verrou_immediat() {
        Fixtures.Secretaire s = Fixtures.creerSecretaire(Fixtures.kineA());
        new ConnexionPage(driver).ouvrir().soumettre(s.email(), s.mdp());
        ChangerMotDePassePage p = new ChangerMotDePassePage(driver).attendreAffichee();
        p.soumettre("Faux-Ancien-Fictif-1", "Secretaire-Fictif-2026");
        assertThat(p.messageErreur()).isNotBlank();
        assertThat(Db.compterAudit(s.email(), "LOGIN_ECHEC")).isEqualTo(1);
        assertThat(Db.compterAudit(s.email(), "COMPTE_VERROUILLE")).isZero();
    }

    @Test
    @DisplayName("Mineur 2 : journal avec début après la fin : 400 VALIDATION_ERROR sur 'to' (OUT_OF_RANGE), erreur affichée, aucun READ_AUDIT")
    void mineur2_from_apres_to_400() {
        ApiClient kine = Fixtures.kineA();
        long lecturesAvant = Db.compterAudit(Config.KINE_A, "READ_AUDIT");
        ApiClient.Reponse r = kine.get("/api/v1/audit-logs?from=2026-12-01&to=2026-11-01");
        assertThat(r.statut()).isEqualTo(400);
        assertThat(r.code()).isEqualTo("VALIDATION_ERROR");
        assertThat(r.corps()).contains("\"to\"").contains("OUT_OF_RANGE");
        assertThat(Db.compterAudit(Config.KINE_A, "READ_AUDIT")).isEqualTo(lecturesAvant);
        // bornes égales : valide
        assertThat(kine.get("/api/v1/audit-logs?from=2026-11-01&to=2026-11-01").statut()).isEqualTo(200);

        // interface : l'erreur est affichée, aucune ligne
        AuditPage audit = new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO).ouvrirAudit();
        audit.filtrerDates("2026-12-01", "2026-11-01");
        assertThat(audit.erreur()).isNotBlank();
    }

    @Test
    @DisplayName("Mineur 2 (interface) : un filtre de dates invalide ne laisse pas affichées les lignes de la requête précédente")
    void mineur2_interface_pas_de_lignes_obsoletes_a_cote_de_l_erreur() {
        AuditPage audit = new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO).ouvrirAudit();
        audit.filtrerDates("2026-12-01", "2026-11-01");
        assertThat(audit.erreur()).isNotBlank();
        assertThat(audit.nombreLignes()).as("lignes de la requête précédente encore affichées à côté de l'erreur").isZero();
    }

    @Test
    @DisplayName("B-3 : l'onboarding fonctionne alors que le back tourne (sans --server.port=0) et crée un cabinet utilisable, isolé des cabinets A et B")
    void b3_onboarding_avec_le_back_en_marche_cree_un_cabinet_utilisable() {
        assertThat(new ApiClient().get("/api/v1/config").statut()).as("le back tourne").isEqualTo(200);
        String email = Fixtures.emailUnique("kine-c");
        JarRunner.Resultat r = JarRunner.onboarding("demo", "Cabinet C Fictif", email, "Charlie", "Kine");
        assertThat(r.delaiDepasse()).isFalse();
        assertThat(r.sortie()).doesNotContain("already in use").doesNotContain("Web server failed");
        assertThat(r.code()).as(r.sortie()).isZero();
        String mdpTemp = r.motDePasseTemporaire();
        assertThat(mdpTemp).isNotBlank();
        assertThat(new ApiClient().get("/api/v1/config").statut()).isEqualTo(200);

        // premier login : mot de passe à changer
        ApiClient api = new ApiClient();
        assertThat(api.login(email, mdpTemp).statut()).isEqualTo(200);
        assertThat(api.get("/api/v1/utilisateurs").statut()).isEqualTo(403);
        assertThat(api.ecrire("PUT", "/api/v1/auth/mot-de-passe", Map.of("ancien", mdpTemp, "nouveau", Config.MDP_KINE_B)).statut()).isEqualTo(204);

        // cabinet utilisable par l'écran : menus du kiné
        ShellPage shell = new ConnexionPage(driver).ouvrir().seConnecter(email, Config.MDP_KINE_B);
        assertThat(shell.menuUtilisateursPresent()).isTrue();
        assertThat(shell.menuAuditPresent()).isTrue();
        ApiClient c = new ApiClient().connecte(email, Config.MDP_KINE_B);
        var utilisateurs = c.get("/api/v1/utilisateurs").json();
        assertThat(utilisateurs).hasSize(1);
        assertThat(utilisateurs.get(0).path("email").asText()).isEqualToIgnoringCase(email);
        assertThat(Db.cabinetDe(email)).isNotEqualTo(Db.cabinetDe(Config.KINE_A)).isNotEqualTo(Db.cabinetDe(Config.KINE_B));
        // sa propre secrétaire ne se mélange pas aux autres cabinets
        Fixtures.Secretaire sec = Fixtures.creerSecretaire(c);
        assertThat(Fixtures.kineA().get("/api/v1/utilisateurs").corps()).doesNotContain(sec.email()).doesNotContain(email);
        assertThat(c.get("/api/v1/utilisateurs").corps()).doesNotContain(Config.KINE_A).doesNotContain(Config.SECRETAIRE_A).doesNotContain(Config.KINE_B);
    }

    @Test
    @DisplayName("B-1 (erreur) : un KINE_ENV inconnu sans clés fait échouer le démarrage et ne crée rien")
    void b1_kine_env_inconnu_echoue_au_demarrage() {
        for (String env : List.of("Production", "prd", "")) {
            String email = Fixtures.emailUnique("kine-env");
            JarRunner.Resultat r = JarRunner.onboarding(env, "Cabinet Env Fictif", email, "Env", "Test");
            assertThat(r.delaiDepasse()).isFalse();
            assertThat(r.code()).as("KINE_ENV='" + env + "' : " + r.sortie()).isNotZero();
            assertThat(r.motDePasseTemporaire()).isNull();
            assertThat(new ApiClient().login(email, "Nimporte-Quoi-Fictif-1").statut()).isEqualTo(401);
        }
    }

    @Test
    @DisplayName("Mineur 8 : création concurrente du même e-mail : une seule réussit (201), les autres reçoivent 409, jamais de 500")
    void mineur8_creation_concurrente_du_meme_email_409() throws Exception {
        String email = Fixtures.emailUnique("concurrent");
        int n = 6;
        List<ApiClient> clients = new ArrayList<>();
        for (int i = 0; i < n; i++) clients.add(Fixtures.kineA());
        ExecutorService pool = Executors.newFixedThreadPool(n);
        try {
            CountDownLatch depart = new CountDownLatch(1);
            List<Future<Integer>> futurs = new ArrayList<>();
            for (ApiClient k : clients) {
                Callable<Integer> t = () -> {
                    depart.await();
                    return k.ecrire("POST", "/api/v1/utilisateurs", Map.of("email", email, "nom", "Concurrent", "prenom", "Test",
                            "role", "SECRETAIRE", "motDePasseTemporaire", Config.MDP_TEMPORAIRE)).statut();
                };
                futurs.add(pool.submit(t));
            }
            depart.countDown();
            List<Integer> statuts = new ArrayList<>();
            for (Future<Integer> f : futurs) statuts.add(f.get());
            assertThat(statuts).as("statuts " + statuts).doesNotContain(500);
            assertThat(statuts.stream().filter(s -> s == 201).count()).isEqualTo(1);
            assertThat(statuts.stream().filter(s -> s == 409).count()).isEqualTo(n - 1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("M-6 : le bouton de langue arabe est absent sur la connexion et dans le shell tant que l'arabe n'est pas traduit")
    void m6_bouton_arabe_absent() {
        ConnexionPage c = new ConnexionPage(driver).ouvrir();
        assertThat(c.boutonArabePresent()).isFalse();
        assertThat(c.boutonFrancaisPresent()).isFalse();
        ShellPage shell = c.seConnecter(Config.KINE_A, Config.MDP_DEMO);
        assertThat(shell.boutonBasculeLanguePresent()).isFalse();
    }

    @Test
    @DisplayName("Bandeau DONNÉES FICTIVES visible sur la connexion et dans l'application connectée")
    void bandeau_fictif_sur_la_connexion_et_connecte() {
        ConnexionPage c = new ConnexionPage(driver).ouvrir();
        assertThat(c.bandeauFictifAffiche()).isTrue();
        assertThat(c.bandeauFictifTexte().toUpperCase()).contains("FICTIVES");
        c.seConnecter(Config.KINE_A, Config.MDP_DEMO);
        assertThat(c.bandeauFictifAffiche()).isTrue();
    }

    @Test
    @DisplayName("Accessibilité : un seul repère <main> par page (connexion, accueil, utilisateurs, journal)")
    void repere_main_unique() {
        ConnexionPage c = new ConnexionPage(driver).ouvrir();
        ShellPage shell = new ShellPage(driver);
        assertThat(shell.nombreReperesMain()).as("connexion").isEqualTo(1);
        shell = c.seConnecter(Config.KINE_A, Config.MDP_DEMO);
        shell.attendreCharge();
        assertThat(shell.mainContientAgenda()).as("la page d'arrivée (agenda depuis S3) est dans <main>").isTrue();
        assertThat(shell.nombreReperesMain()).as("accueil").isEqualTo(1);
        shell.ouvrirUtilisateurs();
        assertThat(shell.nombreReperesMain()).as("utilisateurs").isEqualTo(1);
        shell.ouvrirAudit();
        assertThat(shell.nombreReperesMain()).as("journal").isEqualTo(1);
    }
}
