package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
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
 * S7a T1 et T3 (L1.15, ADR-006) : chaque appel sur une déclaration écrit UNE ligne de journal dans la MÊME transaction (échec fermé : si l'audit échoue, l'action échoue
 * et rien n'est écrit). {@code ressource_type = DECLARATION}, {@code patient_id} nul, des identifiants et des nombres dans {@code details}, jamais un nom. Aucune ligne pour
 * un refus (403, 404, 409).
 */
class DeclarationAuditTest extends DeclarationTestBase {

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

    private String ligne(String action, String colonne) {
        return proprietaire().queryForObject("select " + colonne + " from audit_log where cabinet_id = ? and action = ? order by occurred_at desc limit 1", String.class,
                cabinetA.id(), action);
    }

    @Test
    void la_creation_ecrit_une_ligne_create_declaration_sans_patient_ni_nom() throws Exception {
        UUID id = declarationCreee(kine, "13");
        assertThat(compterAudit(cabinetA.id(), "CREATE_DECLARATION")).isEqualTo(1);
        assertThat(ligne("CREATE_DECLARATION", "ressource_type")).isEqualTo("DECLARATION");
        assertThat(ligne("CREATE_DECLARATION", "ressource_id")).isEqualTo(id.toString());
        assertThat(ligne("CREATE_DECLARATION", "patient_id")).isNull();
        assertThat(ligne("CREATE_DECLARATION", "utilisateur_id")).isEqualTo(kineA.id().toString());
        assertThat(ligne("CREATE_DECLARATION", "details->>'bureauCnam'")).isEqualTo("13");
    }

    @Test
    void la_lecture_du_detail_ecrit_une_seule_ligne_par_appel_meme_avec_plusieurs_factures() throws Exception {
        UUID patient = patientDe(kine, "Amel");
        FactureSql f1 = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-11"));
        FactureSql f2 = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-11"));
        UUID id = declarationCreee(kine, "13");
        ajouter(kine, id, f1.id(), f2.id()).andExpect(status().isOk());
        detail(kine, id).andExpect(status().isOk());
        assertThat(compterAudit(cabinetA.id(), "READ_DECLARATION")).isEqualTo(1);
        assertThat(ligne("READ_DECLARATION", "patient_id")).as("une ligne par déclaration, pas par patient").isNull();
        assertThat(ligne("READ_DECLARATION", "details->>'nbFactures'")).isEqualTo("2");
        assertThat(ligne("READ_DECLARATION", "details->>'totalTtcMillimes'")).isEqualTo("230000");
        assertThat(compterAudit(cabinetA.id(), "READ_FACTURE")).as("pas de ligne par facture pour le détail").isZero();
    }

    @Test
    void la_liste_ecrit_une_ligne_list_declaration() throws Exception {
        declarationCreee(kine, "13");
        kine.get(DECLARATIONS + "?statut=BROUILLON&size=5").andExpect(status().isOk());
        assertThat(compterAudit(cabinetA.id(), "LIST_DECLARATION")).isEqualTo(1);
        assertThat(ligne("LIST_DECLARATION", "details->>'statut'")).isEqualTo("BROUILLON");
        assertThat(ligne("LIST_DECLARATION", "patient_id")).isNull();
    }

    @Test
    void le_changement_de_bureau_ecrit_update_declaration_operation_bureau() throws Exception {
        UUID id = declarationCreee(kine, "13");
        changerBureau(kine, id, "99").andExpect(status().isOk());
        assertThat(compterAudit(cabinetA.id(), "UPDATE_DECLARATION")).isEqualTo(1);
        assertThat(ligne("UPDATE_DECLARATION", "details->>'operation'")).isEqualTo("BUREAU");
        assertThat(ligne("UPDATE_DECLARATION", "details->>'ancien'")).isEqualTo("13");
        assertThat(ligne("UPDATE_DECLARATION", "details->>'nouveau'")).isEqualTo("99");
        assertThat(ligne("UPDATE_DECLARATION", "ressource_id")).isEqualTo(id.toString());
    }

    @Test
    void l_ajout_et_le_retrait_ecrivent_update_declaration_avec_les_identifiants_et_jamais_de_nom() throws Exception {
        UUID patient = patientDe(kine, "Amel");
        FactureSql f = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-11"));
        UUID id = declarationCreee(kine, "13");
        ajouter(kine, id, f.id()).andExpect(status().isOk());
        retirer(kine, id, f.id()).andExpect(status().isOk());
        assertThat(compterAudit(cabinetA.id(), "UPDATE_DECLARATION")).isEqualTo(2);
        assertThat(proprietaire().queryForList("select details->>'operation' from audit_log where cabinet_id = ? and action = 'UPDATE_DECLARATION' order by occurred_at, id",
                String.class, cabinetA.id())).containsExactly("AJOUT", "RETRAIT");
        assertThat(proprietaire().queryForObject("select details->'factureIds'->>0 from audit_log where cabinet_id = ? and details->>'operation' = 'AJOUT'",
                String.class, cabinetA.id())).isEqualTo(f.id().toString());
        assertThat(proprietaire().queryForObject("select details->>'factureId' from audit_log where cabinet_id = ? and details->>'operation' = 'RETRAIT'",
                String.class, cabinetA.id())).isEqualTo(f.id().toString());
        assertThat(proprietaire().queryForObject("select count(*) from audit_log where cabinet_id = ? and action like '%DECLARATION' and (details::text ilike '%Fictif%'"
                + " or details::text ilike '%Amel%' or details::text ilike '%Kine%' or patient_id is not null)", Integer.class, cabinetA.id()))
                .as("aucun nom, aucun patient dans le journal de la déclaration").isZero();
    }

    @Test
    void un_refus_n_ecrit_aucune_ligne() throws Exception {
        UUID id = declarationCreee(kine, "13");
        int avant = compter("select count(*) from audit_log where action <> 'LOGIN'");
        detail(kine, UUID.randomUUID()).andExpect(status().isNotFound());
        changerBureau(kine, UUID.randomUUID(), "99").andExpect(status().isNotFound());
        ajouter(kine, id, UUID.randomUUID()).andExpect(status().isNotFound());
        retirer(kine, id, UUID.randomUUID()).andExpect(status().isNotFound());
        creerDeclaration(kine, null).andExpect(status().isBadRequest());
        connecte(SECRETAIRE_A).get(DECLARATIONS).andExpect(status().isForbidden());
        assertThat(compter("select count(*) from audit_log where action <> 'LOGIN'")).as("aucune ligne métier pour un refus (404, 400, 403)").isEqualTo(avant);
    }

    @Test
    void si_l_audit_de_creation_echoue_aucune_declaration_n_est_creee() throws Exception {
        echouerSur(AuditAction.CREATE_DECLARATION);
        creerDeclaration(kine, "13").andExpect(status().isInternalServerError());
        assertThat(compter("select count(*) from declaration")).isZero();
        assertThat(compterAudit(cabinetA.id(), "CREATE_DECLARATION")).isZero();
    }

    @Test
    void si_l_audit_de_lecture_echoue_aucune_donnee_n_est_servie() throws Exception {
        UUID id = declarationCreee(kine, "13");
        echouerSur(AuditAction.READ_DECLARATION);
        String corps = texte(detail(kine, id).andExpect(status().isInternalServerError()));
        assertThat(corps).doesNotContain("bureauCnam").doesNotContain("lignes");
        echouerSur(AuditAction.LIST_DECLARATION);
        kine.get(DECLARATIONS).andExpect(status().isInternalServerError());
    }

    @Test
    void si_l_audit_du_bureau_echoue_le_bureau_ne_change_pas() throws Exception {
        UUID id = declarationCreee(kine, "13");
        echouerSur(AuditAction.UPDATE_DECLARATION);
        changerBureau(kine, id, "99").andExpect(status().isInternalServerError());
        assertThat(sql("select bureau_cnam from declaration where id = ?", id)).isEqualTo("13");
    }

    @Test
    void si_l_audit_de_l_ajout_echoue_aucun_lien_n_est_ecrit_et_si_celui_du_retrait_echoue_le_lien_reste_actif() throws Exception {
        UUID patient = patientDe(kine, "Amel");
        FactureSql f = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-11"));
        UUID id = declarationCreee(kine, "13");
        echouerSur(AuditAction.UPDATE_DECLARATION);
        ajouter(kine, id, f.id()).andExpect(status().isInternalServerError());
        assertThat(compter("select count(*) from declaration_facture")).isZero();
        org.mockito.Mockito.reset(audit);
        ajouter(kine, id, f.id()).andExpect(status().isOk());
        echouerSur(AuditAction.UPDATE_DECLARATION);
        retirer(kine, id, f.id()).andExpect(status().isInternalServerError());
        assertThat(liensActifs(id)).isEqualTo(1);
        assertThat(compter("select count(*) from declaration_facture where retiree")).isZero();
    }
}
