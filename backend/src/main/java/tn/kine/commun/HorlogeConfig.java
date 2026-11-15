package tn.kine.commun;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Horloge injectable (ADR-009) : tous les services la reçoivent, les tests la remplacent. */
@Configuration
class HorlogeConfig {
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
