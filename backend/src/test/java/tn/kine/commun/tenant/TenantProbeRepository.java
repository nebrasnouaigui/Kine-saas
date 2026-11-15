package tn.kine.commun.tenant;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface TenantProbeRepository extends JpaRepository<TenantProbe, UUID> {

    List<TenantProbe> findByValeur(String valeur);

    @Query("select p from TenantProbe p where p.valeur = :valeur")
    List<TenantProbe> jpql(@Param("valeur") String valeur);

    @Query(value = "select * from tenant_probe where valeur = :valeur", nativeQuery = true)
    List<TenantProbe> natif(@Param("valeur") String valeur);

    @Modifying
    @Transactional
    @Query("update TenantProbe p set p.valeur = :valeur where p.id = :id")
    int majJpql(@Param("id") UUID id, @Param("valeur") String valeur);

    @Modifying
    @Transactional
    @Query("delete from TenantProbe p where p.id = :id")
    int supprimerJpql(@Param("id") UUID id);
}
