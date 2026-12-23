package tn.kine.facturation;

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

/** Échec fermé (ADR-006) : si l'audit échoue, l'opération échoue et rien n'est écrit ni servi. Cas simulé par un espion sur AuditService. */
class EncaissementAuditEchecTest extends FacturationTestBase {

    @MockitoSpyBean AuditService audit;
    @Autowired TransactionTemplate tx;

    private void echouerSur(AuditAction action) {
        tx.executeWithoutResult(s -> doThrow(new IllegalStateException("audit en panne")).when(audit)
                .enregistrer(eq(action), any(), any(), any(), any()));
    }

    @Test
    void si_l_audit_de_creation_echoue_l_encaissement_n_est_pas_cree() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID rdv = seanceEffectuee(kine, patient(kine, "Sami"), "2026-12-07", "09:00");
        echouerSur(AuditAction.CREATE_ENCAISSEMENT);
        ouvrir(kine, rdv, 26_500L).andExpect(status().isInternalServerError());
        assertThat(compter("select count(*) from encaissement")).isZero();
    }

    @Test
    void si_l_audit_de_lecture_echoue_aucune_donnee_n_est_servie() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID rdv = seanceEffectuee(kine, patient(kine, "Sami"), "2026-12-07", "09:00");
        UUID enc = encaissementOuvert(kine, rdv, 26_500L);
        echouerSur(AuditAction.READ_ENCAISSEMENT);
        String corps = kine.get(ENC + "/" + enc).andExpect(status().isInternalServerError()).andReturn().getResponse().getContentAsString();
        assertThat(corps).doesNotContain("Fictif").doesNotContain("Sami");
        assertSansMontant(corps, 26_500);
        assertThat(compterAudit(cabinetA.id(), "READ_ENCAISSEMENT")).isZero();
    }
}
