package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.ClientHttp;

/**
 * S6a T2 : ouverture concurrente et ORDRE DES VERROUX déterministes (plan 3.7, leçon M-1). Ordre global : praticien, PEC, rendez-vous, encaissement,
 * compteur. L'ouverture d'une séance AVEC PEC prend la PEC en {@code FOR UPDATE} PUIS le rendez-vous en {@code FOR SHARE}. Les attentes sont
 * observées dans pg_locks / pg_stat_activity, jamais supposées par une pause. Données fictives.
 */
class EncaissementConcurrenceTest extends FacturationTestBase {

    private final JdbcTemplate supervision = new JdbcTemplate(
            new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword()));

    private static Connection connexionProprietaire() throws SQLException {
        Connection c = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "kine_owner", "owner-test");
        c.setAutoCommit(false);
        return c;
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

    private int enAttenteDeVerrou() {
        Integer n = supervision.queryForObject("select count(*) from pg_locks where not granted", Integer.class);
        return n == null ? 0 : n;
    }

    private void attendreUneAttente(CompletableFuture<?> requete, String raison) throws Exception {
        long limite = System.currentTimeMillis() + 20_000;
        while (enAttenteDeVerrou() == 0) {
            assertThat(requete.isDone()).as(raison).isFalse();
            assertThat(System.currentTimeMillis()).as("aucune attente de verrou observée").isLessThan(limite);
            Thread.sleep(25);
        }
        assertThat(requete.isDone()).isFalse();
    }

    /** Vrai si la ligne est verrouillée par une autre transaction (FOR UPDATE NOWAIT échoue en 55P03). */
    private boolean ligneVerrouillee(String table, UUID id) throws SQLException {
        try (Connection c = connexionProprietaire(); PreparedStatement ps = c.prepareStatement("select id from " + table + " where id = ? for update nowait")) {
            ps.setObject(1, id);
            ps.executeQuery().close();
            return false;
        } catch (SQLException e) {
            assertThat(e.getSQLState()).isEqualTo("55P03");
            return true;
        }
    }

    @Test
    void ouvrir_une_seance_avec_pec_prend_la_pec_puis_attend_le_rendez_vous_ordre_pec_rendez_vous() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecCreee(kine, pec(patient));
        UUID rdv = seanceEffectueeAvecPec(kine, patient, pec, "2026-12-07", "09:00");
        long deadlocksAvant = supervision.queryForObject("select deadlocks from pg_stat_database where datname = current_database()", Long.class);

        try (Connection proprietaire = connexionProprietaire()) {
            try (PreparedStatement ps = proprietaire.prepareStatement("select id from rendez_vous where id = ? for update")) {
                ps.setObject(1, rdv);
                ps.executeQuery().close(); // un autre flux tient le rendez-vous (sans commit)
            }
            CompletableFuture<ResultActions> requete = asynchrone(() -> ouvrir(kine, rdv, 26_500L));
            attendreUneAttente(requete, "l'ouverture doit attendre le rendez-vous au lieu d'aboutir");
            assertThat(ligneVerrouillee("prise_en_charge", pec)).as("la PEC est déjà verrouillée AVANT le rendez-vous").isTrue();
            proprietaire.commit();
            requete.get(30, TimeUnit.SECONDS).andExpect(status().isCreated());
        }
        assertThat(compter("select count(*) from encaissement")).isEqualTo(1);
        assertThat(supervision.queryForObject("select deadlocks from pg_stat_database where datname = current_database()", Long.class))
                .as("aucun interblocage détecté par PostgreSQL").isEqualTo(deadlocksAvant);
    }

    private boolean uneRequeteAttendUnVerrou() {
        Integer n = supervision.queryForObject("select count(*) from pg_stat_activity where wait_event_type = 'Lock'", Integer.class);
        return n != null && n > 0;
    }

    @Test
    void la_pec_de_la_seance_change_entre_les_deux_lectures_409_version_conflict_et_rien_n_est_ecrit() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecCreee(kine, pec(patient));
        UUID rdv = seanceEffectueeAvecPec(kine, patient, pec, "2026-12-07", "09:00");

        try (Connection proprietaire = connexionProprietaire()) {
            try (PreparedStatement ps = proprietaire.prepareStatement("select id from prise_en_charge where id = ? for update")) {
                ps.setObject(1, pec);
                ps.executeQuery().close(); // le propriétaire tient la PEC : l'API a déjà lu la séance (rattachée à cette PEC) et attend
            }
            CompletableFuture<ResultActions> requete = asynchrone(() -> ouvrir(kine, rdv, 26_500L));
            long limite = System.currentTimeMillis() + 20_000;
            while (!uneRequeteAttendUnVerrou()) {
                assertThat(requete.isDone()).as("l'ouverture doit attendre la PEC verrouillée").isFalse();
                assertThat(System.currentTimeMillis()).as("aucune attente de verrou (wait_event_type = Lock) observée").isLessThan(limite);
                Thread.sleep(25);
            }
            try (PreparedStatement ps = proprietaire.prepareStatement("update rendez_vous set pec_id = null where id = ?")) {
                ps.setObject(1, rdv);
                assertThat(ps.executeUpdate()).isEqualTo(1); // la séance est détachée de la PEC entre les deux lectures de l'API
            }
            proprietaire.commit();
            requete.get(30, TimeUnit.SECONDS).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));
        }
        assertThat(compter("select count(*) from encaissement")).isZero();
        assertThat(compterAudit(cabinetA.id(), "CREATE_ENCAISSEMENT")).isZero();
    }

    @Test
    void ouvrir_une_seance_sans_pec_ne_verrouille_aucune_pec() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecCreee(kine, pec(patient)); // une PEC existe pour ce patient, mais la séance n'y est pas rattachée
        UUID rdv = seanceEffectuee(kine, patient, "2026-12-07", "09:00");
        try (Connection proprietaire = connexionProprietaire()) {
            try (PreparedStatement ps = proprietaire.prepareStatement("select id from rendez_vous where id = ? for update")) {
                ps.setObject(1, rdv);
                ps.executeQuery().close();
            }
            CompletableFuture<ResultActions> requete = asynchrone(() -> ouvrir(kine, rdv, 26_500L));
            attendreUneAttente(requete, "l'ouverture doit attendre le rendez-vous");
            assertThat(ligneVerrouillee("prise_en_charge", pec)).isFalse();
            proprietaire.commit();
            requete.get(30, TimeUnit.SECONDS).andExpect(status().isCreated());
        }
    }

    @Test
    void ouverture_perdante_de_la_course_sur_l_unicite_est_ramenee_a_200_avec_l_id_du_gagnant_deterministe() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patient(kine, "Sami");
        UUID rdv = seanceEffectuee(kine, patient, "2026-12-07", "09:00");
        UUID gagnant = UUID.randomUUID();
        try (Connection concurrent = connexionProprietaire()) {
            try (PreparedStatement ps = concurrent.prepareStatement("insert into encaissement (id, cabinet_id, rendez_vous_id, patient_id, hors_accord,"
                    + " tarif_total_millimes, part_cnam_millimes, reste_a_charge_millimes, statut) values (?, ?, ?, ?, false, 26500, 0, 26500, 'OUVERTE')")) {
                ps.setObject(1, gagnant);
                ps.setObject(2, cabinetA.id());
                ps.setObject(3, rdv);
                ps.setObject(4, patient);
                ps.executeUpdate(); // le « gagnant » a inséré mais pas encore validé : invisible pour l'API
            }
            CompletableFuture<ResultActions> requete = asynchrone(() -> ouvrir(kine, rdv, 26_500L));
            attendreUneAttente(requete, "l'insertion de l'API doit attendre le gagnant sur ux_encaissement_rdv");
            concurrent.commit();
            requete.get(30, TimeUnit.SECONDS).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(gagnant.toString()));
        }
        assertThat(compter("select count(*) from encaissement")).isEqualTo(1);
        assertThat(compterAudit(cabinetA.id(), "CREATE_ENCAISSEMENT")).as("le perdant n'a rien créé").isZero();
    }

    @Test
    void deux_ouvertures_simultanees_donnent_une_seule_ligne_un_201_et_un_200() throws Exception {
        ClientHttp kineA = connecte(KINE_A);
        ClientHttp kineAbis = connecte(KINE_A);
        UUID rdv = seanceEffectuee(kineA, patient(kineA, "Sami"), "2026-12-07", "09:00");
        CountDownLatch depart = new CountDownLatch(1);
        List<CompletableFuture<ResultActions>> envois = new ArrayList<>();
        for (ClientHttp c : List.of(kineA, kineAbis)) {
            envois.add(asynchrone(() -> {
                depart.await();
                return ouvrir(c, rdv, 26_500L);
            }));
        }
        depart.countDown();
        List<Integer> codes = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        for (CompletableFuture<ResultActions> f : envois) {
            ResultActions r = f.get(60, TimeUnit.SECONDS);
            codes.add(r.andReturn().getResponse().getStatus());
            ids.add(lire(r, "$.id"));
        }
        assertThat(codes).containsExactlyInAnyOrder(200, 201);
        assertThat(ids.get(0)).isEqualTo(ids.get(1));
        assertThat(compter("select count(*) from encaissement")).isEqualTo(1);
    }
}
