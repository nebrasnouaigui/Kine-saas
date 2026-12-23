package tn.kine.referentiel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import org.junit.jupiter.api.Test;
import tn.kine.AbstractIntegrationTest;

/** Plan S4, test 29 : le rôle applicatif lit le référentiel mais ne l'écrit jamais (ADR-026). R10 est prouvée par ArchitectureTest. */
class ReferentielLectureSeuleTest extends AbstractIntegrationTest {

    private static void executerEnTantQueApplication(String sql) throws SQLException {
        try (Connection c = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "kine_app", "app-test"); Statement s = c.createStatement()) {
            s.execute(sql);
        }
    }

    @Test
    void le_role_applicatif_peut_lire() throws SQLException {
        try (Connection c = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "kine_app", "app-test"); Statement s = c.createStatement();
             var rs = s.executeQuery("select count(*) from centre_cnam")) {
            rs.next();
            assertThat(rs.getInt(1)).isGreaterThanOrEqualTo(57);
        }
    }

    @Test
    void insert_update_et_delete_sont_refuses_au_role_applicatif() {
        assertThatThrownBy(() -> executerEnTantQueApplication("insert into centre_cnam (code, nom, source) values ('96', 'x', 'x')"))
                .isInstanceOf(SQLException.class).hasMessageContaining("permission denied");
        assertThatThrownBy(() -> executerEnTantQueApplication("update centre_cnam set nom = 'x' where code = '13'"))
                .isInstanceOf(SQLException.class).hasMessageContaining("permission denied");
        assertThatThrownBy(() -> executerEnTantQueApplication("delete from centre_cnam where code = '13'"))
                .isInstanceOf(SQLException.class).hasMessageContaining("permission denied");
    }
}
