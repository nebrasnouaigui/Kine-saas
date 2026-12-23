package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/**
 * S7a T3 (L1.8, ADR-032 H7a-8 HYPOTHÈSE confirmée par le CEO, plan 5 et 7.1) : l'AVOIR d'une facture qui est dans une déclaration est REFUSÉ (409 FACTURE_DECLAREE) tant
 * qu'elle n'en est pas retirée. Raison BROUILLON (le déblocage est de la retirer) ou FIGEE (déclaration confirmée ou plus : aucun chemin, QO-36 et QO-63). Ordre des gardes de
 * l'avoir : FACTURE_DEJA_ANNULEE, PEC_VERROUILLEE, puis FACTURE_DECLAREE. Après le retrait, l'avoir passe et la facture émise ensuite est proposable. Factures de l'API réelle.
 */
class AvoirFactureDeclareeTest extends DeclarationTestBase {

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
    }

    private int nbAvoirs() {
        return compter("select count(*) from facture where type = 'AVOIR'");
    }

    @Test
    void l_avoir_est_refuse_tant_que_la_facture_est_dans_un_brouillon_et_rien_n_est_ecrit() throws Exception {
        String compteurs = proprietaire().queryForObject("select string_agg(type || cle || dernier_numero, ',') from compteur_numerotation", String.class);
        int audits = compterAudit(cabinetA.id(), "CREATE_AVOIR");
        avoirPec(kine, facture, "AUTRE").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("FACTURE_DECLAREE")).andExpect(jsonPath("$.raison").value("BROUILLON"))
                .andExpect(jsonPath("$.declarationId").value(declaration.toString())).andExpect(jsonPath("$.codeAffiche").doesNotExist());
        assertThat(nbAvoirs()).isZero();
        assertThat(sql("select statut from facture where id = ?", facture)).isEqualTo("EMISE");
        assertThat(compter("select count(*) from facture_seance where facture_id = ? and liberee", facture)).as("les lignes ne sont pas libérées").isZero();
        assertThat(proprietaire().queryForObject("select string_agg(type || cle || dernier_numero, ',') from compteur_numerotation", String.class)).as("aucun numéro consommé")
                .isEqualTo(compteurs);
        assertThat(compterAudit(cabinetA.id(), "CREATE_AVOIR")).isEqualTo(audits);
        assertThat(liensActifs(declaration)).isEqualTo(1);
    }

    @Test
    void apres_le_retrait_l_avoir_passe_et_la_facture_emise_ensuite_est_proposable() throws Exception {
        retirer(kine, declaration, facture).andExpect(status().isOk());
        avoirPec(kine, facture, "AUTRE").andExpect(status().isCreated());
        assertThat(sql("select statut from facture where id = ?", facture)).isEqualTo("ANNULEE");
        // la facture annulée et son avoir ne sont jamais proposés
        aDeclarer(kine).andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(0)));
        // la facture émise après l'avoir reçoit un NOUVEAU numéro et est proposable
        UUID nouvelle = facturePecGeneree(kine, dossier.pec());
        assertThat(nouvelle).isNotEqualTo(facture);
        List<String> ids = lire(aDeclarer(kine).andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(1))), "$.items[*].factureId");
        assertThat(ids).containsExactly(nouvelle.toString());
        aDeclarer(kine).andExpect(jsonPath("$.items[0].numeroAffiche").value("0003/2026")); // 0001 facture, 0002 avoir (suite partagée), 0003 la nouvelle
        ajouter(kine, declaration, nouvelle).andExpect(status().isOk());
    }

    @Test
    void l_avoir_est_refuse_avec_la_raison_figee_pour_une_declaration_confirmee() throws Exception {
        retirer(kine, declaration, facture).andExpect(status().isOk());
        UUID confirmee = declarationSql(cabinetA.id(), kineA.id(), "13", "CONFIRMEE");
        lienSql(cabinetA.id(), kineA.id(), confirmee, new FactureSql(facture, proprietaire().queryForObject("select pec_id from facture where id = ?", UUID.class, facture),
                dossier.patient(), "x"));
        avoirPec(kine, facture, "AUTRE").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("FACTURE_DECLAREE")).andExpect(jsonPath("$.raison").value("FIGEE"))
                .andExpect(jsonPath("$.declarationId").value(confirmee.toString())).andExpect(jsonPath("$.codeAffiche").value("DEC/12/2026/001"));
        assertThat(nbAvoirs()).isZero();
        assertThat(sql("select statut from facture where id = ?", facture)).isEqualTo("EMISE");
    }

    @Test
    void pec_verrouillee_est_evaluee_avant_facture_declaree() throws Exception {
        proprietaire().update("update prise_en_charge set statut_cycle = 'DEPOSEE' where id = ?", dossier.pec());
        avoirPec(kine, facture, "AUTRE").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PEC_VERROUILLEE"));
        assertThat(nbAvoirs()).isZero();
    }

    @Test
    void facture_deja_annulee_est_evaluee_avant_facture_declaree() throws Exception {
        retirer(kine, declaration, facture).andExpect(status().isOk());
        avoirPec(kine, facture, "AUTRE").andExpect(status().isCreated());
        // la facture est annulée (et plus dans aucune déclaration) : un second avoir répond FACTURE_DEJA_ANNULEE, jamais FACTURE_DECLAREE
        avoirPec(kine, facture, "AUTRE").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("FACTURE_DEJA_ANNULEE"));
    }

    @Test
    void sans_declaration_l_avoir_se_comporte_comme_avant_s7a() throws Exception {
        Dossier autre = dossier(kine, "Hela", 10, true, 3, 3, "2027-03-01");
        UUID libre = facturePecGeneree(kine, autre.pec());
        avoirPec(kine, libre, "AUTRE").andExpect(status().isCreated());
        assertThat(nbAvoirs()).isEqualTo(1);
    }

    @Test
    void la_garde_n_ouvre_aucune_fenetre_pour_le_mode_essai() throws Exception {
        // une facture d'essai ne peut pas être liée : son avoir n'est jamais bloqué par la déclaration
        ClientHttp kineB = connecte(KINE_B);
        Dossier d = dossier(kineB, "Hela", 10, true, 3, 3);
        UUID essai = facturePecGeneree(kineB, d.pec());
        avoirPec(kineB, essai, "AUTRE").andExpect(status().isCreated());
    }
}
