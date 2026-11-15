package tn.kine.utilisateur;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import tn.kine.support.AbstractApiTest;

/** Définition de fini : aucun mot de passe ni e-mail dans les logs lors d'un login (réussi ou non). */
class LogsSansPiiTest extends AbstractApiTest {

    @Test
    void le_login_ne_journalise_ni_mot_de_passe_ni_email() throws Exception {
        Logger racine = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
        // DEBUG sur le code applicatif, Spring MVC et Spring Security ; Hibernate reste au niveau configuré (warn, application.yml).
        List<String> noms = List.of("tn.kine", "org.springframework.web", "org.springframework.security");
        Map<String, Level> niveaux = new java.util.HashMap<>();
        for (String n : noms) {
            Logger l = (Logger) LoggerFactory.getLogger(n);
            niveaux.put(n, l.getLevel());
            l.setLevel(Level.DEBUG);
        }
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        racine.addAppender(appender);
        try {
            String secret = "Secret-Unique-Pour-Test-99";
            client().login("kine.a@a.example.test", secret);
            client().login("inconnu@example.test", secret);
            connecte("kine.a@a.example.test");
            List<ILoggingEvent> evenements = new ArrayList<>(appender.list);
            assertThat(evenements).isNotEmpty();
            for (ILoggingEvent e : evenements) {
                String tout = e.getFormattedMessage() + " " + e.getMDCPropertyMap() + " "
                        + (e.getThrowableProxy() == null ? "" : e.getThrowableProxy().getMessage());
                assertThat(tout).doesNotContain(secret).doesNotContain(MDP)
                        .doesNotContain("kine.a@a.example.test").doesNotContain("inconnu@example.test");
            }
            Map<String, String> mdc = evenements.stream().map(ILoggingEvent::getMDCPropertyMap)
                    .filter(m -> m.containsKey("request_id")).findFirst().orElse(Map.of());
            assertThat(mdc).containsKey("request_id");
        } finally {
            racine.detachAppender(appender);
            niveaux.forEach((n, v) -> ((Logger) LoggerFactory.getLogger(n)).setLevel(v));
        }
    }
}
