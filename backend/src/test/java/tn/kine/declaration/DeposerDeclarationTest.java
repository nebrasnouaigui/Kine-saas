package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;
import tn.kine.audit.AuditAction;
import tn.kine.audit.service.AuditService;
import tn.kine.support.ClientHttp;

/**
 * S7a T5 (L2.2, ADR-032 H7a-2 HYPOTHÈSE RECOMMANDÉE, plan 4 et 5.5) : DÉPOSER une déclaration confirmée. DEPOSEE posé sur TOUTES les PEC liées dans la MÊME transaction, ou sur
 * aucune (tout ou rien) ; les factures et le reste de la PEC ne changent pas ; dépôt DÉFINITIF. Date : défaut le jour du cabinet, jamais dans le futur, jamais avant le jour de la
 * confirmation. Les suffixes {@code _a_confirmer} marquent les hypothèses non validées par la sœur. Données fictives.
 */
class DeposerDeclarationTest extends DeclarationTestBase {

    @MockitoSpyBean AuditService audit;
    @Autowired TransactionTemplate tx;

    private ClientHttp kine;
    private UUID patient;
    private FactureSql f1;
    private FactureSql f2;
    private UUID d;

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z")); // 11 h à Tunis, le 7 décembre 2026 : jour de la confirmation
        leverModeEssai(cabinetA.id());
        kine = connecte(KINE_A);
        patient = patientDe(kine, "Amel");
        f1 = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        f2 = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-02"));
        d = declarationConfirmee(kine, "13", f1, f2);
    }

    @AfterEach
    void reinitialiserAudit() {
        org.mockito.Mockito.reset(audit);
    }

    private String cycle(UUID pec) {
        return sql("select statut_cycle from prise_en_charge where id = ?", pec);
    }

    @Test
    void deposer_pose_la_date_et_passe_toutes_les_pec_a_deposee_sans_toucher_aux_factures_ni_au_reste_des_pec() throws Exception {
        String pec1 = pecSaufCycle(f1.pec());
        String pec2 = pecSaufCycle(f2.pec());
        String factures = proprietaire().queryForObject("select string_agg(f::text, ',' order by f.id) from facture f", String.class);
        assertThat(cycle(f1.pec())).isEqualTo("CONFIRMEE");
        deposer(kine, d, "2026-12-07").andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("DEPOSEE")).andExpect(jsonPath("$.dateDepot").value("2026-12-07"))
                .andExpect(jsonPath("$.codeAffiche").value("DEC/12/2026/001")).andExpect(jsonPath("$.lignes", hasSize(2))).andExpect(jsonPath("$.resume.totalTtcMillimes").value(230_000))
                .andExpect(jsonPath("$.termineeLe").value(nullValue())).andExpect(jsonPath("$.confirmeeLe").value(notNullValue()))
                .andExpect(r -> assertThat(r.getResponse().getHeader("Cache-Control")).contains("no-store"));
        assertThat(sql("select statut from declaration where id = ?", d)).isEqualTo("DEPOSEE");
        assertThat(sql("select date_depot::text from declaration where id = ?", d)).isEqualTo("2026-12-07");
        assertThat(sql("select (deposee_le is not null and terminee_le is null)::text from declaration where id = ?", d)).isEqualTo("true");
        assertThat(cycle(f1.pec())).isEqualTo("DEPOSEE");
        assertThat(cycle(f2.pec())).isEqualTo("DEPOSEE");
        assertThat(pecSaufCycle(f1.pec())).as("accord, séances, confirmation de la PEC inchangés (suivi interne)").isEqualTo(pec1);
        assertThat(pecSaufCycle(f2.pec())).isEqualTo(pec2);
        assertThat(proprietaire().queryForObject("select string_agg(f::text, ',' order by f.id) from facture f", String.class)).as("les factures ne changent jamais").isEqualTo(factures);
        assertThat(liensActifs(d)).isEqualTo(2);
        assertThat(sommeTtcSql(d)).isEqualTo(230_000);
    }

    @Test
    void la_date_par_defaut_est_le_jour_du_cabinet_pas_celui_d_utc() throws Exception {
        fixer(Instant.parse("2026-12-07T23:30:00Z")); // 00 h 30 le 8 décembre à Tunis, encore le 7 en UTC
        kine = connecte(KINE_A);
        deposer(kine, d, null).andExpect(status().isOk()).andExpect(jsonPath("$.dateDepot").value("2026-12-08"));
        assertThat(sql("select date_depot::text from declaration where id = ?", d)).isEqualTo("2026-12-08");
    }

    @Test
    void une_date_dans_le_futur_est_refusee_avec_ses_bornes_et_rien_n_est_ecrit() throws Exception {
        String avant = empreinte();
        deposer(kine, d, "2026-12-08").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("dateDepot")).andExpect(jsonPath("$.errors[0].code").value("OUT_OF_RANGE"))
                .andExpect(jsonPath("$.errors[0].params.min").value("2026-12-07")).andExpect(jsonPath("$.errors[0].params.max").value("2026-12-07"));
        assertThat(empreinte()).as("rien d'écrit, rien d'audité").isEqualTo(avant);
        assertThat(cycle(f1.pec())).isEqualTo("CONFIRMEE");
    }

    @Test
    void une_date_avant_le_jour_de_la_confirmation_est_refusee_mais_le_jour_meme_est_accepte() throws Exception {
        String avant = empreinte();
        deposer(kine, d, "2026-12-06").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("dateDepot"))
                .andExpect(jsonPath("$.errors[0].code").value("OUT_OF_RANGE"));
        assertThat(empreinte()).isEqualTo(avant);
        deposer(kine, d, "2026-12-07").andExpect(status().isOk()).andExpect(jsonPath("$.dateDepot").value("2026-12-07"));
    }

    @Test
    void une_date_mal_formee_est_un_400_de_validation_sans_ecriture() throws Exception {
        String avant = empreinte();
        deposer(kine, d, "pas-une-date").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        deposer(kine, d, "2026-13-45").andExpect(status().isBadRequest());
        assertThat(empreinte()).isEqualTo(avant);
    }

    @Test
    void le_jour_de_confirmation_est_celui_du_cabinet_une_confirmation_tardive_en_utc_ne_decale_pas_la_borne() throws Exception {
        // confirmée le 7 décembre 23 h 30 UTC = 8 décembre 00 h 30 à Tunis : la borne basse est le 8, pas le 7
        FactureSql f3 = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-03"));
        fixer(Instant.parse("2026-12-07T23:30:00Z"));
        kine = connecte(KINE_A);
        UUID tardive = declarationConfirmee(kine, "13", f3);
        deposer(kine, tardive, "2026-12-07").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].params.min").value("2026-12-08"));
        deposer(kine, tardive, "2026-12-08").andExpect(status().isOk());
    }

    @Test
    void une_pec_non_deposable_refuse_tout_le_depot_et_aucune_pec_n_est_a_moitie_deposee() throws Exception {
        proprietaire().update("update prise_en_charge set statut_cycle = 'BROUILLON' where id = ?", f2.pec()); // l'état d'une PEC change hors du chemin normal
        String avant = empreinte();
        deposer(kine, d, "2026-12-07").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DECLARATION_INCOMPLETE")).andExpect(jsonPath("$.factures", hasSize(1)))
                .andExpect(jsonPath("$.factures[0].factureId").value(f2.id().toString())).andExpect(jsonPath("$.factures[0].raison").value("PEC_NON_DEPOSABLE"));
        assertThat(empreinte()).as("RIEN d'écrit : ni statut, ni date, ni PEC, ni audit").isEqualTo(avant);
        assertThat(cycle(f1.pec())).as("la PEC déposable n'est pas déposée seule").isEqualTo("CONFIRMEE");
        assertThat(sql("select statut from declaration where id = ?", d)).isEqualTo("CONFIRMEE");
        // la PEC redevient conforme : le dépôt passe
        proprietaire().update("update prise_en_charge set statut_cycle = 'CONFIRMEE' where id = ?", f2.pec());
        deposer(kine, d, "2026-12-07").andExpect(status().isOk());
        assertThat(cycle(f1.pec())).isEqualTo("DEPOSEE");
        assertThat(cycle(f2.pec())).isEqualTo("DEPOSEE");
    }

    @Test
    void une_pec_deja_deposee_ailleurs_est_non_deposable() throws Exception {
        proprietaire().update("update prise_en_charge set statut_cycle = 'DEPOSEE' where id = ?", f1.pec());
        String avant = empreinte();
        deposer(kine, d, null).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DECLARATION_INCOMPLETE"))
                .andExpect(jsonPath("$.factures[0].factureId").value(f1.id().toString()));
        assertThat(empreinte()).isEqualTo(avant);
        assertThat(cycle(f2.pec())).isEqualTo("CONFIRMEE");
    }

    @Test
    void le_depot_est_definitif_un_second_depot_est_une_transition_interdite_et_les_pec_ne_se_rouvrent_pas() throws Exception {
        deposer(kine, d, null).andExpect(status().isOk());
        String avant = empreinte();
        deposer(kine, d, null).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TRANSITION_INTERDITE"));
        confirmerDeclaration(kine, d).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TRANSITION_INTERDITE"));
        retirer(kine, d, f1.id()).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DECLARATION_FIGEE")).andExpect(jsonPath("$.statut").value("DEPOSEE"));
        ajouter(kine, d, f1.id()).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DECLARATION_FIGEE"));
        changerBureau(kine, d, "99").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DECLARATION_FIGEE"));
        assertThat(empreinte()).isEqualTo(avant);
    }

    @Test
    void le_depot_ecrit_une_ligne_transition_declaration_avec_les_identifiants_et_jamais_un_nom() throws Exception {
        int avant = compterAudit(cabinetA.id(), "TRANSITION_DECLARATION");
        deposer(kine, d, "2026-12-07").andExpect(status().isOk());
        assertThat(compterAudit(cabinetA.id(), "TRANSITION_DECLARATION")).isEqualTo(avant + 1);
        String ligne = "select %s from audit_log where cabinet_id = ? and action = 'TRANSITION_DECLARATION' and details->>'vers' = 'DEPOSEE'";
        assertThat(proprietaire().queryForObject(ligne.formatted("details->>'de'"), String.class, cabinetA.id())).isEqualTo("CONFIRMEE");
        assertThat(proprietaire().queryForObject(ligne.formatted("details->>'dateDepot'"), String.class, cabinetA.id())).isEqualTo("2026-12-07");
        assertThat(proprietaire().queryForObject(ligne.formatted("details->>'nbFactures'"), String.class, cabinetA.id())).isEqualTo("2");
        assertThat(proprietaire().queryForObject(ligne.formatted("details->>'totalTtcMillimes'"), String.class, cabinetA.id())).isEqualTo("230000");
        assertThat(proprietaire().queryForObject(ligne.formatted("jsonb_array_length(details->'pecIds')"), Integer.class, cabinetA.id())).isEqualTo(2);
        assertThat(proprietaire().queryForObject(ligne.formatted("patient_id"), String.class, cabinetA.id())).isNull();
        assertThat(proprietaire().queryForObject(ligne.formatted("ressource_id"), String.class, cabinetA.id())).isEqualTo(d.toString());
        assertThat(proprietaire().queryForObject("select count(*) from audit_log where cabinet_id = ? and action = 'TRANSITION_DECLARATION' and (details::text ilike '%Fictif%'"
                + " or details::text ilike '%Amel%' or details::text ilike '%Kine%')", Integer.class, cabinetA.id())).isZero();
    }

    @Test
    void si_l_audit_echoue_apres_l_ecriture_des_pec_rien_n_est_ecrit_meme_transaction() throws Exception {
        String avant = empreinte();
        tx.executeWithoutResult(s -> doThrow(new IllegalStateException("audit en panne")).when(audit).enregistrer(eq(AuditAction.TRANSITION_DECLARATION), any(), any(), any(), any()));
        deposer(kine, d, null).andExpect(status().isInternalServerError());
        assertThat(empreinte()).as("les PEC écrites avant l'échec de l'audit sont annulées avec la déclaration").isEqualTo(avant);
        assertThat(cycle(f1.pec())).isEqualTo("CONFIRMEE");
        assertThat(cycle(f2.pec())).isEqualTo("CONFIRMEE");
        org.mockito.Mockito.reset(audit);
        deposer(kine, d, null).andExpect(status().isOk());
    }

    @Test
    void deposer_une_declaration_inconnue_est_un_404_sans_ecriture() throws Exception {
        String avant = empreinte();
        deposer(kine, UUID.randomUUID(), null).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE"));
        assertThat(empreinte()).isEqualTo(avant);
    }

    @Test
    void un_brouillon_ne_se_depose_pas_meme_avec_une_date_hors_fenetre_la_transition_est_jugee_en_premier() throws Exception {
        UUID brouillon = declarationCreee(kine, "13");
        String avant = empreinte();
        deposer(kine, brouillon, "2999-01-01").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TRANSITION_INTERDITE"));
        assertThat(empreinte()).isEqualTo(avant);
    }
}
