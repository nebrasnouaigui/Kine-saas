package tn.kine.cabinet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tn.kine.support.AbstractApiTest;

/** S3b, V4_2 (plan section 1, test 6) : table {@code jour_ferie}, contraintes nommées, droits du rôle applicatif. SQL direct, données fictives. */
class JourFerieMigrationTest extends AbstractApiTest {

    private static void enTantQueApplication(String sql) throws SQLException {
        try (Connection c = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "kine_app", "app-test"); Statement s = c.createStatement()) {
            s.execute(sql);
        }
    }

    private void insere(UUID cabinet, String jour, String libelle, UUID auteur) {
        proprietaire().update("insert into jour_ferie (id, cabinet_id, jour, libelle, created_by) values (?, ?, ?::date, ?, ?)",
                UUID.randomUUID(), cabinet, jour, libelle, auteur);
    }

    @Test
    void la_table_est_vide_apres_migration_aucune_date_prechargee() {
        // la base de test vient d'être migrée par Flyway ; aucune ligne n'est insérée par la migration elle-même
        assertThat(proprietaire().queryForObject("select count(*) from jour_ferie", Integer.class)).isZero();
        assertThat(proprietaire().queryForObject("select count(*) from flyway_schema_history where version = '4.2' and success", Integer.class)).isEqualTo(1);
    }

    @Test
    void colonnes_sans_version_ni_updated_at() {
        List<String> colonnes = proprietaire().queryForList("select column_name from information_schema.columns where table_name = 'jour_ferie'", String.class);
        assertThat(colonnes).containsExactlyInAnyOrder("id", "cabinet_id", "jour", "libelle", "created_by", "created_at");
    }

    @Test
    void les_contraintes_sont_toutes_nommees() {
        List<String> noms = proprietaire().queryForList("select conname from pg_constraint where conrelid = 'jour_ferie'::regclass", String.class);
        assertThat(noms).contains("ux_jour_ferie_cabinet_jour", "ck_jour_ferie_jour", "ck_jour_ferie_libelle", "fk_jour_ferie_created_by", "fk_jour_ferie_cabinet");
        assertThat(noms).noneMatch(n -> n.matches("jour_ferie_.*_(check|fkey|key)")); // aucun nom généré par PostgreSQL
    }

    @Test
    void un_doublon_cabinet_jour_est_refuse_sur_la_contrainte_nommee() {
        insere(cabinetA.id(), "2026-12-16", "Férié fictif", kineA.id());
        assertThatThrownBy(() -> insere(cabinetA.id(), "2026-12-16", "Autre libellé", kineA.id())).hasMessageContaining("ux_jour_ferie_cabinet_jour");
    }

    @Test
    void le_meme_jour_dans_deux_cabinets_est_accepte() {
        insere(cabinetA.id(), "2026-12-16", "Férié fictif A", kineA.id());
        insere(cabinetB.id(), "2026-12-16", "Férié fictif B", kineB.id());
        assertThat(proprietaire().queryForObject("select count(*) from jour_ferie where jour = '2026-12-16'", Integer.class)).isEqualTo(2);
    }

    @Test
    void created_by_d_un_autre_cabinet_est_refuse_par_la_cle_composite() {
        assertThatThrownBy(() -> insere(cabinetA.id(), "2026-12-16", "Férié fictif", kineB.id())).hasMessageContaining("fk_jour_ferie_created_by");
    }

    @Test
    void libelle_vide_ou_d_espaces_refuse() {
        assertThatThrownBy(() -> insere(cabinetA.id(), "2026-12-16", "", kineA.id())).hasMessageContaining("ck_jour_ferie_libelle");
        assertThatThrownBy(() -> insere(cabinetA.id(), "2026-12-16", "   ", kineA.id())).hasMessageContaining("ck_jour_ferie_libelle");
    }

    @Test
    void jour_hors_2000_a_2100_refuse() {
        assertThatThrownBy(() -> insere(cabinetA.id(), "1999-12-31", "Férié fictif", kineA.id())).hasMessageContaining("ck_jour_ferie_jour");
        assertThatThrownBy(() -> insere(cabinetA.id(), "2101-01-01", "Férié fictif", kineA.id())).hasMessageContaining("ck_jour_ferie_jour");
        insere(cabinetA.id(), "2000-01-01", "Férié fictif", kineA.id());
        insere(cabinetA.id(), "2100-12-31", "Férié fictif", kineA.id());
    }

    @Test
    void le_role_applicatif_peut_lire_inserer_supprimer_mais_ni_modifier_ni_vider() throws Exception {
        insere(cabinetA.id(), "2026-12-16", "Férié fictif", kineA.id());
        assertThatThrownBy(() -> enTantQueApplication("update jour_ferie set libelle = 'x'")).isInstanceOf(SQLException.class)
                .satisfies(e -> assertThat(((SQLException) e).getSQLState()).isEqualTo("42501"));
        assertThatThrownBy(() -> enTantQueApplication("truncate jour_ferie")).isInstanceOf(SQLException.class)
                .satisfies(e -> assertThat(((SQLException) e).getSQLState()).isEqualTo("42501"));
        enTantQueApplication("select count(*) from jour_ferie");
        enTantQueApplication("delete from jour_ferie where cabinet_id = '" + cabinetA.id() + "'");
        assertThat(proprietaire().queryForObject("select count(*) from jour_ferie", Integer.class)).isZero();
    }
}
