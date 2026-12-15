package tn.kine.patient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;
import tn.kine.audit.AuditAction;
import tn.kine.audit.service.AuditService;
import tn.kine.support.ClientHttp;

/** Échec fermé (ADR-006) : si l'audit échoue, l'opération échoue et rien n'est écrit. Cas simulé par un espion sur AuditService. */
class PatientAuditEchecTest extends PatientTestBase {

    @MockitoSpyBean AuditService audit;
    @Autowired TransactionTemplate tx;

    /** Le stubbing passe par une transaction : l'espion enveloppe un bean transactionnel (propagation MANDATORY). */
    private void echouerSur(AuditAction action) {
        tx.executeWithoutResult(s -> doThrow(new IllegalStateException("audit en panne")).when(audit)
                .enregistrer(eq(action), any(), any(), any(), any()));
    }

    @Test
    void si_l_audit_de_creation_echoue_la_fiche_n_est_pas_creee() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        echouerSur(AuditAction.CREATE_PATIENT);

        secretaire.post(API, corps("Fictif", "Amel")).andExpect(status().isInternalServerError());

        assertThat(compter("select count(*) from patient")).isZero();
    }

    @Test
    void si_l_audit_de_modification_echoue_la_modification_est_annulee() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID id = creer(secretaire, corps("Fictif", "Amel"));
        echouerSur(AuditAction.UPDATE_PATIENT);

        secretaire.put(API + "/" + id, avec(corps("Imaginaire", "Amel"), "version", 0)).andExpect(status().isInternalServerError());

        assertThat(proprietaire().queryForObject("select nom from patient where id = ?", String.class, id)).isEqualTo("Fictif");
        assertThat(proprietaire().queryForObject("select version from patient where id = ?", Long.class, id)).isZero();
    }

    @Test
    void si_l_audit_de_lecture_echoue_la_lecture_echoue_aucune_donnee_n_est_servie_sans_trace() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID id = creer(secretaire, corps("Fictif", "Amel"));
        echouerSur(AuditAction.READ_PATIENT);

        String corps = secretaire.get(API + "/" + id).andExpect(status().isInternalServerError()).andReturn().getResponse().getContentAsString();

        assertThat(corps).doesNotContain("Fictif").doesNotContain("Amel");
        assertThat(compterAudit(cabinetA.id(), "READ_PATIENT")).isZero();
    }
}
