package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.ClientHttp;

/**
 * S6b T6 : matrice d'ISOLATION des deux cabinets, dans les DEUX sens. Chaque route de la facture CNAM, du mémoire et des gardes, appelée avec l'identifiant d'une
 * ressource de l'autre cabinet, répond un 404 IDENTIQUE à celui d'un identifiant inexistant, sans rien écrire (ni facture, ni ligne, ni numéro, ni audit) ; le
 * journal d'un cabinet ne porte aucune référence à l'autre. Les suites de numéros sont indépendantes. Données fictives.
 */
class FacturePecIsolationTest extends FacturePecTestBase {

    private ClientHttp kineA;
    private ClientHttp kineB;
    private Dossier a;
    private Dossier b;
    private UUID factureA;
    private UUID factureB;

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kineA = connecte(KINE_A);
        kineB = connecte(KINE_B);
        a = dossier(kineA, "Amel", 10, true, 3, 3);
        b = dossier(kineB, "Hela", 10, true, 3, 3);
        factureA = facturePecGeneree(kineA, a.pec());
        factureB = facturePecGeneree(kineB, b.pec());
    }

    private record Route(String nom, BiFunction<ClientHttp, Object[], ResultActions> appel) {}

    private int ecritures() {
        return compter("select count(*) from facture") + compter("select count(*) from facture_seance") + compter("select coalesce(sum(dernier_numero), 0) from compteur_numerotation")
                + compter("select count(*) from audit_log");
    }

    private void verifierSens(ClientHttp appelant, UUID cabinetAppelant, Dossier cible, UUID factureCible, ClientHttp proprietaireDeLaCible) throws Exception {
        UUID inconnu = UUID.randomUUID();
        List<Route> routes = List.of(
                new Route("GET memoire", (c, ids) -> unchecked(() -> memoire(c, (UUID) ids[0]))),
                new Route("GET facturation", (c, ids) -> unchecked(() -> facturation(c, (UUID) ids[0]))),
                new Route("POST facture", (c, ids) -> unchecked(() -> generer(c, (UUID) ids[0], 3, 34_500L))),
                new Route("GET facture-pec", (c, ids) -> unchecked(() -> lireFacturePec(c, (UUID) ids[1]))),
                new Route("POST avoir", (c, ids) -> unchecked(() -> avoirPec(c, (UUID) ids[1], "AUTRE"))),
                new Route("PUT statut de la séance", (c, ids) -> unchecked(() -> c.put(RDV + "/" + ids[2] + "/statut",
                        Map.of("statut", "ABSENT", "confirmerHorsAccord", false, "version", 0)))),
                new Route("PUT détachement de la séance", (c, ids) -> unchecked(() -> {
                    Map<String, Object> corps = new java.util.LinkedHashMap<>();
                    corps.put("pecId", null);
                    corps.put("confirmerHorsAccord", false);
                    corps.put("version", 0);
                    return c.put(RDV + "/" + ids[2] + "/pec", corps);
                })),
                new Route("POST réouverture", (c, ids) -> unchecked(() -> c.post(PEC + "/" + ids[0] + "/reouverture", Map.of("version", 0)))));
        for (Route r : routes) {
            int avant = ecritures();
            String modele = sansIdentifiants(texte(r.appel().apply(appelant, new Object[]{inconnu, inconnu, inconnu}).andExpect(status().isNotFound())));
            String reel = sansIdentifiants(texte(r.appel().apply(appelant, new Object[]{cible.pec(), factureCible, cible.rdvs().get(0)}).andExpect(status().isNotFound())));
            assertThat(reel).as(r.nom() + " : 404 identique à un identifiant inexistant").isEqualTo(modele);
            assertThat(ecritures()).as(r.nom() + " : aucune écriture").isEqualTo(avant);
        }
        // la ressource du propriétaire n'a pas bougé
        assertThat(sql("select statut from facture where id = ?", factureCible)).isEqualTo("EMISE");
        assertThat(sql("select statut from rendez_vous where id = ?", cible.rdvs().get(0))).isEqualTo("EFFECTUE");
        assertThat(sql("select pec_id::text from rendez_vous where id = ?", cible.rdvs().get(0))).isEqualTo(cible.pec().toString());
        assertThat(sql("select statut_cycle from prise_en_charge where id = ?", cible.pec())).isEqualTo("CONFIRMEE");
        // le journal de l'appelant ne porte aucune référence à la cible
        assertThat(compter("select count(*) from audit_log where cabinet_id = ? and (ressource_id in (?, ?, ?) or patient_id = ? or details::text like ?)", cabinetAppelant,
                cible.pec(), factureCible, cible.rdvs().get(0), cible.patient(), "%" + cible.pec() + "%")).isZero();
        proprietaireDeLaCible.get(FACTURES_PEC + "/" + factureCible).andExpect(status().isOk());
    }

    @FunctionalInterface
    private interface Appelable {
        ResultActions appeler() throws Exception;
    }

    private static ResultActions unchecked(Appelable a) {
        try {
            return a.appeler();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void le_kine_de_b_ne_voit_rien_de_a_toutes_les_routes_donnent_404_sans_ecriture() throws Exception {
        verifierSens(kineB, cabinetB.id(), a, factureA, kineA);
    }

    @Test
    void le_kine_de_a_ne_voit_rien_de_b_toutes_les_routes_donnent_404_sans_ecriture() throws Exception {
        verifierSens(kineA, cabinetA.id(), b, factureB, kineB);
    }

    @Test
    void les_suites_de_numeros_sont_independantes_et_chaque_cabinet_a_sa_propre_continuite() throws Exception {
        assertThat(proprietaire().queryForObject("select numero from facture where id = ?", Integer.class, factureA)).isEqualTo(1);
        assertThat(proprietaire().queryForObject("select numero from facture where id = ?", Integer.class, factureB)).isEqualTo(1);
        avoirPec(kineA, factureA, "AUTRE").andExpect(status().isCreated()).andExpect(jsonPath("$.numeroAffiche").value("E-0002/2026"));
        assertThat(compter("select dernier_numero from compteur_numerotation where cabinet_id = ?", cabinetB.id())).isEqualTo(1);
        lireFacturePec(kineB, factureB).andExpect(jsonPath("$.numeroAffiche").value("E-0001/2026")).andExpect(jsonPath("$.statut").value("EMISE"));
        assertContinuite(cabinetA.id(), true, 2026);
        assertContinuite(cabinetB.id(), true, 2026);
    }

    @Test
    void la_validation_du_comptable_de_a_ne_change_pas_les_documents_de_b() throws Exception {
        leverModeEssai(cabinetA.id());
        Dossier a2 = dossier(kineA, "Nour", 10, true, 3, 3, "2027-03-01");
        genererDepuisApercu(kineA, a2.pec()).andExpect(status().isCreated()).andExpect(jsonPath("$.essai").value(false)).andExpect(jsonPath("$.numeroAffiche").value("0001/2026"));
        Dossier b2 = dossier(kineB, "Sami", 10, true, 3, 3, "2027-03-01");
        genererDepuisApercu(kineB, b2.pec()).andExpect(status().isCreated()).andExpect(jsonPath("$.essai").value(true)).andExpect(jsonPath("$.numeroAffiche").value("E-0002/2026"));
    }

    @Test
    void la_garde_de_b_ne_voit_pas_les_lignes_de_a_une_seance_de_b_se_modifie_librement() throws Exception {
        Dossier b2 = dossier(kineB, "Sami", 10, true, 3, 3, "2027-03-01");
        statut(kineB, b2.rdvs().get(0), "ABSENT", false).andExpect(status().isOk());
        rouvrir(kineB, b2.pec()).andExpect(status().isOk());
    }
}
