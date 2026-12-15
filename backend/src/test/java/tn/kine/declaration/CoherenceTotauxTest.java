package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/**
 * S7a T3 (D-71, plan 3.6 a et 5.3) : CONTRÔLE DE COHÉRENCE, jamais de correction. Pour chaque déclaration, le résumé de l'API (somme calculée) est égal à la somme SQL des TTC, HT
 * et TVA des factures liées non retirées : à chaque étape (vide, après ajout, après retrait, après réadjonction) et dans la liste comme dans le détail. Aucun total n'est stocké :
 * la base ne peut pas diverger. Factures SQL (montants maîtrisés, dont deux TVA différentes).
 */
class CoherenceTotauxTest extends DeclarationTestBase {

    private ClientHttp kine;
    private UUID patient;
    private UUID declaration;
    private FactureSql f1;
    private FactureSql f2;
    private FactureSql f3;

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kine = connecte(KINE_A);
        patient = patientDe(kine, "Amel");
        f1 = factureCnam(cabinetA.id(), kineA.id(), patient, "Amel", "13", false, LocalDate.parse("2026-12-01"), 115_000, 107_477, 7_523);
        f2 = factureCnam(cabinetA.id(), kineA.id(), patient, "Amel", "13", false, LocalDate.parse("2026-12-02"), 34_500, 32_243, 2_257);
        f3 = factureCnam(cabinetA.id(), kineA.id(), patient, "Amel", "13", false, LocalDate.parse("2026-12-03"), 50_000, 50_000, 0); // taux de 0 %
        declaration = declarationCreee(kine, "13");
    }

    private long sommeSql(String colonne) {
        Long n = proprietaire().queryForObject("select coalesce(sum(f." + colonne + "), 0) from declaration_facture l join facture f on f.id = l.facture_id"
                + " where l.declaration_id = ? and not l.retiree", Long.class, declaration);
        return n == null ? 0 : n;
    }

    private void verifier() throws Exception {
        String corps = texte(detail(kine, declaration).andExpect(status().isOk()));
        Number ttc = com.jayway.jsonpath.JsonPath.read(corps, "$.resume.totalTtcMillimes");
        Number ht = com.jayway.jsonpath.JsonPath.read(corps, "$.resume.totalHtMillimes");
        Number tva = com.jayway.jsonpath.JsonPath.read(corps, "$.resume.totalTvaMillimes");
        Number nb = com.jayway.jsonpath.JsonPath.read(corps, "$.resume.nbFactures");
        assertThat(ttc.longValue()).as("TTC : API = somme SQL").isEqualTo(sommeSql("total_ttc_millimes"));
        assertThat(ht.longValue()).as("HT : API = somme SQL").isEqualTo(sommeSql("total_ht_millimes"));
        assertThat(tva.longValue()).as("TVA : API = somme SQL").isEqualTo(sommeSql("total_tva_millimes"));
        assertThat(ht.longValue() + tva.longValue()).as("HT + TVA = TTC").isEqualTo(ttc.longValue());
        assertThat(nb.intValue()).isEqualTo(liensActifs(declaration));
        String liste = texte(kine.get(DECLARATIONS).andExpect(status().isOk()));
        List<Number> ttcListe = com.jayway.jsonpath.JsonPath.read(liste, "$.content[?(@.id=='" + declaration + "')].totalTtcMillimes");
        assertThat(ttcListe).hasSize(1);
        assertThat(ttcListe.get(0).longValue()).as("la liste dit la même chose que le détail").isEqualTo(ttc.longValue());
    }

    @Test
    void le_resume_egale_la_somme_sql_a_chaque_etape() throws Exception {
        verifier(); // vide
        ajouter(kine, declaration, f1.id(), f2.id()).andExpect(status().isOk());
        verifier();
        ajouter(kine, declaration, f3.id()).andExpect(status().isOk());
        verifier();
        retirer(kine, declaration, f2.id()).andExpect(status().isOk());
        verifier();
        ajouter(kine, declaration, f2.id()).andExpect(status().isOk()); // réadjonction : nouveau lien
        verifier();
        retirer(kine, declaration, f1.id()).andExpect(status().isOk());
        retirer(kine, declaration, f2.id()).andExpect(status().isOk());
        retirer(kine, declaration, f3.id()).andExpect(status().isOk());
        verifier(); // de nouveau vide
        assertThat(sommeSql("total_ttc_millimes")).isZero();
    }

    @Test
    void aucune_colonne_de_total_n_existe_dans_les_tables_de_la_declaration() {
        assertThat(proprietaire().queryForList("select column_name from information_schema.columns where table_name in ('declaration', 'declaration_facture')"
                + " and (column_name like '%millimes%' or column_name like 'total%' or column_name like 'montant%')", String.class))
                .as("les totaux sont CALCULÉS, jamais stockés (ADR-031 point 5)").isEmpty();
    }

    @Test
    void la_somme_des_tva_n_est_pas_un_recalcul_global_a_confirmer() throws Exception {
        ajouter(kine, declaration, f1.id(), f1.id(), f2.id(), f3.id()).andExpect(status().isOk());
        String corps = texte(detail(kine, declaration));
        Number tva = com.jayway.jsonpath.JsonPath.read(corps, "$.resume.totalTvaMillimes");
        assertThat(tva.longValue()).isEqualTo(7_523 + 2_257 + 0);
    }
}
