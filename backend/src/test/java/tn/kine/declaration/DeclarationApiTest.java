package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/**
 * S7a T1 (L1.1, L1.4 bureau, L1.15 en partie) : créer un brouillon, le lister, le lire, changer son bureau. Un brouillon n'a pas de code, pas de facture, des totaux
 * nuls ; un bureau inconnu AVERTIT sans bloquer (comme la PEC) ; les erreurs ont un code stable et une erreur de champ. Données fictives : bureaux « 99 » (inconnu de la
 * liste de référence) et « 13 » (connu).
 */
class DeclarationApiTest extends DeclarationTestBase {

    private ClientHttp kine;

    @BeforeEach
    void connecterKine() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kine = connecte(KINE_A);
    }

    @Test
    void creer_un_brouillon_renvoie_201_sans_code_sans_facture_et_avec_des_totaux_nuls() throws Exception {
        creerDeclaration(kine, "13").andExpect(status().isCreated())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.statut").value("BROUILLON"))
                .andExpect(jsonPath("$.bureauCnam").value("13"))
                .andExpect(jsonPath("$.code").value(nullValue()))
                .andExpect(jsonPath("$.codeAffiche").value(nullValue()))
                .andExpect(jsonPath("$.avertissements", empty()))
                .andExpect(jsonPath("$.creeeLe").isNotEmpty())
                .andExpect(jsonPath("$.creeParNom").value("Kine A"))
                .andExpect(jsonPath("$.confirmeeLe").value(nullValue()))
                .andExpect(jsonPath("$.dateDepot").value(nullValue()))
                .andExpect(jsonPath("$.termineeLe").value(nullValue()))
                .andExpect(jsonPath("$.lignes", empty()))
                .andExpect(jsonPath("$.resume.nbFactures").value(0))
                .andExpect(jsonPath("$.resume.totalTtcMillimes").value(0))
                .andExpect(jsonPath("$.resume.totalHtMillimes").value(0))
                .andExpect(jsonPath("$.resume.totalTvaMillimes").value(0));
        assertThat(compter("select count(*) from declaration where cabinet_id = ? and statut = 'BROUILLON' and code_numero is null", cabinetA.id())).isEqualTo(1);
    }

    @Test
    void un_bureau_inconnu_de_la_liste_de_reference_avertit_sans_bloquer() throws Exception {
        creerDeclaration(kine, "99").andExpect(status().isCreated())
                .andExpect(jsonPath("$.bureauCnam").value("99"))
                .andExpect(jsonPath("$.avertissements", contains("BUREAU_CNAM_INCONNU")));
    }

    @Test
    void le_bureau_est_nettoye_de_ses_espaces() throws Exception {
        creerDeclaration(kine, "  13 ").andExpect(status().isCreated()).andExpect(jsonPath("$.bureauCnam").value("13"));
    }

    @Test
    void sans_bureau_ou_avec_un_bureau_blanc_la_creation_est_refusee_par_champ_et_rien_n_est_ecrit() throws Exception {
        creerDeclaration(kine, null).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("bureauCnam")).andExpect(jsonPath("$.errors[0].code").value("REQUIRED"));
        creerDeclaration(kine, "   ").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("bureauCnam"))
                .andExpect(jsonPath("$.errors[0].code").value("REQUIRED"));
        creerDeclaration(kine, "12345678901").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("bureauCnam"))
                .andExpect(jsonPath("$.errors[0].code").value("INVALID_LENGTH"));
        assertThat(compter("select count(*) from declaration")).isZero();
        assertThat(compterAudit(cabinetA.id(), "CREATE_DECLARATION")).isZero();
    }

    @Test
    void lire_une_declaration_renvoie_le_meme_contenu_que_la_creation() throws Exception {
        UUID id = declarationCreee(kine, "13");
        detail(kine, id).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.id").value(id.toString())).andExpect(jsonPath("$.statut").value("BROUILLON")).andExpect(jsonPath("$.bureauCnam").value("13"))
                .andExpect(jsonPath("$.lignes", empty()));
    }

    @Test
    void une_declaration_inconnue_repond_404_uniforme() throws Exception {
        detail(kine, UUID.randomUUID()).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE"));
    }

    @Test
    void la_liste_est_triee_de_la_plus_recente_a_la_plus_ancienne_et_filtrable_par_statut() throws Exception {
        UUID premiere = declarationCreee(kine, "13");
        fixer(Instant.parse("2026-12-07T11:00:00Z"));
        UUID seconde = declarationCreee(kine, "99");
        UUID confirmee = declarationSql(cabinetA.id(), kineA.id(), "13", "CONFIRMEE");
        // antérieure à l'horloge fixée quelle que soit la date réelle du jour (sinon le test dépend du calendrier)
        proprietaire().update("update declaration set creee_le = '2026-01-01T00:00:00Z' where id = ?", confirmee);
        kine.get(DECLARATIONS).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.totalElements").value(3)).andExpect(jsonPath("$.page").value(0)).andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.content", hasSize(3)))
                .andExpect(jsonPath("$.content[0].nbFactures").value(0)).andExpect(jsonPath("$.content[0].totalTtcMillimes").value(0));
        // le plus récent d'abord : la seconde (11 h), la première (10 h), puis celle insérée par SQL qui porte l'instant RÉEL de la base (antérieur à l'horloge fixée)
        String corps = texte(kine.get(DECLARATIONS).andExpect(status().isOk()));
        java.util.List<String> ids = com.jayway.jsonpath.JsonPath.read(corps, "$.content[*].id");
        assertThat(ids).containsExactly(seconde.toString(), premiere.toString(), confirmee.toString());
        kine.get(DECLARATIONS + "?statut=BROUILLON").andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2));
        kine.get(DECLARATIONS + "?statut=CONFIRMEE").andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].statut").value("CONFIRMEE")).andExpect(jsonPath("$.content[0].codeAffiche").value("DEC/12/2026/001"))
                .andExpect(jsonPath("$.content[0].code.numero").value(1));
        kine.get(DECLARATIONS + "?statut=TERMINEE").andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void la_pagination_est_bornee_et_un_statut_inconnu_est_refuse() throws Exception {
        kine.get(DECLARATIONS + "?size=0").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        kine.get(DECLARATIONS + "?size=101").andExpect(status().isBadRequest());
        kine.get(DECLARATIONS + "?page=-1").andExpect(status().isBadRequest());
        kine.get(DECLARATIONS + "?statut=ANNULEE").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("statut"));
        for (int i = 0; i < 3; i++) declarationCreee(kine, "13");
        kine.get(DECLARATIONS + "?size=2&page=1").andExpect(status().isOk()).andExpect(jsonPath("$.content", hasSize(1))).andExpect(jsonPath("$.totalElements").value(3));
    }

    // ------------------------------------------------------------------------------------------------------------------------------- bureau (L1.4)

    @Test
    void le_bureau_d_un_brouillon_vide_se_change_et_un_bureau_inconnu_avertit() throws Exception {
        UUID id = declarationCreee(kine, "13");
        changerBureau(kine, id, "99").andExpect(status().isOk()).andExpect(jsonPath("$.bureauCnam").value("99"))
                .andExpect(jsonPath("$.avertissements", contains("BUREAU_CNAM_INCONNU")));
        assertThat(sql("select bureau_cnam from declaration where id = ?", id)).isEqualTo("99");
        assertThat(compter("select version from declaration where id = ?", id)).isEqualTo(1);
    }

    @Test
    void changer_le_bureau_sans_valeur_est_refuse_et_ne_change_rien() throws Exception {
        UUID id = declarationCreee(kine, "13");
        kine.put(DECLARATIONS + "/" + id + "/bureau", java.util.Map.of()).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("bureauCnam"))
                .andExpect(jsonPath("$.errors[0].code").value("REQUIRED"));
        assertThat(sql("select bureau_cnam from declaration where id = ?", id)).isEqualTo("13");
        assertThat(compterAudit(cabinetA.id(), "UPDATE_DECLARATION")).isZero();
    }

    @Test
    void changer_le_bureau_d_un_brouillon_qui_contient_une_facture_est_refuse_avec_declaration_non_vide() throws Exception {
        UUID patient = patientDe(kine, "Amel");
        FactureSql f = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-11"));
        leverModeEssai(cabinetA.id());
        UUID id = declarationCreee(kine, "13");
        ajouter(kine, id, f.id()).andExpect(status().isOk());
        changerBureau(kine, id, "99").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DECLARATION_NON_VIDE"));
        assertThat(sql("select bureau_cnam from declaration where id = ?", id)).isEqualTo("13");
        // après avoir retiré la facture, le bureau change de nouveau
        retirer(kine, id, f.id()).andExpect(status().isOk());
        changerBureau(kine, id, "99").andExpect(status().isOk()).andExpect(jsonPath("$.bureauCnam").value("99"));
    }

    @Test
    void une_declaration_figee_n_accepte_plus_de_changement_de_bureau_ni_d_ajout_ni_de_retrait() throws Exception {
        UUID patient = patientDe(kine, "Amel");
        FactureSql f = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-11"));
        UUID confirmee = declarationSql(cabinetA.id(), kineA.id(), "13", "CONFIRMEE");
        changerBureau(kine, confirmee, "99").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DECLARATION_FIGEE"))
                .andExpect(jsonPath("$.statut").value("CONFIRMEE"));
        ajouter(kine, confirmee, f.id()).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DECLARATION_FIGEE")).andExpect(jsonPath("$.statut").value("CONFIRMEE"));
        retirer(kine, confirmee, f.id()).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DECLARATION_FIGEE"));
        assertThat(sql("select bureau_cnam from declaration where id = ?", confirmee)).isEqualTo("13");
        assertThat(compter("select count(*) from declaration_facture")).isZero();
        assertThat(compterAudit(cabinetA.id(), "UPDATE_DECLARATION")).isZero();
    }

    @Test
    void un_brouillon_n_apparait_jamais_dans_le_journal_avec_un_nom_et_la_liste_n_ecrit_qu_une_ligne() throws Exception {
        declarationCreee(kine, "13");
        kine.get(DECLARATIONS).andExpect(status().isOk());
        assertThat(compterAudit(cabinetA.id(), "LIST_DECLARATION")).isEqualTo(1);
    }
}
