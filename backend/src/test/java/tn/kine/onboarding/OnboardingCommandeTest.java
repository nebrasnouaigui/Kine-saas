package tn.kine.onboarding;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import tn.kine.AbstractIntegrationTest;
import tn.kine.KineApplication;

/** B-3 : l'onboarding ne démarre pas de serveur web ; il tourne même si le port du back est déjà pris. */
class OnboardingCommandeTest extends AbstractIntegrationTest {

    @Test
    void l_onboarding_demarre_alors_que_le_port_http_est_pris() throws Exception {
        try (ServerSocket occupe = new ServerSocket(0)) {
            int port = occupe.getLocalPort();
            SpringApplication app = new SpringApplication(KineApplication.class);
            app.run("--spring.profiles.active=test,onboarding",
                    "--server.port=" + port,
                    "--kine.onboarding.quitter-la-jvm=false",
                    "--spring.datasource.url=" + POSTGRES.getJdbcUrl(),
                    "--spring.datasource.username=kine_app",
                    "--spring.datasource.password=app-test",
                    "--spring.flyway.url=" + POSTGRES.getJdbcUrl(),
                    "--spring.flyway.user=kine_owner",
                    "--spring.flyway.password=owner-test",
                    "--cabinet.nom=Cabinet Onboarding CLI (fictif)",
                    "--kine.email=cli@example.test", "--kine.nom=Cli", "--kine.prenom=Test");
        }
        assertThat(proprietaire().queryForObject(
                "select count(*) from utilisateur where email = 'cli@example.test'", Integer.class)).isEqualTo(1);
    }

    @Test
    void la_sortie_est_en_utf8_explicite() {
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        OnboardingRunner.ecrireUtf8(sortie, "kiné créés");
        assertThat(sortie.toByteArray()).isEqualTo(("kiné créés" + System.lineSeparator()).getBytes(StandardCharsets.UTF_8));
    }
}
