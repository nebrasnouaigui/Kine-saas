package archfictif.jpa;

import jakarta.persistence.EntityManager;
import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.jdbc.core.JdbcTemplate;

/** Classes fictives analysées par ArchUnit seulement. */
public final class FixturesNatif {
    private FixturesNatif() {}

    public interface RepoNatif {
        @Query(value = "select 1", nativeQuery = true)
        List<Integer> un();
    }

    public interface RepoJpql {
        @Query("select 1 from FixturesJpa f")
        List<Integer> un();
    }

    public static class ServiceJdbc {
        JdbcTemplate jdbc;
        public List<Integer> lire() { return jdbc.queryForList("select 1", Integer.class); }
    }

    public static class ServiceNativeQuery {
        EntityManager em;
        public Object lire() { return em.createNativeQuery("select 1").getSingleResult(); }
    }

    /** Passe seulement le JdbcTemplate à un tiers (câblage Spring Session) : aucun appel, donc pas une requête. */
    public static class CablageSansAppel {
        public Object cabler(JdbcTemplate jdbc) { return jdbc; }
    }

    public static class Sobre {
        public int somme(int a, int b) { return a + b; }
    }
}
