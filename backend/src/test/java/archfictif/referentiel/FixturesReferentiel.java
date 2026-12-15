package archfictif.referentiel;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.util.List;
import java.util.Optional;
import org.hibernate.annotations.Immutable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.Repository;

/** Classes fictives du paquet « referentiel » (R10 et R2 amendée) : jamais scannées par JPA (hors de tn.kine). */
public final class FixturesReferentiel {
    private FixturesReferentiel() {}

    /** Entité de référentiel SANS @TenantId : acceptée par R2 amendée seulement dans ce paquet. */
    @Entity @Immutable
    public static class Conforme { @Id String code; }

    @Entity
    public static class ModifiableFautive { @Id String code; }

    public interface RepoConforme extends Repository<Conforme, String> {
        List<Conforme> findAllByOrderByCodeAsc();
        Optional<Conforme> findByCode(String code);
    }

    public interface RepoCrud extends CrudRepository<Conforme, String> {}

    public interface RepoAvecSave extends Repository<Conforme, String> {
        Conforme save(Conforme c);
    }

    public interface RepoAvecDelete extends Repository<Conforme, String> {
        void deleteByCode(String code);
    }

    public interface RepoAvecModifying extends Repository<Conforme, String> {
        @Modifying @Query("update Conforme c set c.code = :c")
        int findEtModifie(String c);
    }

    public interface RepoMethodeNonFind extends Repository<Conforme, String> {
        long compterTout();
    }
}
