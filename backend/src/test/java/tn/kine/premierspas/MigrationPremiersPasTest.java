package tn.kine.premierspas;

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

/** S-UI-4a B4 : migration de la table {@code onboarding_utilisateur} (plan S-UI section 7). SQL direct, données fictives, rien de personnel dans la table. */
class MigrationPremiersPasTest extends AbstractApiTest {

    private static void enTantQueApplication(String sql) throws SQLException {
        try (Connection c = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "kine_app", "app-test"); Statement s = c.createStatement()) {
            s.execute(sql);
        }
    }

    private void insere(UUID cabinet, UUID utilisateur) {
        proprietaire().update("insert into onboarding_utilisateur (cabinet_id, utilisateur_id) values (?, ?)", cabinet, utilisateur);
    }

    @Test
    void la_table_existe_et_n_a_que_des_colonnes_de_preference_sans_donnee_de_sante() {
        List<String> colonnes = proprietaire().queryForList("select column_name from information_schema.columns where table_name = 'onboarding_utilisateur'", String.class);
        assertThat(colonnes).containsExactlyInAnyOrder("cabinet_id", "utilisateur_id", "checklist_masquee_le", "fin_affichee_le", "cree_le", "version");
        assertThat(proprietaire().queryForObject("select count(*) from onboarding_utilisateur", Integer.class)).isZero();
    }

    @Test
    void les_colonnes_ont_les_bons_types_et_les_bonnes_nullites() {
        List<String> lignes = proprietaire().queryForList(
                "select column_name || ':' || data_type || ':' || is_nullable from information_schema.columns where table_name = 'onboarding_utilisateur'", String.class);
        assertThat(lignes).containsExactlyInAnyOrder("cabinet_id:uuid:NO", "utilisateur_id:uuid:NO", "checklist_masquee_le:timestamp with time zone:YES",
                "fin_affichee_le:timestamp with time zone:YES", "cree_le:timestamp with time zone:NO", "version:bigint:NO");
    }

    @Test
    void la_cle_primaire_est_composite_cabinet_utilisateur() {
        List<String> cle = proprietaire().queryForList("""
                select a.attname from pg_index i join pg_attribute a on a.attrelid = i.indrelid and a.attnum = any(i.indkey)
                where i.indrelid = 'onboarding_utilisateur'::regclass and i.indisprimary order by a.attname""", String.class);
        assertThat(cle).containsExactly("cabinet_id", "utilisateur_id");
    }

    @Test
    void les_contraintes_sont_nommees() {
        List<String> noms = proprietaire().queryForList("select conname from pg_constraint where conrelid = 'onboarding_utilisateur'::regclass", String.class);
        assertThat(noms).contains("pk_onboarding_utilisateur", "fk_onboarding_utilisateur_utilisateur");
        assertThat(noms).noneMatch(n -> n.matches("onboarding_utilisateur_.*(pkey|fkey|check|key)"));
    }

    @Test
    void une_ligne_par_utilisateur_la_seconde_est_refusee() {
        insere(cabinetA.id(), kineA.id());
        assertThatThrownBy(() -> insere(cabinetA.id(), kineA.id())).hasMessageContaining("pk_onboarding_utilisateur");
    }

    @Test
    void un_utilisateur_d_un_autre_cabinet_est_refuse_par_la_cle_composite() {
        assertThatThrownBy(() -> insere(cabinetB.id(), kineA.id())).hasMessageContaining("fk_onboarding_utilisateur_utilisateur");
        assertThatThrownBy(() -> insere(cabinetA.id(), kineB.id())).hasMessageContaining("fk_onboarding_utilisateur_utilisateur");
    }

    @Test
    void un_utilisateur_inconnu_est_refuse() {
        assertThatThrownBy(() -> insere(cabinetA.id(), UUID.randomUUID())).hasMessageContaining("fk_onboarding_utilisateur_utilisateur");
    }

    @Test
    void la_version_et_la_date_de_creation_ont_une_valeur_par_defaut() {
        insere(cabinetA.id(), kineA.id());
        assertThat(proprietaire().queryForObject("select version from onboarding_utilisateur", Long.class)).isZero();
        assertThat(proprietaire().queryForObject("select cree_le is not null from onboarding_utilisateur", Boolean.class)).isTrue();
    }

    @Test
    void le_role_applicatif_lit_ecrit_et_modifie_mais_ne_supprime_ni_ne_vide() throws Exception {
        enTantQueApplication("insert into onboarding_utilisateur (cabinet_id, utilisateur_id) values ('" + cabinetA.id() + "', '" + kineA.id() + "')");
        enTantQueApplication("update onboarding_utilisateur set checklist_masquee_le = now()");
        assertThatThrownBy(() -> enTantQueApplication("delete from onboarding_utilisateur")).isInstanceOf(SQLException.class).hasMessageContaining("permission denied");
        assertThatThrownBy(() -> enTantQueApplication("truncate onboarding_utilisateur")).isInstanceOf(SQLException.class).hasMessageContaining("permission denied");
    }

    @Test
    void la_migration_est_enregistree_par_flyway() {
        assertThat(proprietaire().queryForObject("select count(*) from flyway_schema_history where version = '7' and success", Integer.class)).isEqualTo(1);
    }
}
