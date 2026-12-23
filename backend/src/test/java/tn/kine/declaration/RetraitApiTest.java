package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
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
 * S7a T3 (L1.6, L1.7, ADR-031 point 1) : RETIRER une facture d'un brouillon. Aucun verbe DELETE : le lien est CONSERVÉ (marqué retiré, avec sa date et son auteur) ; la
 * facture, son numéro, sa date, ses montants et ses lignes de séances ne changent PAS ; aucun numéro n'est consommé ; la facture redevient « à déclarer » avec le même numéro ;
 * le retrait est audité ; hors BROUILLON il est refusé. Retirer puis rajouter crée un NOUVEAU lien (ajout seul). Factures de l'API réelle (lignes de séances comprises).
 */
class RetraitApiTest extends DeclarationTestBase {

    private ClientHttp kine;
    private UUID facture;
    private UUID declaration;

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        leverModeEssai(cabinetA.id());
        kine = connecte(KINE_A);
        Dossier d = dossier(kine, "Amel", 10, true, 10, 10);
        facture = facturePecGeneree(kine, d.pec());
        declaration = declarationCreee(kine, "13");
        ajouter(kine, declaration, facture).andExpect(status().isOk());
    }

    private String empreinteFacture() {
        return proprietaire().queryForObject("select md5(f::text || coalesce((select string_agg(s::text, ',' order by s.rang) from facture_seance s where s.facture_id = f.id), ''))"
                + " from facture f where f.id = ?", String.class, facture);
    }

    private String empreinteCompteurs() {
        return proprietaire().queryForObject("select coalesce(string_agg(type || cle || dernier_numero, ',' order by type, cle), '') from compteur_numerotation", String.class);
    }

    @Test
    void le_retrait_ne_change_ni_la_facture_ni_ses_lignes_ni_les_compteurs_et_conserve_le_lien() throws Exception {
        String factureAvant = empreinteFacture();
        String compteursAvant = empreinteCompteurs();
        int lignesAvant = compter("select count(*) from facture_seance where facture_id = ?", facture);
        assertThat(lignesAvant).isEqualTo(10);

        retirer(kine, declaration, facture).andExpect(status().isOk()).andExpect(jsonPath("$.lignes", empty())).andExpect(jsonPath("$.resume.nbFactures").value(0))
                .andExpect(jsonPath("$.resume.totalTtcMillimes").value(0)).andExpect(jsonPath("$.resume.totalHtMillimes").value(0))
                .andExpect(jsonPath("$.resume.totalTvaMillimes").value(0)).andExpect(jsonPath("$.statut").value("BROUILLON"));

        assertThat(empreinteFacture()).as("numéro, date, statut, montants et lignes de séances inchangés").isEqualTo(factureAvant);
        assertThat(empreinteCompteurs()).as("aucun numéro consommé").isEqualTo(compteursAvant);
        assertThat(compter("select count(*) from facture_seance where facture_id = ? and not liberee", facture)).isEqualTo(10);
        assertContinuite(cabinetA.id(), false, 2026);
        assertThat(liensActifs(declaration)).isZero();
        // le lien est CONSERVÉ : marqué retiré, avec sa date et son auteur
        assertThat(compter("select count(*) from declaration_facture where declaration_id = ? and facture_id = ?", declaration, facture)).isEqualTo(1);
        assertThat(compter("select count(*) from declaration_facture where retiree and retiree_le is not null and retiree_par = ?", kineA.id())).isEqualTo(1);
    }

    @Test
    void la_facture_retiree_redevient_a_declarer_avec_le_meme_numero() throws Exception {
        aDeclarer(kine).andExpect(jsonPath("$.items", empty()));
        retirer(kine, declaration, facture).andExpect(status().isOk());
        aDeclarer(kine).andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(1))).andExpect(jsonPath("$.items[0].factureId").value(facture.toString()))
                .andExpect(jsonPath("$.items[0].numeroAffiche").value("0001/2026"));
        proposees(kine, declaration).andExpect(jsonPath("$.items", hasSize(1)));
        resumeADeclarer(kine).andExpect(jsonPath("$.nbADeclarer").value(1));
    }

    @Test
    void le_retrait_est_audite_avec_la_facture_et_sans_nom() throws Exception {
        retirer(kine, declaration, facture).andExpect(status().isOk());
        assertThat(proprietaire().queryForObject("select details->>'operation' from audit_log where action = 'UPDATE_DECLARATION' order by occurred_at desc, id limit 1", String.class))
                .isEqualTo("RETRAIT");
        assertThat(proprietaire().queryForObject("select details->>'factureId' from audit_log where details->>'operation' = 'RETRAIT'", String.class)).isEqualTo(facture.toString());
    }

    @Test
    void retirer_une_facture_qui_n_est_pas_dans_la_declaration_ou_deux_fois_repond_404() throws Exception {
        retirer(kine, declaration, UUID.randomUUID()).andExpect(status().isNotFound());
        UUID autre = declarationCreee(kine, "13");
        retirer(kine, autre, facture).andExpect(status().isNotFound()); // elle est dans l'autre déclaration, pas dans celle-ci
        retirer(kine, declaration, facture).andExpect(status().isOk());
        retirer(kine, declaration, facture).andExpect(status().isNotFound()); // déjà retirée : plus de lien actif
        assertThat(compter("select count(*) from declaration_facture where retiree")).isEqualTo(1);
    }

    @Test
    void retirer_puis_rajouter_cree_un_nouveau_lien_et_l_ancien_reste() throws Exception {
        retirer(kine, declaration, facture).andExpect(status().isOk());
        ajouter(kine, declaration, facture).andExpect(status().isOk()).andExpect(jsonPath("$.lignes", hasSize(1)));
        List<Boolean> etats = proprietaire().queryForList("select retiree from declaration_facture where facture_id = ? order by ajoutee_le, id", Boolean.class, facture);
        assertThat(etats).as("deux lignes : l'ancienne retirée, la nouvelle active").containsExactly(true, false);
        List<UUID> ids = proprietaire().queryForList("select id from declaration_facture where facture_id = ?", UUID.class, facture);
        assertThat(ids).doesNotHaveDuplicates().hasSize(2);
        // retirer et rajouter encore : toujours une ligne de plus
        retirer(kine, declaration, facture).andExpect(status().isOk());
        ajouter(kine, declaration, facture).andExpect(status().isOk());
        assertThat(compter("select count(*) from declaration_facture where facture_id = ?", facture)).isEqualTo(3);
        assertThat(liensActifs(declaration)).isEqualTo(1);
    }

    @Test
    void une_facture_retiree_peut_etre_ajoutee_a_une_autre_declaration() throws Exception {
        retirer(kine, declaration, facture).andExpect(status().isOk());
        UUID autre = declarationCreee(kine, "13");
        ajouter(kine, autre, facture).andExpect(status().isOk()).andExpect(jsonPath("$.lignes", hasSize(1)));
        assertThat(liensActifs(declaration)).isZero();
        assertThat(liensActifs(autre)).isEqualTo(1);
    }

    @Test
    void le_retrait_est_refuse_hors_brouillon_et_ne_change_rien() throws Exception {
        UUID confirmee = declarationSql(cabinetA.id(), kineA.id(), "13", "CONFIRMEE");
        // la facture est déjà liée au brouillon : on utilise un second lien sur une autre facture, dans la déclaration confirmée
        Dossier d2 = dossier(kine, "Hela", 10, true, 10, 10, "2027-03-01");
        UUID facture2 = facturePecGeneree(kine, d2.pec());
        UUID pec2 = proprietaire().queryForObject("select pec_id from facture where id = ?", UUID.class, facture2);
        lienSql(cabinetA.id(), kineA.id(), confirmee, new FactureSql(facture2, pec2, d2.patient(), "x"));
        retirer(kine, confirmee, facture2).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DECLARATION_FIGEE")).andExpect(jsonPath("$.statut").value("CONFIRMEE"));
        assertThat(liensActifs(confirmee)).isEqualTo(1);
        assertThat(compter("select count(*) from declaration_facture where retiree")).isZero();
    }

    @Test
    void la_declaration_et_la_liste_refletent_le_retrait_sans_ecart_de_totaux() throws Exception {
        Dossier d2 = dossier(kine, "Hela", 10, true, 10, 10, "2027-03-01");
        UUID facture2 = facturePecGeneree(kine, d2.pec());
        ajouter(kine, declaration, facture2).andExpect(status().isOk()).andExpect(jsonPath("$.resume.totalTtcMillimes").value(230_000));
        assertThat(sommeTtcSql(declaration)).isEqualTo(230_000);
        retirer(kine, declaration, facture).andExpect(status().isOk()).andExpect(jsonPath("$.resume.totalTtcMillimes").value(115_000))
                .andExpect(jsonPath("$.resume.nbFactures").value(1)).andExpect(jsonPath("$.lignes[0].factureId").value(facture2.toString()));
        assertThat(sommeTtcSql(declaration)).isEqualTo(115_000);
        kine.get(DECLARATIONS).andExpect(jsonPath("$.content[0].nbFactures").value(1)).andExpect(jsonPath("$.content[0].totalTtcMillimes").value(115_000));
    }
}
