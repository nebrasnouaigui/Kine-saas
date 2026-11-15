package tn.kine.audit.service;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Tant que le module patient (S2) n'existe pas : aucun nom résolu. Remplacée par l'implémentation de S2. */
@Configuration
class NomsPatientsParDefaut {

    @Bean
    @ConditionalOnMissingBean(NomsPatients.class)
    NomsPatients nomsPatientsVide() {
        return new NomsPatients() {
            @Override
            public Map<UUID, String> noms(UUID cabinetId, Collection<UUID> patientIds) {
                return Map.of();
            }
        };
    }
}
