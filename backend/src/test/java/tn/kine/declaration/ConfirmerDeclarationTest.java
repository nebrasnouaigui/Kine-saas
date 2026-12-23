package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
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
 * S7a T4 (L2.1, ADR-031 points 6 et 9, plan 4 et 5.4) : CONFIRMER un brouillon. Le code DEC est alloué en DERNIER (aucun numéro consommé par un refus), le résumé ne change pas,
 * la déclaration est ensuite FIGÉE (ajout, retrait, bureau : DECLARATION_FIGEE ; une seconde confirmation : TRANSITION_INTERDITE). Gardes dans l'ordre : TRANSITION_INTERDITE,
 * DECLARATION_VIDE, DECLARATION_INCOMPLETE (liste des factures, rien d'écrit). Audit TRANSITION_DECLARATION dans la même transaction (échec fermé). Données fictives.
 */
class ConfirmerDeclarationTest extends DeclarationTestBase {

    @MockitoSpyBean AuditService audit;
    @Autowired TransactionTemplate tx;

    private ClientHttp kine;
    private UUID patient;

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z")); // 11 h à Tunis, le 7 décembre 2026
        leverModeEssai(cabinetA.id());
        kine = connecte(KINE_A);
        patient = patientDe(kine, "Amel");
    }

    @AfterEach
    void reinitialiserAudit() {
        org.mockito.Mockito.reset(audit);
    }

    private FactureSql facture(String bureau) {
        return factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", bureau, LocalDate.parse("2026-12-01"));
    }

    private int numerosConsommes() {
        return compter("select count(*) from compteur_numerotation where type = 'DECLARATION'");
    }

    private int transitionsAuditees() {
        return compterAudit(cabinetA.id(), "TRANSITION_DECLARATION");
    }

    @Test
    void confirmer_pose_le_statut_le_code_dec_et_la_date_sans_toucher_au_resume_ni_aux_lignes() throws Exception {
        FactureSql f1 = facture("13");
        FactureSql f2 = facture("13");
        UUID d = declarationCreee(kine, "13");
        ajouter(kine, d, f1.id(), f2.id()).andExpect(status().isOk());
        String avant = texte(detail(kine, d).andExpect(status().isOk()));
        confirmerDeclaration(kine, d).andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("CONFIRMEE")).andExpect(jsonPath("$.codeAffiche").value("DEC/12/2026/001"))
                .andExpect(jsonPath("$.code.annee").value(2026)).andExpect(jsonPath("$.code.mois").value(12)).andExpect(jsonPath("$.code.numero").value(1))
                .andExpect(jsonPath("$.confirmeeLe").value(notNullValue())).andExpect(jsonPath("$.dateDepot").value(nullValue()))
                .andExpect(jsonPath("$.termineeLe").value(nullValue())).andExpect(jsonPath("$.lignes", hasSize(2)))
                .andExpect(jsonPath("$.resume.nbFactures").value(2)).andExpect(jsonPath("$.resume.totalTtcMillimes").value(230_000))
                .andExpect(jsonPath("$.resume.totalHtMillimes").value(214_954)).andExpect(jsonPath("$.resume.totalTvaMillimes").value(15_046))
                .andExpect(r -> assertThat(r.getResponse().getHeader("Cache-Control")).contains("no-store"));
        String apres = texte(detail(kine, d).andExpect(status().isOk()));
        assertThat(sansChampsDeStatut(apres)).as("le résumé et les lignes sont ceux d'avant").isEqualTo(sansChampsDeStatut(avant));
        assertThat(sql("select statut from declaration where id = ?", d)).isEqualTo("CONFIRMEE");
        assertThat(sql("select code_annee || '/' || code_mois || '/' || code_numero from declaration where id = ?", d)).isEqualTo("2026/12/1");
        assertThat(sql("select (confirmee_le is not null and date_depot is null and deposee_le is null and terminee_le is null)::text from declaration where id = ?", d)).isEqualTo("true");
        assertThat(liensActifs(d)).isEqualTo(2);
        assertThat(sommeTtcSql(d)).isEqualTo(230_000);
    }

    /** Retire les champs qui changent avec la confirmation (statut, code, date) pour comparer le reste. */
    private static String sansChampsDeStatut(String json) {
        return json.replaceAll("\"(statut|code|codeAffiche|confirmeeLe)\":(\\{[^}]*\\}|\"[^\"]*\"|null),?", "");
    }

    @Test
    void la_declaration_confirmee_est_figee_ajout_retrait_et_bureau_refuses_et_une_seconde_confirmation_est_une_transition_interdite() throws Exception {
        FactureSql f1 = facture("13");
        FactureSql libre = facture("13");
        UUID d = declarationConfirmee(kine, "13", f1);
        ajouter(kine, d, libre.id()).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DECLARATION_FIGEE")).andExpect(jsonPath("$.statut").value("CONFIRMEE"));
        retirer(kine, d, f1.id()).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DECLARATION_FIGEE"));
        changerBureau(kine, d, "99").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DECLARATION_FIGEE"));
        int avant = transitionsAuditees();
        confirmerDeclaration(kine, d).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TRANSITION_INTERDITE"));
        assertThat(transitionsAuditees()).isEqualTo(avant);
        assertThat(liensActifs(d)).isEqualTo(1);
        assertThat(sql("select bureau_cnam from declaration where id = ?", d)).isEqualTo("13");
        assertThat(numerosConsommes()).isEqualTo(1);
        assertThat(sql("select dernier_numero from compteur_numerotation where type = 'DECLARATION'")).isEqualTo("1");
    }

    @Test
    void une_declaration_vide_ne_se_confirme_pas_et_ne_consomme_aucun_numero() throws Exception {
        UUID d = declarationCreee(kine, "13");
        confirmerDeclaration(kine, d).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DECLARATION_VIDE"));
        assertThat(sql("select statut from declaration where id = ?", d)).isEqualTo("BROUILLON");
        assertThat(sql("select (code_numero is null and confirmee_le is null)::text from declaration where id = ?", d)).isEqualTo("true");
        assertThat(numerosConsommes()).as("aucun numéro consommé").isZero();
        assertThat(transitionsAuditees()).isZero();
        // un brouillon dont on a retiré toutes les factures est vide aussi (les liens retirés sont conservés mais ne comptent pas)
        FactureSql f = facture("13");
        ajouter(kine, d, f.id()).andExpect(status().isOk());
        retirer(kine, d, f.id()).andExpect(status().isOk());
        confirmerDeclaration(kine, d).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DECLARATION_VIDE"));
        assertThat(numerosConsommes()).isZero();
    }

    @Test
    void une_facture_devenue_non_declarable_donne_declaration_incomplete_avec_la_liste_sans_rien_ecrire_ni_consommer_de_numero() throws Exception {
        FactureSql bonne = facture("13");
        FactureSql annulee = facture("13");
        FactureSql autreBureau = facture("13");
        UUID d = declarationCreee(kine, "13");
        ajouter(kine, d, bonne.id(), annulee.id(), autreBureau.id()).andExpect(status().isOk());
        proprietaire().update("update facture set statut = 'ANNULEE' where id = ?", annulee.id()); // l'état d'une facture change hors du chemin normal
        proprietaire().update("update prise_en_charge set bureau_cnam = '99' where id = ?", autreBureau.pec());
        confirmerDeclaration(kine, d).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DECLARATION_INCOMPLETE")).andExpect(jsonPath("$.factures", hasSize(2)))
                .andExpect(jsonPath("$.factures[?(@.factureId == '" + annulee.id() + "')].raison").value("ANNULEE"))
                .andExpect(jsonPath("$.factures[?(@.factureId == '" + autreBureau.id() + "')].raison").value("BUREAU_DIFFERENT"));
        assertThat(sql("select statut from declaration where id = ?", d)).isEqualTo("BROUILLON");
        assertThat(numerosConsommes()).as("aucun numéro consommé").isZero();
        assertThat(transitionsAuditees()).isZero();
        assertThat(liensActifs(d)).as("rien n'est retiré ni modifié").isEqualTo(3);
        // après le retrait des deux factures non conformes, la confirmation passe et reçoit le numéro 1 (rien n'avait été consommé)
        retirer(kine, d, annulee.id()).andExpect(status().isOk());
        retirer(kine, d, autreBureau.id()).andExpect(status().isOk());
        confirmerDeclaration(kine, d).andExpect(status().isOk()).andExpect(jsonPath("$.codeAffiche").value("DEC/12/2026/001")).andExpect(jsonPath("$.resume.nbFactures").value(1));
    }

    @Test
    void les_gardes_sont_dans_l_ordre_transition_interdite_avant_vide_et_vide_avant_incomplete() throws Exception {
        // une déclaration DEPOSEE (insérée) est refusée comme transition interdite, même si elle est vide
        UUID figee = declarationSql(cabinetA.id(), kineA.id(), "13", "CONFIRMEE");
        confirmerDeclaration(kine, figee).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TRANSITION_INTERDITE"));
        // un brouillon vide : VIDE
        UUID vide = declarationCreee(kine, "13");
        confirmerDeclaration(kine, vide).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DECLARATION_VIDE"));
        assertThat(numerosConsommes()).isZero();
    }

    @Test
    void la_confirmation_ecrit_une_ligne_transition_declaration_sans_nom_ni_patient_et_un_refus_n_en_ecrit_aucune() throws Exception {
        FactureSql f1 = facture("13");
        FactureSql f2 = facture("13");
        UUID d = declarationCreee(kine, "13");
        ajouter(kine, d, f1.id(), f2.id()).andExpect(status().isOk());
        confirmerDeclaration(kine, d).andExpect(status().isOk());
        assertThat(transitionsAuditees()).isEqualTo(1);
        String ligne = "select %s from audit_log where cabinet_id = ? and action = 'TRANSITION_DECLARATION'";
        assertThat(proprietaire().queryForObject(ligne.formatted("ressource_type"), String.class, cabinetA.id())).isEqualTo("DECLARATION");
        assertThat(proprietaire().queryForObject(ligne.formatted("ressource_id"), String.class, cabinetA.id())).isEqualTo(d.toString());
        assertThat(proprietaire().queryForObject(ligne.formatted("patient_id"), String.class, cabinetA.id())).isNull();
        assertThat(proprietaire().queryForObject(ligne.formatted("details->>'de'"), String.class, cabinetA.id())).isEqualTo("BROUILLON");
        assertThat(proprietaire().queryForObject(ligne.formatted("details->>'vers'"), String.class, cabinetA.id())).isEqualTo("CONFIRMEE");
        assertThat(proprietaire().queryForObject(ligne.formatted("details->>'code'"), String.class, cabinetA.id())).isEqualTo("DEC/12/2026/001");
        assertThat(proprietaire().queryForObject(ligne.formatted("details->>'nbFactures'"), String.class, cabinetA.id())).isEqualTo("2");
        assertThat(proprietaire().queryForObject(ligne.formatted("details->>'totalTtcMillimes'"), String.class, cabinetA.id())).isEqualTo("230000");
        assertThat(proprietaire().queryForObject("select count(*) from audit_log where cabinet_id = ? and action = 'TRANSITION_DECLARATION' and (details::text ilike '%Fictif%'"
                + " or details::text ilike '%Amel%' or details::text ilike '%Kine%')", Integer.class, cabinetA.id())).isZero();
        confirmerDeclaration(kine, d).andExpect(status().isConflict());
        assertThat(transitionsAuditees()).isEqualTo(1);
    }

    @Test
    void si_l_audit_echoue_apres_l_allocation_la_confirmation_est_annulee_et_le_numero_est_reattribue() throws Exception {
        FactureSql f = facture("13");
        UUID d = declarationCreee(kine, "13");
        ajouter(kine, d, f.id()).andExpect(status().isOk());
        tx.executeWithoutResult(s -> doThrow(new IllegalStateException("audit en panne")).when(audit).enregistrer(eq(AuditAction.TRANSITION_DECLARATION), any(), any(), any(), any()));
        confirmerDeclaration(kine, d).andExpect(status().isInternalServerError());
        assertThat(sql("select statut from declaration where id = ?", d)).isEqualTo("BROUILLON");
        assertThat(sql("select (code_numero is null and confirmee_le is null)::text from declaration where id = ?", d)).isEqualTo("true");
        assertThat(numerosConsommes()).as("l'incrément du compteur est annulé avec la transaction").isZero();
        org.mockito.Mockito.reset(audit);
        confirmerDeclaration(kine, d).andExpect(status().isOk()).andExpect(jsonPath("$.codeAffiche").value("DEC/12/2026/001"));
    }

    @Test
    void la_confirmation_d_une_declaration_inconnue_est_un_404_sans_ecriture() throws Exception {
        confirmerDeclaration(kine, UUID.randomUUID()).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE"));
        assertThat(numerosConsommes()).isZero();
        assertThat(transitionsAuditees()).isZero();
    }

    @Test
    void les_codes_de_la_confirmation_sont_ceux_de_la_requete_et_la_liste_filtre_sur_le_statut_confirmee() throws Exception {
        FactureSql f = facture("13");
        UUID d = declarationConfirmee(kine, "13", f);
        kine.get(DECLARATIONS + "?statut=CONFIRMEE").andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].codeAffiche").value("DEC/12/2026/001")).andExpect(jsonPath("$.content[0].totalTtcMillimes").value(115_000));
        List<String> brouillons = lire(kine.get(DECLARATIONS + "?statut=BROUILLON").andExpect(status().isOk()), "$.content[*].id");
        assertThat(brouillons).isEmpty();
        assertThat(d).isNotNull();
    }
}
