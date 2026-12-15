package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;
import tn.kine.audit.AuditAction;
import tn.kine.audit.service.AuditService;
import tn.kine.support.ClientHttp;

/**
 * Échec fermé (ADR-006) et ROLLBACK après allocation du numéro : si l'audit échoue après l'insertion du paiement et du reçu, rien n'est écrit et le numéro
 * de reçu n'est PAS consommé (le paiement suivant reçoit R-0001). Cas simulé par un espion sur AuditService.
 */
class PaiementAuditEchecTest extends FacturationTestBase {

    @MockitoSpyBean AuditService audit;
    @Autowired TransactionTemplate tx;

    private void echouerSur(AuditAction action) {
        tx.executeWithoutResult(s -> doThrow(new IllegalStateException("audit en panne")).when(audit)
                .enregistrer(eq(action), any(), any(), any(), any()));
    }

    private void retablir() {
        org.mockito.Mockito.reset(audit);
    }

    @Test
    void si_l_audit_du_paiement_echoue_ni_paiement_ni_recu_et_le_numero_de_recu_n_est_pas_consomme() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        echouerSur(AuditAction.CREATE_PAIEMENT);
        String corps = payer(kine, enc, 15_000, "ESPECES").andExpect(status().isInternalServerError()).andReturn().getResponse().getContentAsString();
        assertThat(corps).doesNotContain("Fictif").doesNotContain("Amel");
        assertThat(compter("select count(*) from paiement_patient")).isZero();
        assertThat(compter("select count(*) from recu")).isZero();
        assertThat(compter("select count(*) from compteur_numerotation where type = 'RECU'")).as("le compteur est annulé avec la transaction").isZero();
        retablir();
        payer(kine, enc, 15_000, "ESPECES").andExpect(status().isCreated()).andExpect(jsonPath("$.recu.numeroAffiche").value("R-0001/2026"));
    }

    @Test
    void si_l_audit_de_la_facture_automatique_echoue_le_paiement_est_annule_aussi_et_aucun_numero_de_facture_n_est_consomme() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 11_500);
        echouerSur(AuditAction.CREATE_FACTURE);
        payer(kine, enc, 11_500, "ESPECES").andExpect(status().isInternalServerError());
        assertThat(compter("select count(*) from paiement_patient")).isZero();
        assertThat(compter("select count(*) from facture")).isZero();
        assertThat(compter("select count(*) from compteur_numerotation")).isZero();
        retablir();
        payer(kine, enc, 11_500, "ESPECES").andExpect(status().isCreated()).andExpect(jsonPath("$.facture.numeroAffiche").value("E-0001/2026"));
    }
}
