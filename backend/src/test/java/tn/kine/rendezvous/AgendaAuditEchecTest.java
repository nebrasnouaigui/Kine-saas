package tn.kine.rendezvous;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;
import tn.kine.audit.AuditAction;
import tn.kine.audit.service.AuditService;
import tn.kine.support.ClientHttp;

/** Échec fermé (ADR-006, plan S3 test 19) : si l'audit échoue, l'opération échoue et rien n'est écrit. Espion sur AuditService. */
class AgendaAuditEchecTest extends AgendaTestBase {

    @MockitoSpyBean AuditService audit;
    @Autowired TransactionTemplate tx;

    private void echouerSur(AuditAction action) {
        tx.executeWithoutResult(s -> doThrow(new IllegalStateException("audit en panne")).when(audit)
                .enregistrer(eq(action), any(), any(), any(), any()));
    }

    @Test
    void si_l_audit_de_creation_de_serie_echoue_aucune_ligne_n_est_creee() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID patient = patient(sec, "Amel");
        echouerSur(AuditAction.CREATE_SERIE);
        creerSerie(sec, serie(patient, 5, LUN_MER_VEN, "09:00", "2026-12-07")).andExpect(status().isInternalServerError());
        assertThat(nombreSeries()).isZero();
        assertThat(nombreRendezVous()).isZero();
    }

    @Test
    void si_l_audit_de_modification_echoue_le_deplacement_est_annule() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID rdv = rendezVousUnique(sec, patient(sec, "Amel"), "2026-12-07", "09:00", null);
        echouerSur(AuditAction.UPDATE_RDV);
        sec.patch(RDV + "/" + rdv, Map.of("dureeMinutes", 60, "version", 0)).andExpect(status().isInternalServerError());
        sec.put(RDV + "/" + rdv + "/statut", Map.of("statut", "ANNULE", "version", 0)).andExpect(status().isInternalServerError());
        assertThat(sql("select statut from rendez_vous where id = ?", rdv)).isEqualTo("PLANIFIE");
        assertThat(compter("select count(*) from rendez_vous where (fin - debut) = interval '30 minutes' and version = 0")).isEqualTo(1);
    }

    @Test
    void si_l_audit_de_la_liste_echoue_aucun_rendez_vous_n_est_servi_sans_trace() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        rendezVousUnique(sec, patient(sec, "Amel"), "2026-12-07", "09:00", null);
        echouerSur(AuditAction.LIST_RDV);
        String corps = liste(sec, "2026-12-07", "2026-12-13").andExpect(status().isInternalServerError()).andReturn().getResponse().getContentAsString();
        assertThat(corps).doesNotContain("Fictif").doesNotContain("Amel");
    }

    @Test
    void si_l_audit_des_parametres_echoue_la_duree_n_est_pas_modifiee() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        echouerSur(AuditAction.UPDATE_CABINET_PARAMETRES);
        kine.patch("/api/v1/cabinet/parametres", Map.of("dureeSeanceDefautMinutes", 45)).andExpect(status().isInternalServerError());
        assertThat(sql("select duree_seance_defaut_minutes::text from cabinet where id = ?", cabinetA.id())).isEqualTo("30");
    }
}
