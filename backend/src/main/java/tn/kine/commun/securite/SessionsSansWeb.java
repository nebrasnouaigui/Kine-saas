package tn.kine.commun.securite;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Le profil onboarding ne démarre pas de contexte web : l'autoconfiguration de Spring Session (réservée au web) est absente.
 * On déclare donc le dépôt de sessions JDBC, pour que {@link RevocationSessions} reste une dépendance obligatoire partout.
 */
@Configuration
@Profile("onboarding")
class SessionsSansWeb {

    @Bean
    FindByIndexNameSessionRepository<? extends Session> sessionsJdbc(JdbcTemplate jdbc, TransactionTemplate transactions) {
        return new JdbcIndexedSessionRepository(jdbc, transactions);
    }
}
