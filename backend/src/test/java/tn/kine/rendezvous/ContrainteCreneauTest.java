package tn.kine.rendezvous;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import tn.kine.AbstractIntegrationTest;

/**
 * Preuve d'ADR-022 : la contrainte d'exclusion ex_rendez_vous_creneau, le CHECK fin &gt; debut et les clés étrangères composites de V3,
 * éprouvés en SQL direct (aucune couche Java). Toutes les données sont fictives.
 */
class ContrainteCreneauTest extends AbstractIntegrationTest {

    private static final String EXCLUSION = "23P01";
    private static final String CHECK = "23514";
    private static final String FK = "23503";

    private final JdbcTemplate owner = proprietaire();
    private final JdbcTemplate app = new JdbcTemplate(new DriverManagerDataSource(POSTGRES.getJdbcUrl(), "kine_app", "app-test"));

    private UUID cabinetA;
    private UUID cabinetB;
    private UUID p1;
    private UUID p2;
    private UUID kineB;
    private UUID patientA;
    private UUID patientB;

    @BeforeEach
    void preparer() {
        owner.execute("truncate table audit_log, spring_session_attributes, spring_session, utilisateur, cabinet cascade");
        cabinetA = cabinet("Cabinet A (fictif)");
        cabinetB = cabinet("Cabinet B (fictif)");
        p1 = kine(cabinetA, "p1");
        p2 = kine(cabinetA, "p2");
        kineB = kine(cabinetB, "kb");
        patientA = patient(cabinetA);
        patientB = patient(cabinetB);
    }

    // ---- données ----

    private UUID cabinet(String nom) {
        UUID id = UUID.randomUUID();
        owner.update("insert into cabinet(id, nom) values (?, ?)", id, nom);
        return id;
    }

    private UUID kine(UUID cabinet, String code) {
        UUID id = UUID.randomUUID();
        owner.update("insert into utilisateur(id, cabinet_id, email, nom, mot_de_passe_hash, role) values (?, ?, ?, 'Fictif', 'x', 'KINE')",
                id, cabinet, code + "@example.test");
        return id;
    }

    private UUID patient(UUID cabinet) {
        UUID id = UUID.randomUUID();
        owner.update("insert into patient(id, cabinet_id, nom, prenom, telephone, recherche) values (?, ?, 'Fictif', 'Amel', '00 000 001', 'fictif amel')",
                id, cabinet);
        return id;
    }

    private static OffsetDateTime t(String heure) {
        return OffsetDateTime.of(2026, 12, 9, Integer.parseInt(heure.substring(0, 2)), Integer.parseInt(heure.substring(3, 5)), 0, 0, ZoneOffset.UTC);
    }

    private UUID rdv(JdbcTemplate jdbc, UUID cabinet, UUID patient, UUID praticien, String debut, String fin, String statut) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into rendez_vous(id, cabinet_id, patient_id, praticien_id, debut, fin, statut) values (?, ?, ?, ?, ?, ?, ?)",
                id, cabinet, patient, praticien, t(debut), t(fin), statut);
        return id;
    }

    private UUID rdv(UUID praticien, String debut, String fin) {
        return rdv(owner, cabinetA, patientA, praticien, debut, fin, "PLANIFIE");
    }

    private static String sqlState(Runnable action) {
        try {
            action.run();
        } catch (DataAccessException e) {
            for (Throwable c = e; c != null; c = c.getCause() == c ? null : c.getCause()) {
                if (c instanceof SQLException s) return s.getSQLState();
            }
        }
        return null;
    }

    private void accepte(UUID praticien, String debut, String fin) {
        assertThat(sqlState(() -> rdv(praticien, debut, fin))).as(debut + "-" + fin).isNull();
    }

    private void refuse(UUID praticien, String debut, String fin) {
        assertThat(sqlState(() -> rdv(praticien, debut, fin))).as(debut + "-" + fin).isEqualTo(EXCLUSION);
    }

    // ---- table de cas d'ADR-022 : existant P1 09:00-09:45 ----

    @Test
    void chevauchement_partiel_refuse_adjacence_acceptee() {
        rdv(p1, "09:00", "09:45");
        refuse(p1, "09:30", "10:00");
        accepte(p1, "09:45", "10:15");
        accepte(p1, "08:30", "09:00");
        refuse(p1, "08:45", "09:15");
    }

    @Test
    void inclus_et_englobant_refuses() {
        rdv(p1, "09:00", "09:45");
        refuse(p1, "09:10", "09:20");
        refuse(p1, "08:00", "12:00");
    }

    @Test
    void autre_praticien_accepte_meme_dans_un_autre_cabinet_sur_la_meme_plage() {
        rdv(p1, "09:00", "09:45");
        accepte(p2, "09:30", "10:00");
        // Un autre cabinet avec le MÊME praticien_id est impossible (FK composite fk_rdv_praticien) : on ne peut donc pas prouver par un
        // comportement que cabinet_id compte dans l'exclusion. Ici : un autre cabinet, un autre praticien, la même plage restent acceptés...
        assertThat(sqlState(() -> rdv(owner, cabinetB, patientB, kineB, "09:30", "10:00", "PLANIFIE"))).isNull();
        // ... et la définition de la contrainte porte bien cabinet_id (preuve structurelle, ADR-022).
        assertThat(owner.queryForObject("select pg_get_constraintdef(oid) from pg_constraint where conname = 'ex_rendez_vous_creneau'", String.class))
                .contains("cabinet_id WITH =", "praticien_id WITH =", "WHERE");
    }

    @Test
    void les_check_de_v3_portent_des_noms_explicites() {
        UUID serie = UUID.randomUUID();
        String insertion = "insert into serie_seances(id, cabinet_id, patient_id, praticien_id, nombre, jours_semaine, heure_debut, duree_minutes, date_debut, created_by)"
                + " values (?, ?, ?, ?, ?, 'MONDAY', '09:00', ?, '2026-12-07', ?)";
        assertThat(contrainteViolee(() -> owner.update(insertion, serie, cabinetA, patientA, p1, 31, 30, p1))).isEqualTo("ck_serie_nombre");
        assertThat(contrainteViolee(() -> owner.update(insertion, serie, cabinetA, patientA, p1, 3, 4, p1))).isEqualTo("ck_serie_duree");
        assertThat(contrainteViolee(() -> rdv(p1, "09:30", "09:00"))).isEqualTo("ck_rdv_fin_apres_debut");
        assertThat(contrainteViolee(() -> rdv(owner, cabinetA, patientA, p1, "09:00", "09:30", "INCONNU"))).isEqualTo("ck_rdv_statut");
        assertThat(contrainteViolee(() -> owner.update("update cabinet set duree_seance_defaut_minutes = 4 where id = ?", cabinetA))).isEqualTo("ck_cabinet_duree_defaut");
    }

    private static String contrainteViolee(Runnable action) {
        try {
            action.run();
        } catch (DataAccessException e) {
            return tn.kine.commun.erreur.Contraintes.sql(e).map(tn.kine.commun.erreur.Contraintes::nom).orElse(null);
        }
        return null;
    }

    @Test
    void annule_libere_le_creneau_et_le_retour_a_planifie_est_refuse() {
        UUID ancien = rdv(p1, "09:00", "09:45");
        owner.update("update rendez_vous set statut = 'ANNULE' where id = ?", ancien);
        accepte(p1, "09:00", "09:45");
        assertThat(sqlState(() -> owner.update("update rendez_vous set statut = 'PLANIFIE' where id = ?", ancien))).isEqualTo(EXCLUSION);
    }

    @Test
    void effectue_occupe_et_absent_libere() {
        UUID effectue = rdv(owner, cabinetA, patientA, p1, "09:00", "09:45", "EFFECTUE");
        refuse(p1, "09:30", "10:00");
        owner.update("update rendez_vous set statut = 'ABSENT' where id = ?", effectue);
        accepte(p1, "09:30", "10:00");
    }

    @Test
    void duree_nulle_ou_negative_refusee_par_le_check() {
        assertThat(sqlState(() -> rdv(p1, "09:00", "09:00"))).isEqualTo(CHECK);
        assertThat(sqlState(() -> rdv(p1, "09:30", "09:00"))).isEqualTo(CHECK);
    }

    @Test
    void allonger_la_seance_2_d_une_serie_de_30_a_60_minutes() {
        UUID serie = UUID.randomUUID();
        owner.update("insert into serie_seances(id, cabinet_id, patient_id, praticien_id, nombre, jours_semaine, heure_debut, duree_minutes, date_debut, created_by)"
                + " values (?, ?, ?, ?, 3, 'MONDAY,WEDNESDAY,FRIDAY', '09:00', 30, '2026-12-07', ?)", serie, cabinetA, patientA, p1, p1);
        UUID[] ids = new UUID[3];
        String[][] heures = {{"09:00", "09:30"}, {"10:00", "10:30"}, {"11:00", "11:30"}};
        for (int i = 0; i < 3; i++) {
            ids[i] = UUID.randomUUID();
            owner.update("insert into rendez_vous(id, cabinet_id, patient_id, praticien_id, serie_id, debut, fin, statut) values (?, ?, ?, ?, ?, ?, ?, 'PLANIFIE')",
                    ids[i], cabinetA, patientA, p1, serie, t(heures[i][0]), t(heures[i][1]));
        }
        // libre : accepté (la ligne modifiée ne se compare pas à elle-même)
        assertThat(sqlState(() -> owner.update("update rendez_vous set fin = ? where id = ?", t("11:00"), ids[1]))).isNull();
        // séances 1 et 3 inchangées
        assertThat(owner.queryForObject("select fin from rendez_vous where id = ?", OffsetDateTime.class, ids[1]).toInstant()).isEqualTo(t("11:00").toInstant());
        assertThat(owner.queryForObject("select fin from rendez_vous where id = ?", OffsetDateTime.class, ids[0]).toInstant()).isEqualTo(t("09:30").toInstant());
        assertThat(owner.queryForObject("select fin from rendez_vous where id = ?", OffsetDateTime.class, ids[2]).toInstant()).isEqualTo(t("11:30").toInstant());
    }

    @Test
    void allonger_jusqu_a_un_rendez_vous_a_09_45_est_refuse() {
        UUID s2 = rdv(p1, "09:00", "09:30");
        rdv(p1, "09:45", "10:15");
        assertThat(sqlState(() -> owner.update("update rendez_vous set fin = ? where id = ?", t("10:00"), s2))).isEqualTo(EXCLUSION);
        assertThat(sqlState(() -> owner.update("update rendez_vous set fin = ? where id = ?", t("09:45"), s2))).isNull();
    }

    @Test
    void deux_transactions_concurrentes_sur_le_meme_creneau_une_seule_reussit() throws Exception {
        try (Connection c1 = connexion(); Connection c2 = connexion()) {
            c1.setAutoCommit(false);
            c2.setAutoCommit(false);
            insererBrut(c1);
            CompletableFuture<String> seconde = CompletableFuture.supplyAsync(() -> {
                try {
                    insererBrut(c2); // bloque jusqu'à la fin de la première transaction
                    c2.commit();
                    return "OK";
                } catch (SQLException e) {
                    return e.getSQLState();
                }
            });
            Thread.sleep(500);
            assertThat(seconde.isDone()).as("la seconde transaction attend la première").isFalse();
            c1.commit();
            assertThat(seconde.get(10, TimeUnit.SECONDS)).isEqualTo(EXCLUSION);
        }
        assertThat(owner.queryForObject("select count(*) from rendez_vous", Integer.class)).isEqualTo(1);
    }

    private Connection connexion() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), "kine_owner", "owner-test");
    }

    private void insererBrut(Connection c) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("insert into rendez_vous(id, cabinet_id, patient_id, praticien_id, debut, fin, statut) values (?, ?, ?, ?, ?, ?, 'PLANIFIE')")) {
            ps.setObject(1, UUID.randomUUID());
            ps.setObject(2, cabinetA);
            ps.setObject(3, patientA);
            ps.setObject(4, p1);
            ps.setObject(5, t("14:00"));
            ps.setObject(6, t("14:30"));
            ps.executeUpdate();
        }
    }

    // ---- droits et intégrité multi-cabinet ----

    @Test
    void le_role_applicatif_ne_peut_pas_supprimer_un_rendez_vous_ni_une_serie() {
        UUID id = rdv(p1, "09:00", "09:30");
        assertThatThrownBy(() -> app.update("delete from rendez_vous where id = ?", id)).rootCause().hasMessageContaining("permission denied");
        assertThatThrownBy(() -> app.update("delete from serie_seances where id = ?", id)).rootCause().hasMessageContaining("permission denied");
        // et peut lire, insérer, modifier
        assertThat(app.queryForObject("select count(*) from rendez_vous where id = ?", Integer.class, id)).isEqualTo(1);
        assertThat(sqlState(() -> app.update("update rendez_vous set statut = 'ANNULE' where id = ?", id))).isNull();
        assertThat(sqlState(() -> rdv(app, cabinetA, patientA, p1, "10:00", "10:30", "PLANIFIE"))).isNull();
    }

    @Test
    void praticien_ou_patient_d_un_autre_cabinet_refuse_par_la_cle_etrangere_composite() {
        assertThat(sqlState(() -> rdv(owner, cabinetA, patientA, kineB, "09:00", "09:30", "PLANIFIE"))).isEqualTo(FK);
        assertThat(sqlState(() -> rdv(owner, cabinetA, patientB, p1, "09:00", "09:30", "PLANIFIE"))).isEqualTo(FK);
    }

    @Test
    void serie_d_un_autre_cabinet_refusee_et_bornes_de_duree_de_serie() {
        assertThat(sqlState(() -> owner.update("insert into serie_seances(id, cabinet_id, patient_id, praticien_id, nombre, jours_semaine, heure_debut, duree_minutes, date_debut, created_by)"
                + " values (?, ?, ?, ?, 3, 'MONDAY', '09:00', 30, '2026-12-07', ?)", UUID.randomUUID(), cabinetA, patientA, kineB, p1))).isEqualTo(FK);
        for (int duree : new int[] {4, 481}) {
            assertThat(sqlState(() -> owner.update("insert into serie_seances(id, cabinet_id, patient_id, praticien_id, nombre, jours_semaine, heure_debut, duree_minutes, date_debut, created_by)"
                    + " values (?, ?, ?, ?, 3, 'MONDAY', '09:00', ?, '2026-12-07', ?)", UUID.randomUUID(), cabinetA, patientA, p1, duree, p1))).as("durée " + duree).isEqualTo(CHECK);
        }
    }

    @Test
    void duree_par_defaut_du_cabinet_a_30_et_bornee() {
        assertThat(owner.queryForObject("select duree_seance_defaut_minutes from cabinet where id = ?", Integer.class, cabinetA)).isEqualTo(30);
        assertThat(sqlState(() -> owner.update("update cabinet set duree_seance_defaut_minutes = 4 where id = ?", cabinetA))).isEqualTo(CHECK);
        assertThat(sqlState(() -> owner.update("update cabinet set duree_seance_defaut_minutes = 481 where id = ?", cabinetA))).isEqualTo(CHECK);
        assertThat(sqlState(() -> owner.update("update cabinet set duree_seance_defaut_minutes = 480 where id = ?", cabinetA))).isNull();
    }
}
