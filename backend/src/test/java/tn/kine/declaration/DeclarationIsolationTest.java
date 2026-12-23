package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.ClientHttp;

/**
 * S7a T1 à T3 (L1.13, ADR-002, plan 11.2) : matrice d'ISOLATION des deux cabinets, dans les DEUX sens. Chaque route qui désigne une déclaration ou une facture de l'autre
 * cabinet répond un 404 IDENTIQUE à celui d'un identifiant inexistant, sans rien écrire (ni lien, ni déclaration, ni audit) ; les listes sont indépendantes ; le journal d'un
 * cabinet ne porte aucun identifiant de l'autre. Données fictives.
 */
class DeclarationIsolationTest extends DeclarationTestBase {

    private ClientHttp clientA;
    private ClientHttp clientB;
    private UUID declarationA;
    private UUID declarationB;
    private FactureSql factureA;
    private FactureSql factureB;
    private FactureSql libreA;
    private FactureSql libreB;

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        clientA = connecte(KINE_A);
        clientB = connecte(KINE_B);
        UUID patientA = patientDe(clientA, "Amel");
        UUID patientB = patientDe(clientB, "Hela");
        factureA = factureReelle(cabinetA.id(), kineA.id(), patientA, "Amel", "13", LocalDate.parse("2026-12-11"));
        factureB = factureReelle(cabinetB.id(), kineB.id(), patientB, "Hela", "13", LocalDate.parse("2026-12-11"));
        libreA = factureReelle(cabinetA.id(), kineA.id(), patientA, "Amel", "13", LocalDate.parse("2026-12-11"));
        libreB = factureReelle(cabinetB.id(), kineB.id(), patientB, "Hela", "13", LocalDate.parse("2026-12-11"));
        declarationA = declarationCreee(clientA, "13");
        declarationB = declarationCreee(clientB, "13");
        ajouter(clientA, declarationA, factureA.id()).andExpect(status().isOk());
        ajouter(clientB, declarationB, factureB.id()).andExpect(status().isOk());
    }

    private int ecritures() {
        return compter("select count(*) from declaration") + compter("select count(*) from declaration_facture") + compter("select coalesce(sum(version), 0) from declaration")
                + compter("select count(*) from declaration_facture where retiree") + compter("select count(*) from audit_log where action <> 'LOGIN'");
    }

    private interface Appel {
        ResultActions faire(ClientHttp c, UUID declaration, UUID facture, UUID factureDeLAppelant) throws Exception;
    }

    private record Route(String nom, Appel appel) {}

    private void verifierSens(ClientHttp appelant, UUID cabinetAppelant, UUID declarationAppelant, UUID declarationCible, UUID factureCible, UUID libreAppelant,
                              UUID idCabinetCible) throws Exception {
        UUID inconnu = UUID.randomUUID();
        List<Route> routes = List.of(
                new Route("GET détail", (c, d, f, mienne) -> detail(c, d)),
                new Route("PUT bureau", (c, d, f, mienne) -> changerBureau(c, d, "99")),
                new Route("GET factures-proposees", (c, d, f, mienne) -> proposees(c, d)),
                new Route("POST ajout (déclaration de l'autre, facture de l'appelant)", (c, d, f, mienne) -> ajouter(c, d, mienne)),
                new Route("POST retrait (déclaration de l'autre)", (c, d, f, mienne) -> retirer(c, d, f)));
        for (Route r : routes) {
            int avant = ecritures();
            String modele = sansIdentifiants(texte(r.appel().faire(appelant, inconnu, inconnu, libreAppelant).andExpect(status().isNotFound())));
            String reel = sansIdentifiants(texte(r.appel().faire(appelant, declarationCible, factureCible, libreAppelant).andExpect(status().isNotFound())));
            assertThat(reel).as(r.nom() + " : 404 identique à un identifiant inexistant").isEqualTo(modele);
            assertThat(ecritures()).as(r.nom() + " : aucune écriture").isEqualTo(avant);
        }
        // sa propre déclaration, la facture de l'AUTRE cabinet : 404 identique à une facture inconnue, rien d'écrit
        int avant = ecritures();
        String modele = sansIdentifiants(texte(ajouter(appelant, declarationAppelant, inconnu).andExpect(status().isNotFound())));
        String reel = sansIdentifiants(texte(ajouter(appelant, declarationAppelant, factureCible).andExpect(status().isNotFound())));
        assertThat(reel).as("ajout de la facture de l'autre cabinet : 404 identique à une facture inconnue").isEqualTo(modele);
        String modeleRetrait = sansIdentifiants(texte(retirer(appelant, declarationAppelant, inconnu).andExpect(status().isNotFound())));
        String reelRetrait = sansIdentifiants(texte(retirer(appelant, declarationAppelant, factureCible).andExpect(status().isNotFound())));
        assertThat(reelRetrait).isEqualTo(modeleRetrait);
        assertThat(ecritures()).isEqualTo(avant);
        // un lot MÊLÉ (une facture à soi, une facture de l'autre) est refusé en entier : rien n'est ajouté
        ajouter(appelant, declarationAppelant, libreAppelant, factureCible).andExpect(status().isNotFound());
        assertThat(ecritures()).isEqualTo(avant);
        // la ressource de la cible n'a pas bougé
        assertThat(sql("select bureau_cnam from declaration where id = ?", declarationCible)).isEqualTo("13");
        assertThat(liensActifs(declarationCible)).isEqualTo(1);
        // le journal de l'appelant ne porte aucune référence à la cible
        assertThat(compter("select count(*) from audit_log where cabinet_id = ? and (ressource_id = ? or details::text like ? or details::text like ?)", cabinetAppelant,
                declarationCible, "%" + declarationCible + "%", "%" + factureCible + "%")).isZero();
    }

    @Test
    void b_ne_peut_ni_lire_ni_modifier_ni_ajouter_ni_retirer_dans_les_declarations_de_a() throws Exception {
        verifierSens(clientB, cabinetB.id(), declarationB, declarationA, factureA.id(), libreB.id(), cabinetA.id());
    }

    @Test
    void a_ne_peut_ni_lire_ni_modifier_ni_ajouter_ni_retirer_dans_les_declarations_de_b() throws Exception {
        verifierSens(clientA, cabinetA.id(), declarationA, declarationB, factureB.id(), libreA.id(), cabinetB.id());
    }

    @Test
    void les_listes_et_les_propositions_sont_independantes_dans_les_deux_sens() throws Exception {
        List<String> idsA = lire(clientA.get(DECLARATIONS).andExpect(status().isOk()), "$.content[*].id");
        List<String> idsB = lire(clientB.get(DECLARATIONS).andExpect(status().isOk()), "$.content[*].id");
        assertThat(idsA).containsExactly(declarationA.toString());
        assertThat(idsB).containsExactly(declarationB.toString());
        // A et B ne voient chacun que leur facture libre
        List<String> libresA = lire(aDeclarer(clientA).andExpect(status().isOk()), "$.items[*].factureId");
        List<String> libresB = lire(aDeclarer(clientB).andExpect(status().isOk()), "$.items[*].factureId");
        assertThat(libresA).containsExactly(libreA.id().toString());
        assertThat(libresB).containsExactly(libreB.id().toString());
        resumeADeclarer(clientA).andExpect(status().isOk()).andExpect(jsonPath("$.nbADeclarer").value(1));
        List<String> proposeesA = lire(proposees(clientA, declarationA).andExpect(status().isOk()), "$.items[*].factureId");
        assertThat(proposeesA).containsExactly(libreA.id().toString());
    }

    @Test
    void les_actions_de_chaque_cabinet_n_ecrivent_que_dans_son_propre_journal() throws Exception {
        int lignesA = compterAudit(cabinetA.id(), "UPDATE_DECLARATION");
        ajouter(clientB, declarationB, libreB.id()).andExpect(status().isOk());
        assertThat(compterAudit(cabinetA.id(), "UPDATE_DECLARATION")).isEqualTo(lignesA);
        assertThat(compter("select count(*) from audit_log where cabinet_id = ? and (details::text like ? or details::text like ?)", cabinetB.id(),
                "%" + declarationA + "%", "%" + factureA.id() + "%")).isZero();
        assertThat(compter("select count(*) from audit_log where cabinet_id = ? and (details::text like ? or details::text like ?)", cabinetA.id(),
                "%" + declarationB + "%", "%" + factureB.id() + "%")).isZero();
    }
}
