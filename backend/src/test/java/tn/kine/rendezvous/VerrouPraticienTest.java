package tn.kine.rendezvous;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.ClientHttp;

/**
 * Preuve déterministe (revue S3, M-1) que le verrou praticien est pris : une connexion propriétaire tient un verrou de ligne sur le
 * praticien sans commit. La création de série et le déplacement de rendez-vous doivent attendre (wait_event_type = 'Lock') puis aboutir
 * après le commit ; la simulation ne verrouille rien. Sans cela, le filet 40P01/40001 -> 409 ferait passer les tests de course même si
 * le verrou disparaissait.
 *
 * <p>Le verrou du test est FOR NO KEY UPDATE et non FOR UPDATE : les insertions de rendez-vous prennent FOR KEY SHARE sur le praticien
 * (clé étrangère) et seraient bloquées par un FOR UPDATE même sans verrou applicatif, ce qui rendrait le test aveugle. FOR NO KEY UPDATE
 * entre en conflit avec le verrou applicatif (écriture) mais pas avec les contrôles de clé étrangère. Données fictives.
 */
class VerrouPraticienTest extends AgendaTestBase {

    private static final String SIMULATION = "/api/v1/series/simulation";

    private final JdbcTemplate supervision = new JdbcTemplate(
            new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword()));

    private Connection verrouiller() throws SQLException {
        Connection c = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "kine_owner", "owner-test");
        c.setAutoCommit(false);
        try (PreparedStatement ps = c.prepareStatement("select id from utilisateur where id = ? and cabinet_id = ? for no key update")) {
            ps.setObject(1, kineA.id());
            ps.setObject(2, cabinetA.id());
            ps.executeQuery().close();
        }
        return c;
    }

    private int enAttenteDeVerrou() {
        return supervision.queryForObject("select count(*) from pg_stat_activity where datname = current_database() and wait_event_type = 'Lock'", Integer.class);
    }

    private static <T> CompletableFuture<T> asynchrone(Callable<T> tache) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return tache.call();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
    }

    /** La requête doit attendre le verrou tant que la connexion propriétaire n'a pas committé, puis aboutir. */
    private void bloqueePuisAboutit(Connection proprietaire, CompletableFuture<ResultActions> requete, int statutAttendu) throws Exception {
        long limite = System.currentTimeMillis() + 15_000;
        while (enAttenteDeVerrou() == 0) {
            assertThat(requete.isDone()).as("la requête doit attendre le verrou praticien au lieu d'aboutir").isFalse();
            assertThat(System.currentTimeMillis()).as("la requête n'attend pas le verrou").isLessThan(limite);
            Thread.sleep(50);
        }
        assertThat(requete.isDone()).isFalse();
        proprietaire.commit();
        requete.get(20, TimeUnit.SECONDS).andExpect(status().is(statutAttendu));
    }

    @Test
    void la_creation_de_serie_attend_le_verrou_du_praticien_puis_aboutit() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID patient = patient(sec, "Amel");
        try (Connection proprietaire = verrouiller()) {
            CompletableFuture<ResultActions> requete = asynchrone(() -> creerSerie(sec, serie(patient, 1, "MONDAY", "09:00", "2026-12-07")));
            bloqueePuisAboutit(proprietaire, requete, 201);
        }
        assertThat(nombreRendezVous()).isEqualTo(1);
    }

    @Test
    void la_simulation_ne_prend_aucun_verrou() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID patient = patient(sec, "Amel");
        try (Connection proprietaire = verrouiller()) {
            CompletableFuture<ResultActions> requete = asynchrone(() -> sec.post(SIMULATION, serie(patient, 3, LUN_MER_VEN, "09:00", "2026-12-07")));
            requete.get(10, TimeUnit.SECONDS).andExpect(status().isOk());
            assertThat(enAttenteDeVerrou()).isZero();
            proprietaire.rollback();
        }
        assertThat(nombreRendezVous()).isZero();
    }

    @Test
    void le_deplacement_attend_le_verrou_du_praticien_puis_aboutit() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID patient = patient(sec, "Amel");
        UUID rdv = rendezVousUnique(sec, patient, "2026-12-07", "09:00", null);
        try (Connection proprietaire = verrouiller()) {
            Map<String, Object> corps = new LinkedHashMap<>();
            corps.put("debut", "2026-12-07T10:00:00Z");
            corps.put("version", 0);
            CompletableFuture<ResultActions> requete = asynchrone(() -> sec.patch(RDV + "/" + rdv, corps));
            bloqueePuisAboutit(proprietaire, requete, 200);
        }
    }
}
