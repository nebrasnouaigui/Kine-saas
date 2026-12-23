package archfictif.audit.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.Repository;

/** Fictif : dépôts à bannir ou à accepter dans les paquets domain des modules audit et utilisateur. */
public final class FixturesRepos {
    private FixturesRepos() {}

    public static class Fiche {}

    public interface AvecSpecification extends Repository<Fiche, UUID>, JpaSpecificationExecutor<Fiche> {}

    public interface AvecCrud extends CrudRepository<Fiche, UUID> {}

    public interface AvecFindAll extends Repository<Fiche, UUID> {
        List<Fiche> findAll();
    }

    public interface AvecDeleteById extends Repository<Fiche, UUID> {
        void deleteById(UUID id);
    }

    public interface Sobre extends Repository<Fiche, UUID> {
        Fiche save(Fiche f);
        Optional<Fiche> findByIdAndCabinetId(UUID id, UUID cabinetId);
        List<Fiche> findAllByCabinetIdOrderByIdAsc(UUID cabinetId);
    }
}
