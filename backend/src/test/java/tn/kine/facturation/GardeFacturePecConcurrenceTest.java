package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.ClientHttp;

/**
 * S6b T4 (ADR-029 point 6, plan 3.3) : courses entre la génération d'une facture CNAM et les opérations qui changent la composition de la PEC. La PEC est LE point
 * de sérialisation : un seul des deux gagne et l'état final est cohérent, jamais une facture qui contient une séance sortie d'EFFECTUE ou détachée. Sans
 * interblocage (toutes les requêtes se terminent). Données fictives.
 */
class GardeFacturePecConcurrenceTest extends FacturePecTestBase {

    private ClientHttp kine;

    @BeforeEach
    void connecterKine() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kine = connecte(KINE_A);
    }

    private static CompletableFuture<ResultActions> asynchrone(CountDownLatch depart, java.util.concurrent.Callable<ResultActions> tache) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                depart.await();
                return tache.call();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private static int code(CompletableFuture<ResultActions> f) throws Exception {
        return f.get(120, TimeUnit.SECONDS).andReturn().getResponse().getStatus();
    }

    private String corps(CompletableFuture<ResultActions> f) throws Exception {
        return f.get(120, TimeUnit.SECONDS).andReturn().getResponse().getContentAsString();
    }

    @RepeatedTest(4)
    void generation_contre_sortie_d_effectue_un_seul_gagne_et_la_facture_ne_contient_jamais_une_seance_sortie() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 10, 10);
        UUID rdv = d.rdvs().get(9);
        ClientHttp a = connecte(KINE_A);
        ClientHttp b = connecte(KINE_A);
        long versionRdv = versionRdv(rdv);
        CountDownLatch depart = new CountDownLatch(1);
        var generation = asynchrone(depart, () -> generer(a, d.pec(), 10, 115_000L));
        var sortie = asynchrone(depart, () -> {
            java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
            m.put("statut", "ABSENT");
            m.put("confirmerHorsAccord", false);
            m.put("version", versionRdv);
            return b.put(RDV + "/" + rdv + "/statut", m);
        });
        depart.countDown();
        int codeGeneration = code(generation);
        int codeSortie = code(sortie);

        boolean surLaFacture = compter("select count(*) from facture_seance where rendez_vous_id = ? and not liberee", rdv) == 1;
        String statut = sql("select statut from rendez_vous where id = ?", rdv);
        if (codeGeneration == 201) {
            assertThat(codeSortie).as("génération gagnante : la sortie est refusée").isEqualTo(409);
            assertThat(surLaFacture).isTrue();
            assertThat(statut).isEqualTo("EFFECTUE");
            assertThat(compter("select count(*) from facture_seance")).isEqualTo(10);
        } else {
            assertThat(codeSortie).as("sortie gagnante : la génération voit une liste changée").isEqualTo(200);
            assertThat(codeGeneration).isEqualTo(409);
            assertThat(corps(generation)).contains("LISTE_SEANCES_CHANGEE");
            assertThat(surLaFacture).isFalse();
            assertThat(statut).isEqualTo("ABSENT");
            assertThat(compter("select count(*) from facture")).isZero();
            assertThat(compter("select count(*) from compteur_numerotation")).as("aucun numéro consommé").isZero();
        }
        assertThat(ecartsDeCoherence()).isEmpty();
    }

    @RepeatedTest(4)
    void generation_contre_detachement_un_seul_gagne_et_les_lignes_ne_visent_que_des_seances_de_la_pec() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 10, 10);
        UUID rdv = d.rdvs().get(9);
        ClientHttp a = connecte(KINE_A);
        ClientHttp b = connecte(KINE_A);
        long versionRdv = versionRdv(rdv);
        CountDownLatch depart = new CountDownLatch(1);
        var generation = asynchrone(depart, () -> generer(a, d.pec(), 10, 115_000L));
        var detachement = asynchrone(depart, () -> {
            java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
            m.put("pecId", null);
            m.put("confirmerHorsAccord", false);
            m.put("version", versionRdv);
            return b.put(RDV + "/" + rdv + "/pec", m);
        });
        depart.countDown();
        int codeGeneration = code(generation);
        int codeDetachement = code(detachement);

        String pecDeLaSeance = sql("select coalesce(pec_id::text, 'null') from rendez_vous where id = ?", rdv);
        if (codeGeneration == 201) {
            assertThat(codeDetachement).as("génération gagnante : le détachement est refusé").isEqualTo(409);
            assertThat(pecDeLaSeance).isEqualTo(d.pec().toString());
        } else {
            assertThat(codeDetachement).as("détachement gagnant : la génération voit une liste changée").isEqualTo(200);
            assertThat(codeGeneration).isEqualTo(409);
            assertThat(pecDeLaSeance).isEqualTo("null");
            assertThat(compter("select count(*) from facture")).isZero();
        }
        assertThat(compter("select count(*) from facture_seance fs join rendez_vous r on r.id = fs.rendez_vous_id where not fs.liberee"
                + " and r.pec_id is distinct from (select pec_id from facture where id = fs.facture_id)")).isZero();
        assertThat(ecartsDeCoherence()).isEmpty();
    }

    @RepeatedTest(3)
    void ouverture_d_un_encaissement_contre_generation_aucune_seance_a_la_fois_sur_la_facture_cnam_et_sur_une_creance_sans_pec() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 5, 5);
        UUID rdv = d.rdvs().get(4);
        ClientHttp a = connecte(KINE_A);
        ClientHttp b = connecte(KINE_A);
        CountDownLatch depart = new CountDownLatch(1);
        var generation = asynchrone(depart, () -> generer(a, d.pec(), 5, 57_500L));
        var ouverture = asynchrone(depart, () -> ouvrir(b, rdv, 26_500L));
        depart.countDown();
        assertThat(code(generation)).isEqualTo(201);
        assertThat(code(ouverture)).isIn(200, 201);
        assertThat(compter("select count(*) from facture_seance fs join encaissement e on e.rendez_vous_id = fs.rendez_vous_id where not fs.liberee"
                + " and e.pec_id is null and e.statut = 'OUVERTE'")).isZero();
        assertThat(compter("select count(*) from encaissement where rendez_vous_id = ? and pec_id is not null", rdv)).isEqualTo(1);
    }
}
