package tn.kine.declaration;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/**
 * S7a T3 (plan 7, ADR-031 point 7) : {@code FactureRef.declaration} (additif, nullable) est alimenté par le port {@code DeclarationDeFacture} : la déclaration ACTIVE qui contient
 * la facture (id, code affiché, statut), nulle sinon (y compris après un retrait). Visible sur l'aperçu de facturation d'une PEC ({@code facture}) et sur la créance d'une séance
 * facturée à la CNAM ({@code factureCnam}). Factures de l'API réelle.
 */
class FactureRefDeclarationTest extends DeclarationTestBase {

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
    }

    @Test
    void la_reference_de_facture_de_l_apercu_porte_la_declaration_active_et_la_perd_au_retrait() throws Exception {
        facturation(kine, dossier.pec()).andExpect(status().isOk()).andExpect(jsonPath("$.factureActive.id").value(facture.toString())).andExpect(jsonPath("$.factureActive.declaration").value(nullValue()));
        ajouter(kine, declaration, facture).andExpect(status().isOk());
        facturation(kine, dossier.pec()).andExpect(status().isOk()).andExpect(jsonPath("$.factureActive.declaration.id").value(declaration.toString()))
                .andExpect(jsonPath("$.factureActive.declaration.statut").value("BROUILLON")).andExpect(jsonPath("$.factureActive.declaration.codeAffiche").value(nullValue()));
        retirer(kine, declaration, facture).andExpect(status().isOk());
        facturation(kine, dossier.pec()).andExpect(status().isOk()).andExpect(jsonPath("$.factureActive.declaration").value(nullValue()));
    }

    @Test
    void une_declaration_confirmee_expose_son_code_et_son_statut() throws Exception {
        UUID confirmee = declarationSql(cabinetA.id(), kineA.id(), "13", "CONFIRMEE");
        lienSql(cabinetA.id(), kineA.id(), confirmee, new FactureSql(facture, proprietaire().queryForObject("select pec_id from facture where id = ?", UUID.class, facture),
                dossier.patient(), "x"));
        facturation(kine, dossier.pec()).andExpect(status().isOk()).andExpect(jsonPath("$.factureActive.declaration.id").value(confirmee.toString()))
                .andExpect(jsonPath("$.factureActive.declaration.statut").value("CONFIRMEE")).andExpect(jsonPath("$.factureActive.declaration.codeAffiche").value("DEC/12/2026/001"));
    }

    @Test
    void la_creance_d_une_seance_facturee_a_la_cnam_porte_la_declaration_de_sa_facture() throws Exception {
        Dossier d2 = dossier(kine, "Hela", 10, true, 3, 3, "2027-03-01");
        UUID encaissement = encaissementOuvert(kine, d2.rdvs().get(0), 26_500L); // la créance est ouverte AVANT la facture CNAM (comme S6b)
        UUID facture2 = facturePecGeneree(kine, d2.pec());
        kine.get("/api/v1/encaissements/" + encaissement).andExpect(status().isOk()).andExpect(jsonPath("$.factureCnam.id").value(facture2.toString()))
                .andExpect(jsonPath("$.factureCnam.declaration").value(nullValue()));
        ajouter(kine, declaration, facture2).andExpect(status().isOk());
        kine.get("/api/v1/encaissements/" + encaissement).andExpect(status().isOk()).andExpect(jsonPath("$.factureCnam.declaration.id").value(declaration.toString()))
                .andExpect(jsonPath("$.factureCnam.declaration.statut").value("BROUILLON"));
        // la facture de séance (hors CNAM) est un autre champ : jamais de déclaration
        kine.get("/api/v1/encaissements/" + encaissement).andExpect(jsonPath("$.facture").value(nullValue()));
    }

    @Test
    void la_lecture_de_la_reference_ne_change_pas_la_facture_ni_la_declaration() throws Exception {
        ajouter(kine, declaration, facture).andExpect(status().isOk());
        String avant = proprietaire().queryForObject("select md5(f::text) from facture f where f.id = ?", String.class, facture);
        facturation(kine, dossier.pec()).andExpect(status().isOk());
        org.assertj.core.api.Assertions.assertThat(proprietaire().queryForObject("select md5(f::text) from facture f where f.id = ?", String.class, facture)).isEqualTo(avant);
    }

    /** D-168 : l'étape « Déclaration » du stepper de la PEC dit « Déposée le jj/mm/aaaa » : la référence porte {@code dateDepot} (nul tant que la déclaration n'est pas déposée). */
    @Test
    void la_reference_porte_la_date_de_depot_une_fois_la_declaration_deposee_et_terminee_d168() throws Exception {
        ajouter(kine, declaration, facture).andExpect(status().isOk());
        facturation(kine, dossier.pec()).andExpect(status().isOk()).andExpect(jsonPath("$.factureActive.declaration.dateDepot").value(nullValue()));
        confirmerDeclaration(kine, declaration).andExpect(status().isOk());
        facturation(kine, dossier.pec()).andExpect(status().isOk()).andExpect(jsonPath("$.factureActive.declaration.statut").value("CONFIRMEE"))
                .andExpect(jsonPath("$.factureActive.declaration.dateDepot").value(nullValue()))
                .andExpect(jsonPath("$.factureActive.declaration.codeAffiche").value("DEC/12/2026/001"));
        deposer(kine, declaration, "2026-12-07").andExpect(status().isOk());
        facturation(kine, dossier.pec()).andExpect(status().isOk()).andExpect(jsonPath("$.factureActive.declaration.statut").value("DEPOSEE"))
                .andExpect(jsonPath("$.factureActive.declaration.dateDepot").value("2026-12-07"));
        cloturer(kine, declaration).andExpect(status().isOk());
        facturation(kine, dossier.pec()).andExpect(status().isOk()).andExpect(jsonPath("$.factureActive.declaration.statut").value("TERMINEE"))
                .andExpect(jsonPath("$.factureActive.declaration.dateDepot").value("2026-12-07"));
    }
}
