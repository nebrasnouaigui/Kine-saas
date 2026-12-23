package tn.kine.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Horloge pilotable : suit l'heure réelle avec un décalage que les tests peuvent fixer ou avancer. */
public class HorlogeDeTest extends Clock {

    private volatile Duration decalage = Duration.ZERO;

    public void reinitialiser() {
        decalage = Duration.ZERO;
    }

    public void fixer(Instant cible) {
        decalage = Duration.between(Instant.now(), cible);
    }

    public void avancer(Duration duree) {
        decalage = decalage.plus(duree);
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }

    @Override
    public Instant instant() {
        return Instant.now().plus(decalage);
    }

    @TestConfiguration
    public static class Config {
        @Bean
        @Primary
        HorlogeDeTest horlogeDeTest() {
            return new HorlogeDeTest();
        }
    }
}
