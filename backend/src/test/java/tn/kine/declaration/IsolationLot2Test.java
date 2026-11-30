package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.ClientHttp;

/**
 * S7a T4 à T6 (L1.13, ADR-002, plan 11.2) : ISOLATION des deux cabinets pour CHAQUE nouvelle route du lot 2, dans les DEUX sens : confirmation, dépôt, clôture, factures imprimables,
 * mémoires de séances, fichier. Le cabinet de l'appelant désigne une déclaration de l'AUTRE cabinet, dans CHACUN des quatre statuts : 404 IDENTIQUE à celui d'un identifiant inexistant
 * (jamais TRANSITION_INTERDITE, DECLARATION_VIDE ou 403 qui trahirait l'existence), rien d'écrit (statut, PEC, compteur, audit) ; la déclaration de la cible n'a pas bougé ; le journal de
 * l'appelant ne porte aucun identifiant de la cible ; la suite des codes DEC de chaque cabinet est indépendante. Données fictives.
 */
class IsolationLot2Test extends DeclarationTestBase {

    private ClientHttp clientA;
    private ClientHttp clientB;
    private List<UUID> declarationsA = new ArrayList<>(); // BROUILLON, CONFIRMEE, DEPOSEE, TERMINEE
    private List<UUID> declarationsB = new ArrayList<>();

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        leverModeEssai(cabinetA.id());
        leverModeEssai(cabinetB.id());
        clientA = connecte(KINE_A);
        clientB = connecte(KINE_B);
        declarationsA = quatreStatuts(clientA, cabinetA.id(), kineA.id(), patientDe(clientA, "Amel"));
        declarationsB = quatreStatuts(clientB, cabinetB.id(), kineB.id(), patientDe(clientB, "Hela"));
    }

    /** Une déclaration (une facture) dans chacun des quatre statuts. */
    private List<UUID> quatreStatuts(ClientHttp c, UUID cabinet, UUID kine, UUID patient) throws Exception {
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            UUID d = declarationCreee(c, "13");
            ajouter(c, d, factureReelle(cabinet, kine, patient, "P", "13", LocalDate.parse("2026-12-01")).id()).andExpect(status().isOk());
            if (i >= 1) confirmerDeclaration(c, d).andExpect(status().isOk());
            if (i >= 2) deposer(c, d, null).andExpect(status().isOk());
            if (i >= 3) cloturer(c, d).andExpect(status().isOk());
            ids.add(d);
        }
        return ids;
    }

    private interface Appel {
        ResultActions faire(ClientHttp c, UUID declaration) throws Exception;
    }

    private record Route(String nom, Appel appel) {}

    private static List<Route> routes(DeclarationTestBase t) {
        return List.of(new Route("POST confirmation", t::confirmerDeclaration), new Route("POST depot", (c, d) -> t.deposer(c, d, null)), new Route("POST cloture", t::cloturer),
                new Route("GET factures-imprimables", t::facturesImprimables), new Route("GET memoires-seances", t::memoiresSeances), new Route("GET fichier", t::fichier));
    }

    private void verifierSens(ClientHttp appelant, UUID cabinetAppelant, List<UUID> cibles, List<UUID> miennes) throws Exception {
        UUID inconnu = UUID.randomUUID();
        for (Route r : routes(this)) {
            String modele = sansIdentifiants(texte(r.appel().faire(appelant, inconnu).andExpect(status().isNotFound())));
            for (UUID cible : cibles) {
                String avant = empreinte();
                String reel = sansIdentifiants(texte(r.appel().faire(appelant, cible).andExpect(status().isNotFound())));
                assertThat(reel).as(r.nom() + " : 404 identique à un identifiant inexistant").isEqualTo(modele);
                assertThat(empreinte()).as(r.nom() + " : rien d'écrit ni d'audité").isEqualTo(avant);
            }
        }
        // les déclarations de la cible n'ont pas bougé
        List<String> statuts = proprietaire().queryForList("select statut from declaration where id in (" + String.join(",", cibles.stream().map(u -> "'" + u + "'").toList())
                + ") order by array_position(array['BROUILLON','CONFIRMEE','DEPOSEE','TERMINEE'], statut)", String.class);
        assertThat(statuts).containsExactly("BROUILLON", "CONFIRMEE", "DEPOSEE", "TERMINEE");
        // le journal de l'appelant ne porte aucun identifiant de la cible
        for (UUID cible : cibles) {
            assertThat(compter("select count(*) from audit_log where cabinet_id = ? and (ressource_id = ? or details::text like ?)", cabinetAppelant, cible, "%" + cible + "%")).isZero();
        }
        // ses propres déclarations restent accessibles (la route fonctionne bien : le 404 ci-dessus vient du cabinet, pas d'un défaut de la route)
        facturesImprimables(appelant, miennes.get(1)).andExpect(status().isOk());
        memoiresSeances(appelant, miennes.get(1)).andExpect(status().isOk());
    }

    @Test
    void b_ne_peut_ni_confirmer_ni_deposer_ni_cloturer_ni_imprimer_dans_les_declarations_de_a() throws Exception {
        verifierSens(clientB, cabinetB.id(), declarationsA, declarationsB);
    }

    @Test
    void a_ne_peut_ni_confirmer_ni_deposer_ni_cloturer_ni_imprimer_dans_les_declarations_de_b() throws Exception {
        verifierSens(clientA, cabinetA.id(), declarationsB, declarationsA);
    }

    @Test
    void la_suite_des_codes_dec_de_chaque_cabinet_est_independante() throws Exception {
        // chaque cabinet : trois déclarations confirmées (001, 002, 003) : les deux suites sont indépendantes
        assertThat(sql("select string_agg(code_numero::text, ',' order by code_numero) from declaration where cabinet_id = ?", cabinetA.id())).isEqualTo("1,2,3");
        assertThat(sql("select string_agg(code_numero::text, ',' order by code_numero) from declaration where cabinet_id = ?", cabinetB.id())).isEqualTo("1,2,3");
        UUID nouvelle = declarationCreee(clientA, "13");
        ajouter(clientA, nouvelle, factureReelle(cabinetA.id(), kineA.id(), patientDe(clientA, "Lina"), "Lina", "13", LocalDate.parse("2026-12-01")).id()).andExpect(status().isOk());
        confirmerDeclaration(clientA, nouvelle).andExpect(status().isOk());
        assertThat(sql("select max(code_numero)::text from declaration where cabinet_id = ?", cabinetA.id())).isEqualTo("4");
        assertThat(sql("select max(code_numero)::text from declaration where cabinet_id = ?", cabinetB.id())).as("la suite de B n'a pas bougé").isEqualTo("3");
    }

    @Test
    void les_gestes_de_chaque_cabinet_n_ecrivent_que_dans_son_propre_journal() throws Exception {
        int lignesA = compterAudit(cabinetA.id(), "TRANSITION_DECLARATION");
        UUID nouvelle = declarationCreee(clientB, "13");
        ajouter(clientB, nouvelle, factureReelle(cabinetB.id(), kineB.id(), patientDe(clientB, "Lina"), "Lina", "13", LocalDate.parse("2026-12-01")).id()).andExpect(status().isOk());
        confirmerDeclaration(clientB, nouvelle).andExpect(status().isOk());
        assertThat(compterAudit(cabinetA.id(), "TRANSITION_DECLARATION")).isEqualTo(lignesA);
        for (UUID a : declarationsA) {
            assertThat(compter("select count(*) from audit_log where cabinet_id = ? and (ressource_id = ? or details::text like ?)", cabinetB.id(), a, "%" + a + "%")).isZero();
        }
    }
}
