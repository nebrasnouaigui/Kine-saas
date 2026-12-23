package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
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
 * S7a T5 (L2.5, plan 4 : « le second de deux clics simultanés reçoit TRANSITION_INTERDITE »). Deux gestes IDENTIQUES simultanés sur la même déclaration : un seul réussit, l'autre
 * reçoit 409 TRANSITION_INTERDITE ; les PEC ne sont écrites qu'UNE fois (version incrémentée une seule fois) ; un seul événement d'audit de la transition. Répétés. Données fictives.
 */
class ConcurrenceTransitionsTest extends DeclarationTestBase {

    private ClientHttp kine;
    private UUID patient;

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        leverModeEssai(cabinetA.id());
        kine = connecte(KINE_A);
        patient = patientDe(kine, "Amel");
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

    private static String corps(CompletableFuture<ResultActions> f) throws Exception {
        return f.get(120, TimeUnit.SECONDS).andReturn().getResponse().getContentAsString();
    }

    private void unSeulGagne(CompletableFuture<ResultActions> un, CompletableFuture<ResultActions> deux) throws Exception {
        int c1 = code(un);
        int c2 = code(deux);
        assertThat(List.of(c1, c2)).as("un seul gagne").containsExactlyInAnyOrder(200, 409);
        assertThat(corps(c1 == 409 ? un : deux)).contains("TRANSITION_INTERDITE");
    }

    @RepeatedTest(6)
    void deux_deposer_simultanes_un_seul_reussit_les_pec_sont_posees_une_fois_et_un_seul_audit() throws Exception {
        FactureSql f1 = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        FactureSql f2 = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-02"));
        UUID d = declarationConfirmee(kine, "13", f1, f2);
        long v1 = Long.parseLong(sql("select version::text from prise_en_charge where id = ?", f1.pec()));
        long v2 = Long.parseLong(sql("select version::text from prise_en_charge where id = ?", f2.pec()));
        int audits = compterAudit(cabinetA.id(), "TRANSITION_DECLARATION");
        ClientHttp a = connecte(KINE_A);
        ClientHttp b = connecte(KINE_A);
        CountDownLatch depart = new CountDownLatch(1);
        var un = asynchrone(depart, () -> deposer(a, d, "2026-12-07"));
        var deux = asynchrone(depart, () -> deposer(b, d, "2026-12-07"));
        depart.countDown();
        unSeulGagne(un, deux);
        assertThat(sql("select statut from declaration where id = ?", d)).isEqualTo("DEPOSEE");
        assertThat(Long.parseLong(sql("select version::text from prise_en_charge where id = ?", f1.pec()))).as("PEC écrite une seule fois").isEqualTo(v1 + 1);
        assertThat(Long.parseLong(sql("select version::text from prise_en_charge where id = ?", f2.pec()))).isEqualTo(v2 + 1);
        assertThat(compterAudit(cabinetA.id(), "TRANSITION_DECLARATION")).as("un seul événement d'audit").isEqualTo(audits + 1);
    }

    @RepeatedTest(6)
    void deux_confirmer_simultanes_un_seul_reussit_et_un_seul_numero_est_consomme() throws Exception {
        FactureSql f = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        UUID d = declarationCreee(kine, "13");
        ajouter(kine, d, f.id()).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        ClientHttp a = connecte(KINE_A);
        ClientHttp b = connecte(KINE_A);
        CountDownLatch depart = new CountDownLatch(1);
        var un = asynchrone(depart, () -> confirmerDeclaration(a, d));
        var deux = asynchrone(depart, () -> confirmerDeclaration(b, d));
        depart.countDown();
        unSeulGagne(un, deux);
        assertThat(sql("select dernier_numero::text from compteur_numerotation where type = 'DECLARATION'")).as("un seul numéro consommé").isEqualTo("1");
        assertThat(compter("select count(*) from declaration where code_numero is not null")).isEqualTo(1);
    }

    @RepeatedTest(6)
    void deux_terminer_simultanes_un_seul_reussit_et_un_seul_audit() throws Exception {
        FactureSql f = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        UUID d = declarationConfirmee(kine, "13", f);
        deposer(kine, d, null).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        int audits = compterAudit(cabinetA.id(), "TRANSITION_DECLARATION");
        ClientHttp a = connecte(KINE_A);
        ClientHttp b = connecte(KINE_A);
        CountDownLatch depart = new CountDownLatch(1);
        var un = asynchrone(depart, () -> cloturer(a, d));
        var deux = asynchrone(depart, () -> cloturer(b, d));
        depart.countDown();
        unSeulGagne(un, deux);
        assertThat(compterAudit(cabinetA.id(), "TRANSITION_DECLARATION")).isEqualTo(audits + 1);
    }

    @RepeatedTest(6)
    void deposer_et_retirer_simultanes_jamais_une_pec_deposee_sans_sa_facture_dans_la_declaration() throws Exception {
        FactureSql f1 = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        FactureSql f2 = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-02"));
        UUID d = declarationConfirmee(kine, "13", f1, f2);
        ClientHttp a = connecte(KINE_A);
        ClientHttp b = connecte(KINE_A);
        CountDownLatch depart = new CountDownLatch(1);
        var depot = asynchrone(depart, () -> deposer(a, d, "2026-12-07"));
        var retrait = asynchrone(depart, () -> retirer(b, d, f1.id()));
        depart.countDown();
        assertThat(code(depot)).isEqualTo(200);
        assertThat(code(retrait)).as("la déclaration confirmée est figée : le retrait est refusé, avant ou après le dépôt").isEqualTo(409);
        assertThat(corps(retrait)).contains("DECLARATION_FIGEE");
        assertThat(liensActifs(d)).isEqualTo(2);
        assertThat(compter("select count(*) from prise_en_charge where statut_cycle = 'DEPOSEE'")).isEqualTo(2);
    }
}
