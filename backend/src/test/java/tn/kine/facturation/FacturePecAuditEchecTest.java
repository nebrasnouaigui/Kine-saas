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
 * S6b T3 et T5 : un échec APRÈS l'allocation du numéro annule tout (facture, lignes, incrément du compteur) : le même numéro est servi à la reprise, aucun trou
 * (ADR-016) ; échec d'audit = échec fermé (ADR-006), y compris pour les lectures. L'échec est simulé par l'audit (écrit après l'insertion, donc après l'allocation).
 */
class FacturePecAuditEchecTest extends FacturePecTestBase {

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
    void un_echec_apres_l_allocation_annule_la_facture_les_lignes_et_le_compteur_et_le_meme_numero_est_redonne() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 10, 10);
        echouerSur(AuditAction.CREATE_FACTURE);
        generer(kine, d.pec(), 10, 115_000L).andExpect(status().isInternalServerError());
        assertThat(compter("select count(*) from facture")).isZero();
        assertThat(compter("select count(*) from facture_seance")).isZero();
        assertThat(compter("select count(*) from compteur_numerotation")).as("l'incrément du compteur est annulé avec la transaction").isZero();

        retablir();
        generer(kine, d.pec(), 10, 115_000L).andExpect(status().isCreated()).andExpect(jsonPath("$.numero").value(1));
        assertThat(compter("select count(*) from facture_seance where not liberee")).isEqualTo(10);
        assertContinuite(cabinetA.id(), true, 2026);
    }

    @Test
    void si_l_audit_de_lecture_echoue_aucune_facture_n_est_servie() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID facture = facturePecGeneree(kine, d.pec());
        echouerSur(AuditAction.READ_FACTURE);
        String corps = lireFacturePec(kine, facture).andExpect(status().isInternalServerError()).andReturn().getResponse().getContentAsString();
        assertThat(corps).doesNotContain("Amel").doesNotContain("Fictif");
        assertSansMontant(corps, 34_500);
        generer(kine, d.pec(), 3, 34_500L).andExpect(status().isInternalServerError()); // la redemande est aussi une lecture auditée
        assertThat(compterAudit(cabinetA.id(), "READ_FACTURE")).isZero();
    }

    @Test
    void un_echec_d_audit_d_avoir_annule_l_avoir_laisse_la_facture_emise_les_lignes_prises_et_ne_consomme_aucun_numero() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID facture = facturePecGeneree(kine, d.pec());
        echouerSur(AuditAction.CREATE_AVOIR);
        avoirPec(kine, facture, "AUTRE").andExpect(status().isInternalServerError());
        assertThat(compter("select count(*) from facture where type = 'AVOIR'")).isZero();
        assertThat(sql("select statut from facture where id = ?", facture)).isEqualTo("EMISE");
        assertThat(compter("select count(*) from facture_seance where liberee")).as("les lignes ne sont pas libérées").isZero();
        assertThat(compter("select dernier_numero from compteur_numerotation")).isEqualTo(1);

        retablir();
        avoirPec(kine, facture, "AUTRE").andExpect(status().isCreated()).andExpect(jsonPath("$.numero").value(2));
        assertThat(compter("select count(*) from facture_seance where liberee")).isEqualTo(3);
        assertContinuite(cabinetA.id(), true, 2026);
    }
}
