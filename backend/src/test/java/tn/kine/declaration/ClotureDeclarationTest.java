package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/**
 * S7a T5 (L2.3, ADR-032 H7a-3 HYPOTHÈSE RECOMMANDÉE) : TERMINER = clôture MANUELLE d'une déclaration DÉPOSÉE. N'écrit JAMAIS sur les PEC (elles restent DEPOSEE, aucune REMBOURSEE) ni
 * sur les factures ; « Terminée » ne veut pas dire remboursée. Après, plus aucune transition. Les noms {@code _a_confirmer} marquent l'hypothèse (QO-60 : si la sœur répond
 * « terminée quand tout est remboursé », seule {@code ReglesDeclaration.peutTerminer} change). Données fictives.
 */
class ClotureDeclarationTest extends DeclarationTestBase {

    private ClientHttp kine;
    private FactureSql f1;
    private FactureSql f2;
    private UUID d;

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        leverModeEssai(cabinetA.id());
        kine = connecte(KINE_A);
        UUID patient = patientDe(kine, "Amel");
        f1 = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        f2 = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-02"));
        d = declarationConfirmee(kine, "13", f1, f2);
        deposer(kine, d, "2026-12-07").andExpect(status().isOk());
    }

    private String pecs() {
        return proprietaire().queryForObject("select string_agg(p::text, ',' order by p.id) from prise_en_charge p", String.class);
    }

    private String factures() {
        return proprietaire().queryForObject("select string_agg(f::text, ',' order by f.id) from facture f", String.class);
    }

    @Test
    void terminer_pose_terminee_et_n_ecrit_rien_sur_les_pec_ni_sur_les_factures_hypothese_h7a_3_a_confirmer() throws Exception {
        String pecsAvant = pecs();
        String facturesAvant = factures();
        cloturer(kine, d).andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("TERMINEE")).andExpect(jsonPath("$.termineeLe").value(notNullValue()))
                .andExpect(jsonPath("$.dateDepot").value("2026-12-07")).andExpect(jsonPath("$.codeAffiche").value("DEC/12/2026/001"))
                .andExpect(jsonPath("$.resume.totalTtcMillimes").value(230_000));
        assertThat(sql("select statut from declaration where id = ?", d)).isEqualTo("TERMINEE");
        assertThat(sql("select (terminee_le is not null and deposee_le is not null and date_depot is not null and confirmee_le is not null)::text from declaration where id = ?", d))
                .isEqualTo("true");
        assertThat(pecs()).as("les PEC (statut, version, mise à jour) sont EXACTEMENT celles d'avant").isEqualTo(pecsAvant);
        assertThat(compter("select count(*) from prise_en_charge where statut_cycle = 'DEPOSEE'")).isEqualTo(2);
        assertThat(compter("select count(*) from prise_en_charge where statut_cycle = 'REMBOURSEE'")).as("jamais REMBOURSEE").isZero();
        assertThat(factures()).isEqualTo(facturesAvant);
        assertThat(liensActifs(d)).isEqualTo(2);
    }

    @Test
    void apres_la_cloture_plus_aucune_transition_ni_modification_n_est_possible() throws Exception {
        cloturer(kine, d).andExpect(status().isOk());
        String avant = empreinte();
        cloturer(kine, d).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TRANSITION_INTERDITE"));
        deposer(kine, d, null).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TRANSITION_INTERDITE"));
        confirmerDeclaration(kine, d).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TRANSITION_INTERDITE"));
        retirer(kine, d, f1.id()).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DECLARATION_FIGEE")).andExpect(jsonPath("$.statut").value("TERMINEE"));
        ajouter(kine, d, f1.id()).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DECLARATION_FIGEE"));
        changerBureau(kine, d, "99").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DECLARATION_FIGEE"));
        assertThat(empreinte()).isEqualTo(avant);
    }

    @Test
    void une_declaration_confirmee_ou_en_brouillon_ne_se_cloture_pas() throws Exception {
        UUID f3 = factureReelle(cabinetA.id(), kineA.id(), patientDe(kine, "Hela"), "Hela", "13", LocalDate.parse("2026-12-03")).id();
        UUID brouillon = declarationCreee(kine, "13");
        ajouter(kine, brouillon, f3).andExpect(status().isOk());
        UUID confirmee = declarationConfirmee(kine, "99", factureReelle(cabinetA.id(), kineA.id(), patientDe(kine, "Lina"), "Lina", "99", LocalDate.parse("2026-12-03")));
        String avant = empreinte();
        cloturer(kine, brouillon).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TRANSITION_INTERDITE"));
        cloturer(kine, confirmee).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TRANSITION_INTERDITE"));
        assertThat(empreinte()).isEqualTo(avant);
    }

    @Test
    void la_cloture_ecrit_une_ligne_transition_declaration_et_un_echec_n_en_ecrit_pas() throws Exception {
        int avant = compterAudit(cabinetA.id(), "TRANSITION_DECLARATION");
        cloturer(kine, d).andExpect(status().isOk());
        assertThat(compterAudit(cabinetA.id(), "TRANSITION_DECLARATION")).isEqualTo(avant + 1);
        String ligne = "select %s from audit_log where cabinet_id = ? and action = 'TRANSITION_DECLARATION' and details->>'vers' = 'TERMINEE'";
        assertThat(proprietaire().queryForObject(ligne.formatted("details->>'de'"), String.class, cabinetA.id())).isEqualTo("DEPOSEE");
        assertThat(proprietaire().queryForObject(ligne.formatted("patient_id"), String.class, cabinetA.id())).isNull();
        cloturer(kine, d).andExpect(status().isConflict());
        assertThat(compterAudit(cabinetA.id(), "TRANSITION_DECLARATION")).isEqualTo(avant + 1);
    }

    @Test
    void cloturer_une_declaration_inconnue_est_un_404() throws Exception {
        String avant = empreinte();
        cloturer(kine, UUID.randomUUID()).andExpect(status().isNotFound());
        assertThat(empreinte()).isEqualTo(avant);
    }
}
