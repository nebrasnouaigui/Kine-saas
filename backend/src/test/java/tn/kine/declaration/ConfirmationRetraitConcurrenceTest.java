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
 * S7a T4 (plan 11.1, ADR-031 point 9) : confirmation et retrait SIMULTANÉS d'une facture du même brouillon. Les deux prennent le verrou de la déclaration : le second voit
 * l'état validé par le premier. Résultats permis, et seulement eux : (a) le retrait gagne (200), puis la confirmation porte UNE facture ; (b) la confirmation gagne (200), puis le
 * retrait est refusé (409 DECLARATION_FIGEE) et les DEUX liens restent actifs. JAMAIS une déclaration confirmée avec un lien retiré après sa confirmation. Répété.
 */
class ConfirmationRetraitConcurrenceTest extends DeclarationTestBase {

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

    @RepeatedTest(8)
    void jamais_une_declaration_confirmee_avec_un_lien_retire_apres_sa_confirmation() throws Exception {
        FactureSql f1 = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        FactureSql f2 = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-02"));
        UUID d = declarationCreee(kine, "13");
        ajouter(kine, d, f1.id(), f2.id()).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        ClientHttp a = connecte(KINE_A);
        ClientHttp b = connecte(KINE_A);
        CountDownLatch depart = new CountDownLatch(1);
        var confirmation = asynchrone(depart, () -> confirmerDeclaration(a, d));
        var retrait = asynchrone(depart, () -> retirer(b, d, f1.id()));
        depart.countDown();
        int cConfirmation = code(confirmation);
        int cRetrait = code(retrait);
        assertThat(cConfirmation).as("la confirmation réussit toujours (il reste au moins une facture)").isEqualTo(200);
        assertThat(sql("select statut from declaration where id = ?", d)).isEqualTo("CONFIRMEE");
        assertThat(compter("select count(*) from declaration_facture l join declaration x on x.id = l.declaration_id where l.declaration_id = ? and l.retiree"
                + " and l.retiree_le > x.confirmee_le", d)).as("aucun lien retiré APRÈS la confirmation").isZero();
        if (cRetrait == 200) {
            assertThat(liensActifs(d)).as("le retrait a précédé la confirmation").isEqualTo(1);
        } else {
            assertThat(cRetrait).isEqualTo(409);
            assertThat(retrait.get().andReturn().getResponse().getContentAsString()).contains("DECLARATION_FIGEE");
            assertThat(liensActifs(d)).as("la confirmation a précédé le retrait refusé").isEqualTo(2);
        }
        assertThat(sommeTtcSql(d)).isEqualTo(liensActifs(d) * 115_000L);
        assertThat(List.of(cConfirmation, cRetrait)).doesNotContain(500);
        assertThat(compter("select count(*) from compteur_numerotation where type = 'DECLARATION'")).isEqualTo(1);
        assertThat(sql("select dernier_numero from compteur_numerotation where type = 'DECLARATION'")).isEqualTo("1");
    }
}
