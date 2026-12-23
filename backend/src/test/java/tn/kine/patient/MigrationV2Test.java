package tn.kine.patient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import tn.kine.support.AbstractApiTest;

/** V2 : tables patient et consentement, contraintes, droits du rôle applicatif (pas de DELETE), index. Données fictives. */
class MigrationV2Test extends AbstractApiTest {

    private static final Timestamp T = Timestamp.valueOf("2026-11-15 10:00:00");
    private static final String BIDX = "a".repeat(64);

    private UUID patient(JdbcTemplate jdbc, UUID cabinet) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into patient (id, cabinet_id, nom, prenom, telephone, recherche, created_at, updated_at)"
                + " values (?,?,?,?,?,?,?,?)", id, cabinet, "Fictif", "Amel", "00000101", "fictif amel 00000101", T, T);
        return id;
    }

    private void consentement(JdbcTemplate jdbc, UUID cabinet, UUID patientId) {
        jdbc.update("insert into consentement (id, cabinet_id, patient_id, version_texte, recueilli_le, recueilli_par)"
                + " values (?,?,?,?,?,?)", UUID.randomUUID(), cabinet, patientId, "2026-11-BROUILLON", T, kineA.id());
    }

    @Test
    void le_role_applicatif_lit_ecrit_et_modifie_un_patient_mais_ne_peut_pas_le_supprimer() {
        UUID id = patient(jdbcApplication, cabinetA.id());
        assertThat(jdbcApplication.update("update patient set nom = 'Imaginaire' where id = ?", id)).isEqualTo(1);
        assertThatThrownBy(() -> jdbcApplication.update("delete from patient where id = ?", id))
                .isInstanceOf(DataAccessException.class).rootCause().hasMessageContaining("permission denied");
        assertThat(proprietaire().queryForObject("select count(*) from patient where id = ?", Integer.class, id)).isEqualTo(1);
    }

    @Test
    void le_role_applicatif_ne_peut_que_retirer_un_consentement() {
        UUID p = patient(jdbcApplication, cabinetA.id());
        consentement(jdbcApplication, cabinetA.id(), p);
        assertThat(jdbcApplication.update("update consentement set retire_le = ?, retire_par = ? where patient_id = ?", T, kineA.id(), p)).isEqualTo(1);
        assertThatThrownBy(() -> jdbcApplication.update("update consentement set version_texte = 'autre' where patient_id = ?", p))
                .isInstanceOf(DataAccessException.class).rootCause().hasMessageContaining("permission denied");
        assertThatThrownBy(() -> jdbcApplication.update("update consentement set recueilli_le = ? where patient_id = ?", T, p))
                .isInstanceOf(DataAccessException.class).rootCause().hasMessageContaining("permission denied");
        assertThatThrownBy(() -> jdbcApplication.update("delete from consentement where patient_id = ?", p))
                .isInstanceOf(DataAccessException.class).rootCause().hasMessageContaining("permission denied");
    }

    @Test
    void un_patient_ne_peut_avoir_qu_un_consentement_actif_mais_plusieurs_apres_retrait() {
        UUID p = patient(proprietaire(), cabinetA.id());
        UUID autre = patient(proprietaire(), cabinetA.id());
        consentement(proprietaire(), cabinetA.id(), p);
        assertThatThrownBy(() -> consentement(proprietaire(), cabinetA.id(), p))
                .isInstanceOf(DataIntegrityViolationException.class).rootCause().hasMessageContaining("ux_consentement_actif");
        consentement(proprietaire(), cabinetA.id(), autre); // autre patient : accepté
        proprietaire().update("update consentement set retire_le = ?, retire_par = ? where patient_id = ?", T, kineA.id(), p);
        consentement(proprietaire(), cabinetA.id(), p); // après retrait : un nouveau consentement actif est possible
        assertThat(proprietaire().queryForObject("select count(*) from consentement where patient_id = ?", Integer.class, p)).isEqualTo(2);
    }

    @Test
    void un_consentement_ne_peut_pas_viser_un_patient_d_un_autre_cabinet_cle_etrangere_composite() {
        UUID patientA = patient(proprietaire(), cabinetA.id());
        assertThatThrownBy(() -> consentement(proprietaire(), cabinetB.id(), patientA)).isInstanceOf(DataIntegrityViolationException.class);
        consentement(proprietaire(), cabinetA.id(), patientA); // même cabinet : accepté
    }

    @Test
    void type_de_piece_et_numero_chiffre_et_index_vont_ensemble_ou_pas_du_tout() {
        UUID id = patient(proprietaire(), cabinetA.id());
        assertThatThrownBy(() -> proprietaire().update("update patient set type_piece = 'CIN' where id = ?", id))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> proprietaire().update("update patient set numero_piece_chiffre = 'v2:x', piece_bidx = ? where id = ?", BIDX, id))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> proprietaire().update("update patient set type_piece = 'CIN', numero_piece_chiffre = 'v2:x' where id = ?", id))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(proprietaire().update("update patient set type_piece = 'PASSEPORT', numero_piece_chiffre = 'v2:x', piece_bidx = ? where id = ?", BIDX, id)).isEqualTo(1);
    }

    @Test
    void numero_d_affiliation_chiffre_et_index_vont_ensemble_ou_pas_du_tout() {
        UUID id = patient(proprietaire(), cabinetA.id());
        assertThatThrownBy(() -> proprietaire().update("update patient set numero_affiliation_chiffre = 'v2:x' where id = ?", id))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> proprietaire().update("update patient set affiliation_bidx = ? where id = ?", BIDX, id))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(proprietaire().update("update patient set numero_affiliation_chiffre = 'v2:x', affiliation_bidx = ? where id = ?", BIDX, id)).isEqualTo(1);
    }

    @Test
    void valeurs_d_enumeration_inconnues_refusees() {
        UUID id = patient(proprietaire(), cabinetA.id());
        assertThatThrownBy(() -> proprietaire().update("update patient set type_assure = 'AUTRE' where id = ?", id))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(proprietaire().update("update patient set type_assure = 'AYANT_DROIT' where id = ?", id)).isEqualTo(1);
    }

    @Test
    void affiliation_type_d_assure_et_piece_sont_facultatifs_nom_prenom_telephone_obligatoires() {
        List<String> nullables = proprietaire().queryForList(
                "select column_name from information_schema.columns where table_name = 'patient' and is_nullable = 'YES'", String.class);
        assertThat(nullables).contains("numero_affiliation_chiffre", "affiliation_bidx", "type_assure", "type_piece", "numero_piece_chiffre",
                "piece_bidx", "medecin_prescripteur", "pathologie", "adresse", "date_naissance", "archive_le");
        assertThat(nullables).doesNotContain("nom", "prenom", "telephone", "cabinet_id", "recherche", "version");
    }

    @Test
    void index_par_cabinet_et_aucun_index_sur_la_colonne_recherche() {
        List<String> index = proprietaire().queryForList("select indexdef from pg_indexes where tablename = 'patient'", String.class);
        assertThat(index).anyMatch(d -> d.contains("(cabinet_id, nom, prenom)"));
        assertThat(index).anyMatch(d -> d.contains("(cabinet_id, piece_bidx)") && !d.contains("UNIQUE"));
        assertThat(index).anyMatch(d -> d.contains("(cabinet_id, affiliation_bidx)") && !d.contains("UNIQUE"));
        assertThat(index).noneMatch(d -> d.contains("recherche"));
        List<String> consentements = proprietaire().queryForList("select indexdef from pg_indexes where tablename = 'consentement'", String.class);
        assertThat(consentements).anyMatch(d -> d.contains("(cabinet_id, patient_id, recueilli_le DESC)"));
    }

    @Test
    void contrainte_d_unicite_id_cabinet_sur_utilisateur_pour_les_cles_etrangeres_composites() {
        assertThat(proprietaire().queryForList("select conname from pg_constraint where conname = 'ux_utilisateur_id_cabinet'", String.class)).hasSize(1);
    }
}
