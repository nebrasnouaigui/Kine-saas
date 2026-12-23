package archfictif.jpa;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/** Entité sans @TenantId hors du paquet dispensé : R2 amendée doit la refuser. */
public final class FixturesJpaAutrePaquet {
    private FixturesJpaAutrePaquet() {}

    @Entity
    public static class HorsReferentiel { @Id String code; }
}
