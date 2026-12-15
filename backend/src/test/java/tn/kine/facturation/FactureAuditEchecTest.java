package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;
import tn.kine.audit.AuditAction;
import tn.kine.audit.service.AuditService;
import tn.kine.support.ClientHttp;

/**
 * S6a T3 : un échec APRÈS l'allocation du numéro annule tout, y compris l'incrément du compteur : le numéro est réutilisé, aucun trou (ADR-016). L'échec
 * est simulé par l'audit (écrit après l'insertion du document, donc après l'allocation) ; échec fermé (ADR-006) : rien n'est servi sans trace.
 */
class FactureAuditEchecTest extends FacturationTestBase {

    @MockitoSpyBean AuditService audit;
    @Autowired TransactionTemplate tx;

    private ClientHttp kine;

    @BeforeEach
    void connecterKine() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kine = connecte(KINE_A);
    }

    private void echouerSur(AuditAction action) {
        tx.executeWithoutResult(s -> doThrow(new IllegalStateException("audit en panne")).when(audit).enregistrer(eq(action), any(), any(), any(), any()));
    }

    private void retablir() {
        org.mockito.Mockito.reset(audit);
    }

    @Test
    void un_echec_apres_l_allocation_annule_la_facture_et_le_compteur_et_le_meme_numero_est_redonne() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        echouerSur(AuditAction.CREATE_FACTURE);
        emettreFacture(kine, enc).andExpect(status().isInternalServerError());
        assertThat(compter("select count(*) from facture")).isZero();
        assertThat(compter("select count(*) from compteur_numerotation")).as("l'incrément du compteur est annulé avec la transaction").isZero();

        retablir();
        emettreFacture(kine, enc).andExpect(status().isCreated()).andExpect(jsonPath("$.numero").value(1));
        assertContinuite(cabinetA.id(), true, 2026);
    }

    @Test
    void un_echec_d_audit_d_avoir_annule_l_avoir_laisse_la_facture_emise_et_ne_consomme_aucun_numero() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        String facture = lire(emettreFacture(kine, enc).andExpect(status().isCreated()), "$.id");
        echouerSur(AuditAction.CREATE_AVOIR);
        avoir(kine, UUID.fromString(facture), "AUTRE").andExpect(status().isInternalServerError());
        assertThat(compter("select count(*) from facture where type = 'AVOIR'")).isZero();
        assertThat(sql("select statut from facture where id = ?", UUID.fromString(facture))).isEqualTo("EMISE");
        assertThat(proprietaire().queryForObject("select dernier_numero from compteur_numerotation", Integer.class)).isEqualTo(1);

        retablir();
        avoir(kine, UUID.fromString(facture), "AUTRE").andExpect(status().isCreated()).andExpect(jsonPath("$.numero").value(2));
        assertContinuite(cabinetA.id(), true, 2026);
    }

    @Test
    void si_l_audit_de_lecture_echoue_aucune_facture_n_est_servie() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        String facture = lire(emettreFacture(kine, enc).andExpect(status().isCreated()), "$.id");
        echouerSur(AuditAction.READ_FACTURE);
        String corps = kine.get(FACTURES + "/" + facture).andExpect(status().isInternalServerError()).andReturn().getResponse().getContentAsString();
        assertThat(corps).doesNotContain("Sami").doesNotContain("Fictif");
        assertSansMontant(corps, 26_500);
        assertThat(compterAudit(cabinetA.id(), "READ_FACTURE")).isZero();
    }
}
