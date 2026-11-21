package tn.kine.priseencharge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tn.kine.rendezvous.AgendaTestBase;

/**
 * Plan S4, tests 42 et « test de migration » : V4 (prise_en_charge, pec_id et hors_accord sur les tables de S3, droits SQL du rôle
 * applicatif, contraintes NOMMÉES). Données fictives.
 */
class MigrationV4Test extends AgendaTestBase {

    private static void enTantQueApplication(String sql) throws SQLException {
        try (Connection c = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "kine_app", "app-test"); Statement s = c.createStatement()) {
            s.execute(sql);
        }
    }

    private UUID inserePec(UUID cabinet, UUID patient, UUID responsable, String bureau, int numero) {
        UUID id = UUID.randomUUID();
        proprietaire().update("insert into prise_en_charge (id, cabinet_id, patient_id, responsable_id, bureau_cnam, annee, numero_ordre, nb_prescrites)"
                + " values (?, ?, ?, ?, ?, 2026, ?, 10)", id, cabinet, patient, responsable, bureau, numero);
        return id;
    }

    @Test
    void les_contraintes_sont_toutes_nommees() {
        List<String> noms = proprietaire().queryForList("select conname from pg_constraint", String.class);
        assertThat(noms).contains("ux_pec_code", "ck_rdv_hors_accord", "ck_pec_annee", "ck_pec_numero", "ck_pec_qualite", "ck_pec_bidx",
                "ck_pec_prescrites", "ck_pec_autorisees", "ck_pec_accord", "ck_pec_cycle", "ck_pec_tarif", "ck_pec_frequence", "fk_serie_pec",
                "fk_rdv_pec");
        // aucune contrainte de la table sans nom explicite (nom généré par PostgreSQL : prise_en_charge_xxx_check)
        List<String> generes = proprietaire().queryForList(
                "select conname from pg_constraint where conrelid = 'prise_en_charge'::regclass and contype = 'c' and conname like 'prise_en_charge\\_%'", String.class);
        assertThat(generes).isEmpty();
    }

    @Test
    void les_rendez_vous_de_s3_gardent_pec_nul_et_hors_accord_faux() throws Exception {
        UUID patient = patient(connecte(KINE_A), "Amel");
        UUID rdv = rendezVousUnique(connecte(KINE_A), patient, "2026-12-07", "09:00", null);
        assertThat(proprietaire().queryForObject("select pec_id from rendez_vous where id = ?", UUID.class, rdv)).isNull();
        assertThat(proprietaire().queryForObject("select hors_accord from rendez_vous where id = ?", Boolean.class, rdv)).isFalse();
        assertThat(proprietaire().queryForObject("select pec_id from serie_seances limit 1", UUID.class)).isNull();
    }

    @Test
    void une_pec_d_un_autre_patient_est_refusee_par_la_cle_composite() throws Exception {
        UUID p1 = patient(connecte(KINE_A), "Amel");
        UUID p2 = patient(connecte(KINE_A), "Sami");
        UUID rdv = rendezVousUnique(connecte(KINE_A), p1, "2026-12-07", "09:00", null);
        UUID pecDeP2 = inserePec(cabinetA.id(), p2, kineA.id(), "13", 1);
        assertThatThrownBy(() -> proprietaire().update("update rendez_vous set pec_id = ? where id = ?", pecDeP2, rdv))
                .hasMessageContaining("fk_rdv_pec");
        UUID pecDeP1 = inserePec(cabinetA.id(), p1, kineA.id(), "13", 2);
        proprietaire().update("update rendez_vous set pec_id = ? where id = ?", pecDeP1, rdv); // même patient : accepté
    }

    @Test
    void une_pec_d_un_autre_cabinet_est_refusee_par_la_cle_composite() throws Exception {
        UUID patientA = patient(connecte(KINE_A), "Amel");
        UUID patientB = patient(connecte(KINE_B), "Sami");
        UUID pecB = inserePec(cabinetB.id(), patientB, kineB.id(), "13", 1);
        UUID rdvA = rendezVousUnique(connecte(KINE_A), patientA, "2026-12-07", "09:00", null);
        assertThatThrownBy(() -> proprietaire().update("update rendez_vous set pec_id = ? where id = ?", pecB, rdvA)).hasMessageContaining("fk_rdv_pec");
    }

    @Test
    void hors_accord_exige_effectue_et_une_pec() throws Exception {
        UUID patient = patient(connecte(KINE_A), "Amel");
        UUID rdv = rendezVousUnique(connecte(KINE_A), patient, "2026-12-07", "09:00", null);
        UUID pec = inserePec(cabinetA.id(), patient, kineA.id(), "13", 1);
        assertThatThrownBy(() -> proprietaire().update("update rendez_vous set hors_accord = true where id = ?", rdv)).hasMessageContaining("ck_rdv_hors_accord");
        assertThatThrownBy(() -> proprietaire().update("update rendez_vous set hors_accord = true, statut = 'EFFECTUE' where id = ?", rdv))
                .hasMessageContaining("ck_rdv_hors_accord"); // EFFECTUE mais sans PEC
        assertThatThrownBy(() -> proprietaire().update("update rendez_vous set hors_accord = true, pec_id = ? where id = ?", pec, rdv))
                .hasMessageContaining("ck_rdv_hors_accord"); // PEC mais PLANIFIE
        proprietaire().update("update rendez_vous set hors_accord = true, pec_id = ?, statut = 'EFFECTUE' where id = ?", pec, rdv);
    }

    @Test
    void le_code_d_une_pec_est_unique_par_cabinet_et_libre_dans_un_autre() throws Exception {
        UUID patientA = patient(connecte(KINE_A), "Amel");
        UUID patientB = patient(connecte(KINE_B), "Sami");
        inserePec(cabinetA.id(), patientA, kineA.id(), "13", 1);
        assertThatThrownBy(() -> inserePec(cabinetA.id(), patientA, kineA.id(), "13", 1)).hasMessageContaining("ux_pec_code");
        inserePec(cabinetB.id(), patientB, kineB.id(), "13", 1);
    }

    @Test
    void le_role_applicatif_ne_peut_mettre_a_jour_que_pec_id_sur_une_serie() throws Exception {
        UUID patient = patient(connecte(KINE_A), "Amel");
        rendezVousUnique(connecte(KINE_A), patient, "2026-12-07", "09:00", null);
        UUID pec = inserePec(cabinetA.id(), patient, kineA.id(), "13", 1);
        enTantQueApplication("update serie_seances set pec_id = '" + pec + "'");
        assertThatThrownBy(() -> enTantQueApplication("update serie_seances set nombre = 5")).hasMessageContaining("permission denied");
        assertThatThrownBy(() -> enTantQueApplication("update serie_seances set duree_minutes = 45")).hasMessageContaining("permission denied");
    }

    @Test
    void aucun_delete_sur_prise_en_charge_pour_le_role_applicatif() {
        assertThatThrownBy(() -> enTantQueApplication("delete from prise_en_charge")).hasMessageContaining("permission denied");
    }

    @Test
    void qualite_hors_liste_refusee_en_sql() throws Exception {
        UUID patient = patient(connecte(KINE_A), "Amel");
        UUID pec = inserePec(cabinetA.id(), patient, kineA.id(), "13", 1);
        assertThatThrownBy(() -> proprietaire().update("update prise_en_charge set qualite = 'ENFANT' where id = ?", pec)).hasMessageContaining("ck_pec_qualite");
        proprietaire().update("update prise_en_charge set qualite = 'CONJOINT' where id = ?", pec);
    }

    @Test
    void un_index_aveugle_exige_racine_et_cle_chiffrees() throws Exception {
        UUID patient = patient(connecte(KINE_A), "Amel");
        UUID pec = inserePec(cabinetA.id(), patient, kineA.id(), "13", 1);
        assertThatThrownBy(() -> proprietaire().update("update prise_en_charge set affiliation_bidx = repeat('a', 64) where id = ?", pec))
                .hasMessageContaining("ck_pec_bidx");
    }
}
