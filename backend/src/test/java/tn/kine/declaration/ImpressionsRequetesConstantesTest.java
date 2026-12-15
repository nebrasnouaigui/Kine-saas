package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManagerFactory;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.ClientHttp;

/**
 * S7a T6 (plan 11.1, risque R8, D-166) : les impressions en lot font un nombre CONSTANT de LECTURES quel que soit le nombre de factures (1, 20 ou 200, une facture par patient et par PEC) :
 * pas de N+1. Mesure : les statements préparés par Hibernate pendant l'appel. L'audit exigé par le contrat écrit UNE ligne par facture (ou par PEC) : ce sont les SEULS statements qui
 * croissent avec N, exactement un par élément ; le test retranche donc N et exige le MÊME nombre pour 1, 20 et 200. Limite connue (D-166) : le compteur ne voit que les statements
 * d'Hibernate (pas les requêtes JdbcTemplate ni Spring Session), suffisant ici (aucune n'est émise par une lecture). Données fictives.
 */
class ImpressionsRequetesConstantesTest extends DeclarationTestBase {

    @Autowired EntityManagerFactory emf;

    private ClientHttp kine;

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        leverModeEssai(cabinetA.id());
        kine = connecte(KINE_A);
    }

    private long statements(Runnable action) {
        Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        try {
            stats.clear();
            action.run();
            return stats.getPrepareStatementCount();
        } finally {
            stats.setStatisticsEnabled(false);
        }
    }

    /** Une déclaration confirmée de {@code n} factures, une par patient et par PEC. */
    private UUID declarationDe(int n) throws Exception {
        UUID d = declarationCreee(kine, "13");
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            UUID patient = patientDe(kine, "P");
            ids.add(factureReelle(cabinetA.id(), kineA.id(), patient, "P", "13", LocalDate.parse("2026-12-01")).id());
        }
        for (int i = 0; i < n; i += 50) ajouter(kine, d, ids.subList(i, Math.min(n, i + 50))).andExpect(status().isOk());
        confirmerDeclaration(kine, d).andExpect(status().isOk());
        return d;
    }

    private void lireEtCompter(Function<UUID, ResultActions> appel, UUID d, int attendu, String liste) {
        try {
            appel.apply(d).andExpect(status().isOk()).andExpect(jsonPath("$." + liste + ".length()").value(attendu));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private void verifier(String liste, java.util.function.BiFunction<ClientHttp, UUID, ResultActions> route) throws Exception {
        UUID un = declarationDe(1);
        UUID vingt = declarationDe(20);
        UUID deuxCents = declarationDe(200);
        Function<UUID, ResultActions> appel = d -> {
            try {
                return route.apply(kine, d);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        };
        lireEtCompter(appel, un, 1, liste); // échauffement (caches de statements, première résolution)
        long pourUn = statements(() -> lireEtCompter(appel, un, 1, liste));
        long pourVingt = statements(() -> lireEtCompter(appel, vingt, 20, liste));
        long pourDeuxCents = statements(() -> lireEtCompter(appel, deuxCents, 200, liste));
        assertThat(pourUn).isGreaterThan(0);
        assertThat(pourVingt - 20).as("lectures pour 20 éléments = lectures pour 1 (l'audit ajoute exactement un statement par élément)").isEqualTo(pourUn - 1);
        assertThat(pourDeuxCents - 200).as("lectures pour 200 éléments = lectures pour 1").isEqualTo(pourUn - 1);
    }

    @Test
    void les_factures_imprimables_emettent_le_meme_nombre_de_lectures_pour_1_20_et_200_factures() throws Exception {
        verifier("factures", (c, d) -> {
            try {
                return facturesImprimables(c, d);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
    }

    @Test
    void les_memoires_de_seances_emettent_le_meme_nombre_de_lectures_pour_1_20_et_200_pec() throws Exception {
        verifier("memoires", (c, d) -> {
            try {
                return memoiresSeances(c, d);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
    }
}
