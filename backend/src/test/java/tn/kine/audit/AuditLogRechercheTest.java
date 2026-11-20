package tn.kine.audit;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import tn.kine.audit.domain.AuditLog;
import tn.kine.audit.domain.AuditLogRepository;
import tn.kine.support.AbstractApiTest;

/** A-6b : la recherche du journal exige le cabinet dans sa signature (plus de JpaSpecificationExecutor ni de findAll générique). */
class AuditLogRechercheTest extends AbstractApiTest {

    static final Instant T0 = Instant.parse("2026-11-10T10:00:00Z");

    @Autowired AuditLogRepository repository;

    UUID u1 = UUID.randomUUID();
    UUID u2 = UUID.randomUUID();

    private void ajouter(UUID cabinet, UUID utilisateur, AuditAction action, Instant quand, String requestId) {
        repository.save(new AuditLog(cabinet, utilisateur, action, TypeRessource.UTILISATEUR, null, null, quand, "192.0.2.1", requestId, Map.of()));
    }

    @BeforeEach
    void jeu() {
        ajouter(cabinetA.id(), u1, AuditAction.LOGIN, T0, "t-1");
        ajouter(cabinetA.id(), u1, AuditAction.LOGOUT, T0.plusSeconds(60), "t-2");
        ajouter(cabinetA.id(), u2, AuditAction.LOGIN, T0.plusSeconds(120), "t-3");
        ajouter(cabinetB.id(), u1, AuditAction.LOGIN, T0.plusSeconds(30), "t-4");
        ajouter(cabinetB.id(), u2, AuditAction.LOGOUT, T0.plusSeconds(90), "t-5");
    }

    @Test
    void ne_renvoie_que_les_lignes_du_cabinet_demande_du_plus_recent_au_plus_ancien() {
        Page<AuditLog> p = repository.rechercher(cabinetA.id(), null, null, null, null, null, 0, 10);
        assertThat(p.getTotalElements()).isEqualTo(3);
        assertThat(p.getContent()).extracting(AuditLog::getOccurredAt).containsExactly(T0.plusSeconds(120), T0.plusSeconds(60), T0);
        assertThat(p.getContent()).allMatch(l -> l.getCabinetId().equals(cabinetA.id()));
        assertThat(repository.rechercher(cabinetB.id(), null, null, null, null, null, 0, 10).getTotalElements()).isEqualTo(2);
    }

    @Test
    void un_cabinet_sans_ligne_donne_une_page_vide() {
        assertThat(repository.rechercher(UUID.randomUUID(), null, null, null, null, null, 0, 10).getTotalElements()).isZero();
    }

    @Test
    void filtres_utilisateur_action_et_periode_et_pagination() {
        assertThat(repository.rechercher(cabinetA.id(), null, null, u1, null, null, 0, 10).getTotalElements()).isEqualTo(2);
        assertThat(repository.rechercher(cabinetA.id(), null, null, null, null, AuditAction.LOGIN, 0, 10).getTotalElements()).isEqualTo(2);
        assertThat(repository.rechercher(cabinetA.id(), T0.plusSeconds(30), T0.plusSeconds(100), null, null, null, 0, 10).getContent())
                .extracting(AuditLog::getOccurredAt).containsExactly(T0.plusSeconds(60));
        Page<AuditLog> page2 = repository.rechercher(cabinetA.id(), null, null, null, null, null, 1, 2);
        assertThat(page2.getTotalElements()).isEqualTo(3);
        assertThat(page2.getContent()).hasSize(1);
    }

    @Test
    void filtre_patient_ne_renvoie_que_les_lignes_de_ce_patient_du_cabinet() {
        UUID patient = UUID.randomUUID();
        repository.save(new AuditLog(cabinetA.id(), u1, AuditAction.READ_PATIENT, TypeRessource.PATIENT, patient, patient, T0.plusSeconds(10), "192.0.2.1", "t-6", Map.of()));
        repository.save(new AuditLog(cabinetB.id(), u1, AuditAction.READ_PATIENT, TypeRessource.PATIENT, patient, patient, T0.plusSeconds(11), "192.0.2.1", "t-7", Map.of()));

        assertThat(repository.rechercher(cabinetA.id(), null, null, null, patient, null, 0, 10).getContent())
                .extracting(AuditLog::getRessourceId).containsExactly(patient);
        assertThat(repository.rechercher(cabinetA.id(), null, null, null, UUID.randomUUID(), null, 0, 10).getTotalElements()).isZero();
        assertThat(repository.rechercher(cabinetB.id(), null, null, null, patient, null, 0, 10).getTotalElements()).isEqualTo(1); // le sien, jamais celui de A
    }

    @Test
    void le_chargeur_de_demo_detecte_son_jeu_par_cabinet() {
        assertThat(repository.existsByCabinetIdAndRequestIdStartingWith(cabinetA.id(), "t-")).isTrue();
        assertThat(repository.existsByCabinetIdAndRequestIdStartingWith(cabinetA.id(), "demo-")).isFalse();
        assertThat(repository.existsByCabinetIdAndRequestIdStartingWith(UUID.randomUUID(), "t-")).isFalse();
    }
}
