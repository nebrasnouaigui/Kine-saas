package tn.kine.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tn.kine.audit.service.NomsPatients;
import tn.kine.support.AbstractApiTest;
import tn.kine.support.ClientHttp;

/** ressourceLibelle : calculé à la lecture, jamais stocké (ADR-006 amendement). Données fictives uniquement. */
class AuditRessourceLibelleTest extends AbstractApiTest {

    @MockitoBean NomsPatients nomsPatients;

    private void inserer(UUID cabinetId, UUID auteur, String action, String type, UUID ressourceId, UUID patientId, Instant quand) {
        proprietaire().update("insert into audit_log (id, cabinet_id, utilisateur_id, action, ressource_type, ressource_id, patient_id, occurred_at)"
                + " values (?,?,?,?,?,?,?,?)", UUID.randomUUID(), cabinetId, auteur, action, type, ressourceId, patientId,
                java.sql.Timestamp.from(quand));
    }

    @Test
    void libelle_patient_si_patientId_utilisateur_si_type_UTILISATEUR_sinon_null() throws Exception {
        UUID patient = UUID.randomUUID();
        UUID patientDisparu = UUID.randomUUID();
        Mockito.when(nomsPatients.noms(ArgumentMatchers.eq(cabinetA.id()), ArgumentMatchers.anyCollection()))
                .thenReturn(Map.of(patient, "Patient Fictif"));
        inserer(cabinetA.id(), kineA.id(), "READ_PATIENT", "PATIENT", patient, patient, instant("2026-11-01T10:00:00Z"));
        inserer(cabinetA.id(), kineA.id(), "READ_PATIENT", "PATIENT", patientDisparu, patientDisparu, instant("2026-11-02T10:00:00Z"));
        inserer(cabinetA.id(), kineA.id(), "CREATE_UTILISATEUR", "UTILISATEUR", secretaireA.id(), null, instant("2026-11-03T10:00:00Z"));
        inserer(cabinetA.id(), null, "LOGIN_ECHEC", null, null, null, instant("2026-11-04T10:00:00Z"));
        inserer(cabinetA.id(), kineA.id(), "CREATE_UTILISATEUR", "UTILISATEUR", UUID.randomUUID(), null, instant("2026-11-05T10:00:00Z"));
        ClientHttp kine = connecte("kine.a@a.example.test");

        // du plus récent au plus ancien ; les lignes de l'API (LOGIN, READ_AUDIT) sont postérieures à "to"
        kine.get("/api/v1/audit-logs?to=2026-11-06").andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].ressourceLibelle").value(org.hamcrest.Matchers.nullValue())) // utilisateur inexistant
                .andExpect(jsonPath("$.content[1].ressourceLibelle").value(org.hamcrest.Matchers.nullValue())) // pas de ressource
                .andExpect(jsonPath("$.content[2].ressourceLibelle").value("Secretaire A"))
                .andExpect(jsonPath("$.content[3].ressourceLibelle").value(org.hamcrest.Matchers.nullValue())) // patient disparu
                .andExpect(jsonPath("$.content[4].ressourceLibelle").value("Patient Fictif"));
    }

    @Test
    void une_ligne_de_pec_porte_le_nom_du_patient_comme_libelle_jamais_un_numero_d_assure() throws Exception {
        UUID patient = UUID.randomUUID();
        UUID pec = UUID.randomUUID();
        Mockito.when(nomsPatients.noms(ArgumentMatchers.eq(cabinetA.id()), ArgumentMatchers.anyCollection())).thenReturn(Map.of(patient, "Patient Fictif"));
        inserer(cabinetA.id(), kineA.id(), "READ_PEC", "PEC", pec, patient, instant("2026-11-01T10:00:00Z"));
        connecte("kine.a@a.example.test").get("/api/v1/audit-logs?to=2026-11-02").andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].ressourceType").value("PEC")).andExpect(jsonPath("$.content[0].ressourceLibelle").value("Patient Fictif"));
    }

    @Test
    void une_ligne_de_jour_ferie_n_a_ni_patient_ni_libelle_de_ressource() throws Exception {
        UUID ferie = UUID.randomUUID();
        proprietaire().update("insert into audit_log (id, cabinet_id, utilisateur_id, action, ressource_type, ressource_id, details, occurred_at)"
                + " values (?,?,?,?,?,?,?::jsonb,?)", UUID.randomUUID(), cabinetA.id(), kineA.id(), "CREATE_JOUR_FERIE", "JOUR_FERIE", ferie,
                "{\"jour\":\"2026-12-16\",\"libelle\":\"Ferie fictif\"}", java.sql.Timestamp.from(instant("2026-11-01T10:00:00Z")));
        connecte("kine.a@a.example.test").get("/api/v1/audit-logs?to=2026-11-02").andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].action").value("CREATE_JOUR_FERIE"))
                .andExpect(jsonPath("$.content[0].ressourceType").value("JOUR_FERIE"))
                .andExpect(jsonPath("$.content[0].ressourceLibelle").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.content[0].patientId").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void le_libelle_n_est_jamais_stocke() {
        assertThat(proprietaire().queryForList(
                "select column_name from information_schema.columns where table_name = 'audit_log'", String.class))
                .noneMatch(c -> c.contains("libelle"));
    }
}
