package archfictif.commun.numerotation;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;

/** Fictif : le paquet numerotation est autorisé à utiliser du SQL (ADR-016). */
public class AutoriseJdbc {
    JdbcTemplate jdbc;
    public List<Integer> lire() { return jdbc.queryForList("select 1", Integer.class); }
}
