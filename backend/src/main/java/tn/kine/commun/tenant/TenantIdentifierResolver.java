package tn.kine.commun.tenant;

import java.util.UUID;
import org.hibernate.cfg.AvailableSettings;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.boot.autoconfigure.orm.jpa.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Branche {@code @TenantId} (Hibernate 6) sur le cabinet du principal authentifié. */
@Configuration
public class TenantIdentifierResolver implements CurrentTenantIdentifierResolver<UUID> {

    @Override
    public UUID resolveCurrentTenantIdentifier() {
        return TenantContext.courant();
    }

    @Override
    public boolean validateExistingCurrentSessions() {
        return false;
    }

    @Bean
    HibernatePropertiesCustomizer tenantResolverCustomizer() {
        return props -> props.put(AvailableSettings.MULTI_TENANT_IDENTIFIER_RESOLVER, this);
    }
}
