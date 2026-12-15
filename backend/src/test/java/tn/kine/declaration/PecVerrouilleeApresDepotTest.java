package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/**
 * S7a T5 (ADR-032 H7a-2 et H7a-10, risque R1) : APRÈS le dépôt, la PEC est verrouillée POUR TOUJOURS : l'accord, la modification, la réouverture et l'avoir de sa facture sont refusés
 * (409 PEC_VERROUILLEE, comportement existant conservé ; l'avoir garde l'ordre PEC_VERROUILLEE avant FACTURE_DECLAREE). Le dépôt est donc DÉFINITIF dans S7a : aucun « annuler le
 * dépôt » n'existe (QO-65). Rien n'est écrit par un refus. PEC et facture de l'API réelle.
 */
class PecVerrouilleeApresDepotTest extends DeclarationTestBase {

    private ClientHttp kine;
    private Dossier dossier;
    private UUID facture;
    private UUID declaration;

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        leverModeEssai(cabinetA.id());
        kine = connecte(KINE_A);
        dossier = dossier(kine, "Amel", 10, true, 10, 10);
        facture = facturePecGeneree(kine, dossier.pec());
        declaration = declarationCreee(kine, "13");
        ajouter(kine, declaration, facture).andExpect(status().isOk());
        confirmerDeclaration(kine, declaration).andExpect(status().isOk());
        deposer(kine, declaration, null).andExpect(status().isOk());
    }

    @Test
    void la_pec_deposee_refuse_accord_modification_et_reouverture_sans_rien_ecrire() throws Exception {
        assertThat(sql("select statut_cycle from prise_en_charge where id = ?", dossier.pec())).isEqualTo("DEPOSEE");
        var corpsModification = remplacement(kine, dossier.pec(), "referenceOrdonnance", "ORD-FICTIVE"); // lit la PEC (audit) : AVANT l'empreinte
        String avant = empreinte();
        accord(kine, dossier.pec(), "REFUSEE", null).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PEC_VERROUILLEE"));
        kine.put(PEC + "/" + dossier.pec(), corpsModification).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PEC_VERROUILLEE"));
        rouvrir(kine, dossier.pec()).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PEC_VERROUILLEE"));
        confirmer(kine, dossier.pec()).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PEC_VERROUILLEE"));
        assertThat(empreinte()).as("un refus n'écrit rien").isEqualTo(avant);
    }

    @Test
    void l_avoir_de_la_facture_deposee_est_refuse_pec_verrouillee_avant_facture_declaree() throws Exception {
        String avant = empreinte();
        avoirPec(kine, facture, "AUTRE").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PEC_VERROUILLEE"));
        assertThat(empreinte()).isEqualTo(avant);
        assertThat(sql("select statut from facture where id = ?", facture)).isEqualTo("EMISE");
    }

    @Test
    void la_facture_reste_emise_et_dans_la_declaration_depuis_le_depot_jusqu_a_la_cloture() throws Exception {
        cloturer(kine, declaration).andExpect(status().isOk());
        assertThat(liensActifs(declaration)).isEqualTo(1);
        assertThat(sql("select statut from facture where id = ?", facture)).isEqualTo("EMISE");
        assertThat(sql("select statut_cycle from prise_en_charge where id = ?", dossier.pec())).as("clôturée : la PEC reste DEPOSEE").isEqualTo("DEPOSEE");
    }
}
