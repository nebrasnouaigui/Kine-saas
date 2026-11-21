package tn.kine.referentiel;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tn.kine.AbstractIntegrationTest;

/**
 * Plan S4, test 27 : le référentiel chargé par {@code V4_1} est celui du fichier observé, TEL QU'OBSERVÉ (aucune correction). La migration de
 * test {@code V9002} (désactive le bureau 27, ajoute le bureau 97) prouve qu'une correction est une nouvelle migration.
 */
class ReferentielCentresCnamMigrationTest extends AbstractIntegrationTest {

    private static final String SOURCE = "KINEPRO_EXPORT_2026-11";

    @Autowired Flyway flyway;

    private List<Map<String, Object>> observes() {
        return proprietaire().queryForList("select * from centre_cnam where source = ? order by code", SOURCE);
    }

    @Test
    void cinquante_sept_bureaux_de_codes_distincts_a_deux_chiffres_tels_qu_observes() {
        List<Map<String, Object>> lignes = observes();
        assertThat(lignes).hasSize(57);
        assertThat(lignes).extracting(l -> ((String) l.get("code")).trim()).doesNotHaveDuplicates().allMatch(c -> c.matches("[0-9]{2}"));
        assertThat(lignes).allSatisfy(l -> {
            assertThat(l.get("verifie_officiellement")).isEqualTo(false);
            assertThat((String) l.get("source")).isNotBlank();
            assertThat((String) l.get("nom")).isNotBlank();
        });
    }

    @Test
    void tous_les_bureaux_observes_sont_actifs_sauf_celui_que_la_migration_de_correction_de_test_desactive() {
        assertThat(observes()).filteredOn(l -> !Boolean.TRUE.equals(l.get("actif"))).extracting(l -> ((String) l.get("code")).trim())
                .containsExactly("27");
    }

    @Test
    void les_dix_codes_recoupes_dans_les_fichiers_de_declaration_sont_presents() {
        List<String> codes = observes().stream().map(l -> ((String) l.get("code")).trim()).toList();
        assertThat(codes).contains("80", "81", "83", "84", "85", "88", "12", "13", "14", "15");
    }

    @Test
    void noms_et_codes_postaux_sont_ceux_du_fichier_sans_correction() {
        Map<String, Object> ben = proprietaire().queryForMap("select nom, code_postal from centre_cnam where code = '13'");
        assertThat(ben.get("nom")).isEqualTo("Ben Arous");
        assertThat(proprietaire().queryForObject("select nom from centre_cnam where code = '15'", String.class)).isEqualTo("Elmourouj");
        // orthographes observées, non harmonisées
        assertThat(proprietaire().queryForObject("select nom from centre_cnam where code = '14'", String.class)).isEqualTo("Hammem Lif");
        assertThat(proprietaire().queryForObject("select nom from centre_cnam where code = '47'", String.class)).isEqualTo("Hammame Sousse");
        assertThat(proprietaire().queryForObject("select nom from centre_cnam where code = '67'", String.class)).isEqualTo("Gabes");
    }

    @Test
    void l_anomalie_hammamet_tataouine_est_chargee_telle_que_fournie_et_non_corrigee() {
        assertThat(proprietaire().queryForObject("select code_postal from centre_cnam where code = '30'", String.class)).isEqualTo("3200");
        assertThat(proprietaire().queryForObject("select code_postal from centre_cnam where code = '73'", String.class)).isEqualTo("3200");
    }

    @Test
    void aucune_colonne_fax_telephone_ou_cabinet() {
        List<String> colonnes = proprietaire().queryForList(
                "select column_name from information_schema.columns where table_name = 'centre_cnam'", String.class);
        assertThat(colonnes).containsExactlyInAnyOrder("code", "nom", "code_postal", "actif", "source", "verifie_officiellement");
    }

    @Test
    void flyway_est_idempotent() {
        assertThat(flyway.migrate().migrationsExecuted).isZero();
    }

    @Test
    void une_correction_est_une_nouvelle_migration_jamais_une_mise_a_jour_manuelle() {
        assertThat(proprietaire().queryForObject("select count(*) from flyway_schema_history where version = '9002' and success", Integer.class)).isEqualTo(1);
        Map<String, Object> ajoute = proprietaire().queryForMap("select nom, actif, source from centre_cnam where code = '97'");
        assertThat(ajoute.get("source")).isEqualTo("TEST_V9002");
        assertThat(proprietaire().queryForObject("select actif from centre_cnam where code = '27'", Boolean.class)).isFalse();
        assertThat(proprietaire().queryForObject("select count(*) from centre_cnam where source = ?", Integer.class, SOURCE)).isEqualTo(57); // aucun DELETE
    }
}
