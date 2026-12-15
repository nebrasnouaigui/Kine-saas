package tn.kine.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import tn.kine.support.AbstractApiTest;
import tn.kine.support.ClientHttp;

class AuditApiTest extends AbstractApiTest {

    @Test
    void critere7_le_journal_liste_utilisateur_action_ressource_horodatage_du_plus_recent_au_plus_ancien() throws Exception {
        horloge.fixer(instant("2026-11-10T10:00:00Z"));
        connecte("kine.a@a.example.test");
        horloge.fixer(instant("2026-11-12T10:00:00Z"));
        connecte("secretaire.a@a.example.test");
        horloge.fixer(instant("2026-11-14T10:00:00Z"));
        ClientHttp kine = connecte("kine.a@a.example.test");

        kine.get("/api/v1/audit-logs").andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.content[0].occurredAt").value(org.hamcrest.Matchers.startsWith("2026-11-14T10:00:00")))
                .andExpect(jsonPath("$.content[2].occurredAt").value(org.hamcrest.Matchers.startsWith("2026-11-10T10:00:00")))
                .andExpect(jsonPath("$.content[0].action").value("LOGIN"))
                .andExpect(jsonPath("$.content[0].utilisateurId").value(kineA.id().toString()))
                .andExpect(jsonPath("$.content[0].utilisateurNom").value("Kine A"))
                .andExpect(jsonPath("$.content[0].ressourceType").value("UTILISATEUR"))
                .andExpect(jsonPath("$.content[0].ip").isNotEmpty());
    }

    @Test
    void critere7_filtres_date_action_utilisateur_et_pagination() throws Exception {
        horloge.fixer(instant("2026-11-10T10:00:00Z"));
        connecte("kine.a@a.example.test");
        horloge.fixer(instant("2026-11-12T10:00:00Z"));
        connecte("secretaire.a@a.example.test");
        client().login("secretaire.a@a.example.test", "mauvais-mot-de-passe-1");
        horloge.fixer(instant("2026-11-14T22:30:00Z")); // 23:30 à Tunis (UTC+1) : toujours le 14
        ClientHttp kine = connecte("kine.a@a.example.test");

        kine.get("/api/v1/audit-logs?from=2026-11-12&to=2026-11-12").andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
        kine.get("/api/v1/audit-logs?from=2026-11-13").andExpect(jsonPath("$.totalElements").value(2)); // dont READ_AUDIT à venir exclu
        kine.get("/api/v1/audit-logs?to=2026-11-11").andExpect(jsonPath("$.totalElements").value(1));
        kine.get("/api/v1/audit-logs?to=2026-11-14&from=2026-11-14&action=LOGIN").andExpect(jsonPath("$.totalElements").value(1));
        kine.get("/api/v1/audit-logs?action=LOGIN_ECHEC").andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].utilisateurId").value(secretaireA.id().toString()));
        kine.get("/api/v1/audit-logs?utilisateurId=" + secretaireA.id() + "&action=LOGIN")
                .andExpect(jsonPath("$.totalElements").value(1));
        kine.get("/api/v1/audit-logs?size=2&page=0&action=LOGIN").andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements").value(3));
        kine.get("/api/v1/audit-logs?size=2&page=1&action=LOGIN").andExpect(jsonPath("$.content", hasSize(1)));
        kine.get("/api/v1/audit-logs?size=101").andExpect(status().isBadRequest());
        kine.get("/api/v1/audit-logs?page=2147483647&size=100").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        kine.get("/api/v1/audit-logs?page=10001").andExpect(status().isBadRequest());
        kine.get("/api/v1/audit-logs?action=INCONNUE").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        kine.get("/api/v1/audit-logs?from=pas-une-date").andExpect(status().isBadRequest());
    }

    @Test
    void critere7_la_consultation_est_elle_meme_auditee() throws Exception {
        ClientHttp kine = connecte("kine.a@a.example.test");
        kine.get("/api/v1/audit-logs").andExpect(status().isOk());
        assertThat(compterAudit(cabinetA.id(), "READ_AUDIT")).isEqualTo(1);
        kine.get("/api/v1/audit-logs?action=READ_AUDIT").andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void critere4_isolation_le_journal_de_A_ne_contient_aucune_ligne_de_B() throws Exception {
        connecte("kine.b@b.example.test");
        client().login("secretaire.b@b.example.test", "mauvais-mot-de-passe-1");
        ClientHttp kineA2 = connecte("kine.a@a.example.test");

        Set<UUID> idsB = new HashSet<>(idsAudit(cabinetB.id()));
        assertThat(idsB).isNotEmpty();
        String corps = kineA2.get("/api/v1/audit-logs?size=100").andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode contenu = new ObjectMapper().readTree(corps).get("content");
        assertThat(contenu).isNotEmpty();
        contenu.forEach(n -> {
            assertThat(idsB).doesNotContain(UUID.fromString(n.get("id").asText()));
            assertThat(n.get("utilisateurId").asText()).isIn(kineA.id().toString(), secretaireA.id().toString());
        });
        kineA2.get("/api/v1/audit-logs?utilisateurId=" + kineB.id()).andExpect(jsonPath("$.totalElements").value(0));
        kineA2.get("/api/v1/audit-logs?size=100").andExpect(jsonPath("$.content[*].ressourceId",
                everyItem(is(org.hamcrest.Matchers.not(kineB.id().toString())))));
    }

    @Test
    void le_journal_est_refuse_a_la_secretaire() throws Exception {
        connecte("secretaire.a@a.example.test").get("/api/v1/audit-logs").andExpect(status().isForbidden());
        assertThat(compterAudit(cabinetA.id(), "READ_AUDIT")).isZero();
    }

    @Test
    void le_role_applicatif_est_en_ajout_seul_sur_audit_log() {
        connecte_ou_non();
        UUID id = idsAudit(cabinetA.id()).get(0);
        assertThatThrownBy(() -> jdbcApplication.update("update audit_log set action = 'LOGOUT' where id = ?", id))
                .isInstanceOf(DataAccessException.class).rootCause().hasMessageContaining("permission denied");
        assertThatThrownBy(() -> jdbcApplication.update("delete from audit_log where id = ?", id))
                .isInstanceOf(DataAccessException.class).rootCause().hasMessageContaining("permission denied");
        assertThatThrownBy(() -> jdbcApplication.execute("truncate table audit_log"))
                .isInstanceOf(DataAccessException.class).rootCause().hasMessageContaining("permission denied");
        assertThat(jdbcApplication.queryForObject("select count(*) from audit_log", Integer.class)).isPositive();
    }

    private void connecte_ou_non() {
        try {
            connecte("kine.a@a.example.test");
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void from_apres_to_donne_400_sur_le_champ_to_sans_auditer() throws Exception {
        ClientHttp kine = connecte("kine.a@a.example.test");
        kine.get("/api/v1/audit-logs?from=2026-11-14&to=2026-11-13").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("to"));
        assertThat(compterAudit(cabinetA.id(), "READ_AUDIT")).isZero();
        kine.get("/api/v1/audit-logs?from=2026-11-14&to=2026-11-14").andExpect(status().isOk());
    }
}
