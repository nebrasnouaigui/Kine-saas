package tn.kine.priseencharge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;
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
 * Plan S4, test 39 (leçon M-1 de S3) : ordre des verrous DÉTERMINISTE, praticien puis PEC. Une connexion propriétaire tient la ligne de la PEC
 * ({@code FOR UPDATE}, sans commit) ; la requête ABSENT vers EFFECTUE doit attendre (wait_event_type = 'Lock') ET avoir déjà pris le verrou
 * praticien (une seconde connexion échoue en {@code FOR UPDATE NOWAIT}, 55P03). Accord et rattachement de série n'en prennent JAMAIS. Le
 * compteur de deadlocks de PostgreSQL (et non le filet 40P01 -> 409) prouve l'absence d'interblocage. Données fictives.
 */
class VerrouPecPraticienTest extends PecTestBase {

    private final JdbcTemplate supervision = new JdbcTemplate(
            new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword()));

    private Connection tenirLaPec(UUID pec) throws SQLException {
        Connection c = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "kine_owner", "owner-test");
        c.setAutoCommit(false);
        try (PreparedStatement ps = c.prepareStatement("select id from prise_en_charge where id = ? for update")) {
            ps.setObject(1, pec);
            ps.executeQuery().close();
        }
        return c;
    }

    /** Vrai si le praticien est déjà verrouillé par une autre transaction (FOR UPDATE NOWAIT échoue en 55P03). */
    private boolean praticienVerrouille() throws SQLException {
        try (Connection c = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "kine_owner", "owner-test")) {
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement("select id from utilisateur where id = ? and cabinet_id = ? for update nowait")) {
                ps.setObject(1, kineA.id());
                ps.setObject(2, cabinetA.id());
                ps.executeQuery().close();
                return false;
            } catch (SQLException e) {
                assertThat(e.getSQLState()).isEqualTo("55P03");
                return true;
            } finally {
                c.rollback();
            }
        }
    }

    private int enAttenteDeVerrou() {
        return supervision.queryForObject("select count(*) from pg_stat_activity where datname = current_database() and wait_event_type = 'Lock'", Integer.class);
    }

    private long deadlocks() {
        return supervision.queryForObject("select deadlocks from pg_stat_database where datname = current_database()", Long.class);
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

    private void attendreLeVerrou(CompletableFuture<ResultActions> requete) throws Exception {
        long limite = System.currentTimeMillis() + 15_000;
        while (enAttenteDeVerrou() == 0) {
            assertThat(requete.isDone()).as("la requête doit attendre le verrou de la PEC au lieu d'aboutir").isFalse();
            assertThat(System.currentTimeMillis()).as("la requête n'attend pas le verrou").isLessThan(limite);
            Thread.sleep(50);
        }
        assertThat(requete.isDone()).isFalse();
    }

    @Test
    void absent_vers_effectue_prend_le_praticien_puis_attend_la_pec() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecCreee(kine, pec(patient));
        List<UUID> rdvs = serieAvecPec(kine, patient, pec, 1);
        statut(kine, rdvs.get(0), "ABSENT", false).andExpect(status().isOk());
        long version = versionRdv(rdvs.get(0));
        try (Connection proprietaire = tenirLaPec(pec)) {
            CompletableFuture<ResultActions> requete = asynchrone(() -> kine.put(RDV + "/" + rdvs.get(0) + "/statut",
                    Map.of("statut", "EFFECTUE", "version", version)));
            attendreLeVerrou(requete);
            assertThat(praticienVerrouille()).as("le praticien est pris AVANT la PEC (ordre praticien, PEC)").isTrue();
            proprietaire.commit();
            requete.get(20, TimeUnit.SECONDS).andExpect(status().isOk());
        }
        assertThat(sql("select statut from rendez_vous where id = ?", rdvs.get(0))).isEqualTo("EFFECTUE");
    }

    @Test
    void planifie_vers_effectue_n_a_pas_besoin_du_praticien() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecCreee(kine, pec(patient));
        List<UUID> rdvs = serieAvecPec(kine, patient, pec, 1);
        long version = versionRdv(rdvs.get(0));
        try (Connection proprietaire = tenirLaPec(pec)) {
            CompletableFuture<ResultActions> requete = asynchrone(() -> kine.put(RDV + "/" + rdvs.get(0) + "/statut",
                    Map.of("statut", "EFFECTUE", "version", version)));
            attendreLeVerrou(requete);
            assertThat(praticienVerrouille()).isFalse();
            proprietaire.commit();
            requete.get(20, TimeUnit.SECONDS).andExpect(status().isOk());
        }
    }

    @Test
    void accord_et_rattachement_de_serie_ne_prennent_jamais_le_verrou_praticien() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecCreee(kine, pec(patient));
        List<UUID> sansPec = serieSansPec(kine, patient, 2, "2027-01-04");
        UUID serie = serieIdDe(sansPec.get(0));
        long version = versionPec(pec);
        try (Connection proprietaire = tenirLaPec(pec)) {
            CompletableFuture<ResultActions> accord = asynchrone(() -> kine.post(PEC + "/" + pec + "/accord",
                    Map.of("decision", "ACCORDEE", "nbAutorisees", 8, "version", version)));
            attendreLeVerrou(accord);
            assertThat(praticienVerrouille()).isFalse();
            proprietaire.commit();
            accord.get(20, TimeUnit.SECONDS).andExpect(status().isOk());
        }
        try (Connection proprietaire = tenirLaPec(pec)) {
            CompletableFuture<ResultActions> rattachement = asynchrone(() -> rattacherSerie(kine, pec, serie, false));
            attendreLeVerrou(rattachement);
            assertThat(praticienVerrouille()).isFalse();
            proprietaire.commit();
            rattachement.get(20, TimeUnit.SECONDS).andExpect(status().isOk());
        }
    }

    @Test
    void operations_concurrentes_sur_la_meme_pec_et_le_meme_praticien_sans_interblocage() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecCreee(kine, pec(patient));
        accord(kine, pec, "ACCORDEE", 10).andExpect(status().isOk());
        List<UUID> avecPec = serieAvecPec(kine, patient, pec, 3);
        statut(kine, avecPec.get(0), "ABSENT", false).andExpect(status().isOk());
        List<UUID> sansPec = serieSansPec(kine, patient, 2, "2027-01-04");
        long avant = deadlocks();
        ClientHttp c1 = connecte(KINE_A);
        ClientHttp c2 = connecte(KINE_A);
        ClientHttp c3 = connecte(KINE_A);
        ClientHttp c4 = connecte(KINE_A);
        long vRdv = versionRdv(avecPec.get(0));
        long vPec = versionPec(pec);
        UUID serie = serieIdDe(sansPec.get(0));
        var f1 = asynchrone(() -> c1.put(RDV + "/" + avecPec.get(0) + "/statut", Map.of("statut", "EFFECTUE", "version", vRdv)));
        var f2 = asynchrone(() -> c2.post(PEC + "/" + pec + "/accord", Map.of("decision", "ACCORDEE", "nbAutorisees", 9, "version", vPec)));
        var f3 = asynchrone(() -> rattacherSerie(c3, pec, serie, false));
        var f4 = asynchrone(() -> creerSerie(c4, avec(serie(patient, 1, "TUESDAY", "15:00", "2027-03-02"), "pecId", pec.toString())));
        int s1 = f1.get(60, TimeUnit.SECONDS).andReturn().getResponse().getStatus();
        int s2 = f2.get(60, TimeUnit.SECONDS).andReturn().getResponse().getStatus();
        int s3 = f3.get(60, TimeUnit.SECONDS).andReturn().getResponse().getStatus();
        int s4 = f4.get(60, TimeUnit.SECONDS).andReturn().getResponse().getStatus();
        // aucune de ces quatre opérations ne partage de version : aucune ne peut perdre la course sur un 409 de version
        assertThat(List.of(s1, s2, s3)).as("EFFECTUE, accord et rattachement").containsOnly(200);
        assertThat(s4).as("création de la série avec pecId").isEqualTo(201);
        assertThat(deadlocks()).as("aucun deadlock PostgreSQL (le filet 40P01 de Contraintes le masquerait en 409)").isEqualTo(avant);
        // compteurs cohérents : exactement un rendez-vous EFFECTUE, le rattachement a pris les 2 séances libres, et la PEC les compte exactement
        assertThat(compter("select count(*) from rendez_vous where pec_id = ? and statut = 'EFFECTUE'", pec)).isEqualTo(1);
        assertThat(compter("select count(*) from rendez_vous where pec_id is null and serie_id = ?", serie)).isZero();
        assertThat(compter("select count(*) from rendez_vous where pec_id = ?", pec)).isEqualTo(3 + 2 + 1);
        lirePec(kine, pec).andExpect(status().isOk()).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.compteurs.faites").value(1))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.compteurs.horsAccord").value(0));
    }
}
