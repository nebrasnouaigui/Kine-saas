package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/**
 * S7a T5 (S4-17, ADR-032 H7a-2, plan 5.5) : une PEC ne devient DEPOSEE que par le dépôt d'une déclaration. Aucune route de la PEC (modification, accord, confirmation, réouverture,
 * rattachements) ni aucune autre route n'y mène ; REMBOURSEE n'est posé par rien (H7a-3, lot 3). Côté code, deux règles ArchUnit (dans {@code ArchitectureTest}) tiennent le même
 * invariant : DEPOSEE n'est référencé que par StatutCycle et {@code PriseEnCharge.deposer} ; {@code PriseEnCharge.deposer} n'est appelée que par {@code PecPourDeclaration} ;
 * {@code marquerDeposees} que par le service des transitions. Données fictives.
 */
class SeulDeposeePecTest extends DeclarationTestBase {

    private ClientHttp kine;

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        leverModeEssai(cabinetA.id());
        kine = connecte(KINE_A);
    }

    private int pecAuCycle(String cycle) {
        return compter("select count(*) from prise_en_charge where statut_cycle = '" + cycle + "'");
    }

    @Test
    void aucune_route_de_la_pec_ne_pose_deposee_ni_remboursee_meme_en_la_demandant() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 10, 10);
        UUID pec = d.pec();
        kine.put(PEC + "/" + pec, remplacement(kine, pec, "statutCycle", "DEPOSEE")).andReturn();
        kine.put(PEC + "/" + pec, remplacement(kine, pec, "statutCycle", "REMBOURSEE")).andReturn();
        accord(kine, pec, "ACCORDEE", 10).andReturn();
        rouvrir(kine, pec).andReturn(); // refusé ou non selon la facture : sans importance ici
        confirmer(kine, pec).andReturn();
        assertThat(pecAuCycle("DEPOSEE")).isZero();
        assertThat(pecAuCycle("REMBOURSEE")).isZero();
    }

    @Test
    void seul_le_depot_d_une_declaration_pose_deposee_et_jamais_remboursee_meme_apres_la_cloture() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 10, 10);
        UUID facture = facturePecGeneree(kine, d.pec());
        UUID declaration = declarationCreee(kine, "13");
        ajouter(kine, declaration, facture).andExpect(status().isOk());
        confirmerDeclaration(kine, declaration).andExpect(status().isOk());
        assertThat(pecAuCycle("DEPOSEE")).as("ni l'ajout ni la confirmation de la déclaration ne dépose la PEC").isZero();
        deposer(kine, declaration, null).andExpect(status().isOk());
        assertThat(pecAuCycle("DEPOSEE")).isEqualTo(1);
        cloturer(kine, declaration).andExpect(status().isOk());
        assertThat(pecAuCycle("DEPOSEE")).as("la clôture n'écrit rien sur la PEC").isEqualTo(1);
        assertThat(pecAuCycle("REMBOURSEE")).isZero();
    }
}
