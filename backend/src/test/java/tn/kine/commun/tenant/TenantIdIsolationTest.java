package tn.kine.commun.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import tn.kine.AbstractIntegrationTest;
import tn.kine.utilisateur.domain.Role;
import tn.kine.utilisateur.service.UtilisateurPrincipal;

/**
 * Preuve du risque @TenantId (ADR-002, plan section 8) : accès croisés entre deux cabinets sur une entité sonde.
 * Les entités S1 (cabinet, utilisateur, audit_log) n'utilisent pas @TenantId ; ce test valide le mécanisme pour S2+.
 */
class TenantIdIsolationTest extends AbstractIntegrationTest {

    @Autowired TenantProbeRepository repo;

    final UUID cabinetA = UUID.randomUUID();
    final UUID cabinetB = UUID.randomUUID();
    UUID idA;
    UUID idB;

    static void agirCommeCabinet(UUID cabinetId) {
        UtilisateurPrincipal p = new UtilisateurPrincipal(UUID.randomUUID(), cabinetId, "u@example.test", "U", null,
                Role.KINE, false, java.util.Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(p, null, p.getAuthorities()));
    }

    @BeforeEach
    void donnees() {
        proprietaire().execute("truncate table tenant_probe");
        agirCommeCabinet(cabinetA);
        idA = repo.save(new TenantProbe("a")).getId();
        agirCommeCabinet(cabinetB);
        idB = repo.save(new TenantProbe("b")).getId();
        agirCommeCabinet(cabinetA);
    }

    @AfterEach
    void nettoyer() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void la_valeur_du_tenant_est_posee_a_l_insertion() {
        assertThat(proprietaire().queryForObject("select cabinet_id from tenant_probe where id = ?", UUID.class, idB))
                .isEqualTo(cabinetB);
    }

    @Test
    void findById_findAll_exists_count_ne_voient_pas_l_autre_cabinet() {
        assertThat(repo.findById(idB)).isEmpty();
        assertThat(repo.findById(idA)).isPresent();
        assertThat(repo.existsById(idB)).isFalse();
        assertThat(repo.findAll()).extracting(TenantProbe::getId).containsExactly(idA);
        assertThat(repo.count()).isEqualTo(1);
    }

    @Test
    void requetes_derivees_et_jpql_sont_filtrees() {
        assertThat(repo.findByValeur("b")).isEmpty();
        assertThat(repo.jpql("b")).isEmpty();
        assertThat(repo.jpql("a")).hasSize(1);
    }

    @Test
    void jpql_de_modification_et_de_suppression_sont_filtrees() {
        assertThat(repo.majJpql(idB, "pirate")).isZero();
        assertThat(repo.supprimerJpql(idB)).isZero();
        repo.deleteById(idB);
        assertThat(proprietaire().queryForObject("select valeur from tenant_probe where id = ?", String.class, idB)).isEqualTo("b");
    }

    @Test
    void save_d_un_id_appartenant_a_un_autre_cabinet_n_ecrase_rien() {
        assertThatThrownBy(() -> repo.save(new TenantProbe(idB, "ecrase"))).isInstanceOf(Exception.class);
        assertThat(proprietaire().queryForObject("select valeur from tenant_probe where id = ?", String.class, idB)).isEqualTo("b");
    }

    @Test
    void sans_authentification_rien_n_est_visible_echec_ferme() {
        SecurityContextHolder.clearContext();
        assertThat(repo.findAll()).isEmpty();
        assertThat(repo.findById(idA)).isEmpty();
    }

    @Test
    void les_requetes_natives_NE_SONT_PAS_filtrees_donc_interdites_sauf_revue() {
        // Preuve du risque documenté dans ADR-002 : une requête native voit les deux cabinets.
        assertThat(repo.natif("b")).hasSize(1);
    }
}
