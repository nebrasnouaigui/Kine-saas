package tn.kine;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class ContexteDemarreTest extends AbstractIntegrationTest {

    @Autowired JdbcTemplate jdbc;
    @Autowired org.springframework.context.ApplicationContext contexte;

    @Test
    void le_contexte_demarre_sur_postgresql_avec_flyway_v1() {
        String version = proprietaire().queryForObject(
                "select version from flyway_schema_history where success order by installed_rank limit 1", String.class);
        assertThat(version).isEqualTo("1");
        assertThat(proprietaire().queryForObject("select count(*) from information_schema.tables where table_schema = 'public' "
                + "and table_name in ('cabinet','utilisateur','audit_log','spring_session','spring_session_attributes')", Integer.class))
                .isEqualTo(5);
    }

    @Test
    void aucun_utilisateur_spring_par_defaut_n_est_genere() {
        assertThat(contexte.getBeansOfType(org.springframework.security.core.userdetails.UserDetailsService.class)).isEmpty();
    }
}
