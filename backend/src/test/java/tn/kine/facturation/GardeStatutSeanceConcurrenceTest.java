package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.ClientHttp;

/**
 * S6a T8 (plan 3.7) : courses de la garde du statut de séance. (1) SORTIE d'EFFECTUE contre PAIEMENT : un seul gagne et l'état est cohérent, jamais un paiement
 * actif sur une séance qui n'est plus EFFECTUE. (2) OUVERTURE contre SORTIE : si la sortie gagne, plus aucun paiement n'est possible ensuite. Sans interblocage
 * (l'ordre global praticien, PEC, rendez-vous, encaissement, compteur est respecté : toutes les requêtes se terminent). Données fictives.
 */
class GardeStatutSeanceConcurrenceTest extends FacturationTestBase {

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

    @RepeatedTest(3)
    void sortie_contre_paiement_un_seul_gagne_et_l_etat_est_coherent_avec_pec_donc_avec_verrou_de_pec() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        UUID rdv = proprietaire().queryForObject("select rendez_vous_id from encaissement where id = ?", UUID.class, enc);
        ClientHttp a = connecte(KINE_A);
        ClientHttp b = connecte(KINE_A);
        long versionRdv = versionRdv(rdv);
        long versionEnc = versionEncaissement(enc);
        CountDownLatch depart = new CountDownLatch(1);
        var sortie = asynchrone(depart, () -> {
            java.util.Map<String, Object> corps = new java.util.LinkedHashMap<>();
            corps.put("statut", "PLANIFIE");
            corps.put("confirmerHorsAccord", false);
            corps.put("version", versionRdv);
            return a.put(RDV + "/" + rdv + "/statut", corps);
        });
        var paiement = asynchrone(depart, () -> payer(b, enc, 5_000, "ESPECES", versionEnc));
        depart.countDown();
        int codeSortie = code(sortie);
        int codePaiement = code(paiement);

        String statutRdv = sql("select statut from rendez_vous where id = ?", rdv);
        int paiements = compter("select count(*) from paiement_patient where encaissement_id = ?", enc);
        String statutCreance = sql("select statut from encaissement where id = ?", enc);
        if (codePaiement == 201) {
            assertThat(codeSortie).as("paiement gagnant : la sortie est refusée").isEqualTo(409);
            assertThat(statutRdv).isEqualTo("EFFECTUE");
            assertThat(paiements).isEqualTo(1);
            assertThat(statutCreance).isEqualTo("OUVERTE");
        } else {
            assertThat(codeSortie).as("sortie gagnante : le paiement est refusé").isEqualTo(200);
            assertThat(codePaiement).isIn(400, 409);
            assertThat(statutRdv).isEqualTo("PLANIFIE");
            assertThat(paiements).isZero();
            assertThat(statutCreance).isEqualTo("ABANDONNEE");
        }
    }

    @RepeatedTest(3)
    void ouverture_contre_sortie_si_la_sortie_gagne_aucun_paiement_n_est_possible_ensuite() throws Exception {
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecCreee(kine, pec(patient, "13", 1));
        UUID rdv = seanceEffectueeAvecPec(kine, patient, pec, "2026-12-07", "09:00");
        ClientHttp a = connecte(KINE_A);
        ClientHttp b = connecte(KINE_A);
        long versionRdv = versionRdv(rdv);
        CountDownLatch depart = new CountDownLatch(1);
        var sortie = asynchrone(depart, () -> {
            java.util.Map<String, Object> corps = new java.util.LinkedHashMap<>();
            corps.put("statut", "ABSENT");
            corps.put("confirmerHorsAccord", false);
            corps.put("version", versionRdv);
            return a.put(RDV + "/" + rdv + "/statut", corps);
        });
        var ouverture = asynchrone(depart, () -> ouvrir(b, rdv, 26_500L));
        depart.countDown();
        int codeSortie = code(sortie);
        int codeOuverture = code(ouverture);

        assertThat(codeSortie).isIn(200, 409);
        assertThat(codeOuverture).isIn(201, 409);
        String statutRdv = sql("select statut from rendez_vous where id = ?", rdv);
        List<UUID> creances = proprietaire().queryForList("select id from encaissement where rendez_vous_id = ?", UUID.class, rdv);
        if (codeSortie == 200) {
            assertThat(statutRdv).isEqualTo("ABSENT");
            for (UUID enc : creances) {
                payer(kine, enc, 1_000, "ESPECES", versionEncaissement(enc)).andExpect(status().isConflict());
            }
            assertThat(compter("select count(*) from paiement_patient")).isZero();
        } else {
            assertThat(statutRdv).isEqualTo("EFFECTUE");
            assertThat(creances).hasSize(1);
        }
        assertThat(creances.size()).isLessThanOrEqualTo(1);
    }
}
