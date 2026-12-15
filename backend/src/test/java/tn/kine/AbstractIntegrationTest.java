package tn.kine;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

/** Base des tests d'intégration : un seul conteneur PostgreSQL 16 partagé par toute la JVM de test. */
@SpringBootTest
@ActiveProfiles("test")
public abstract class AbstractIntegrationTest {

    protected static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("kine_test")
                    .withInitScript("init-roles.sql");

    static {
        POSTGRES.start();
    }

    /** Connexion propriétaire du schéma (nettoyage, lecture de l'historique Flyway) ; l'application, elle, utilise kine_app. */
    protected static JdbcTemplate proprietaire() {
        return new JdbcTemplate(new DriverManagerDataSource(POSTGRES.getJdbcUrl(), "kine_owner", "owner-test"));
    }

    @DynamicPropertySource
    static void proprietes(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", () -> "kine_app");
        registry.add("spring.datasource.password", () -> "app-test");
        registry.add("spring.flyway.url", POSTGRES::getJdbcUrl);
        registry.add("spring.flyway.user", () -> "kine_owner");
        registry.add("spring.flyway.password", () -> "owner-test");
    }
}
