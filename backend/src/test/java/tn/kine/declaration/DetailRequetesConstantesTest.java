package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManagerFactory;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tn.kine.support.ClientHttp;

/**
 * S7a T3 (plan 11.1, risque R8) : la lecture du détail d'une déclaration et la liste font un nombre CONSTANT de requêtes SQL quel que soit le nombre de factures (pas de N+1) :
 * le détail d'une déclaration à 2 factures et celui d'une à 40 factures émettent exactement autant d'ordres SQL, la liste de même. Mesuré par les statistiques d'Hibernate.
 */
class DetailRequetesConstantesTest extends DeclarationTestBase {

    @Autowired EntityManagerFactory emf;

    private ClientHttp kine;
    private UUID patient;

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kine = connecte(KINE_A);
        patient = patientDe(kine, "Amel");
    }

    private long requetes(Runnable action) {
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

    private UUID declarationAvec(int n) throws Exception {
        UUID d = declarationCreee(kine, "13");
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < n; i++) ids.add(factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01")).id());
        for (int i = 0; i < n; i += 50) ajouter(kine, d, ids.subList(i, Math.min(n, i + 50))).andExpect(status().isOk());
        return d;
    }

    private void lireDetail(UUID d) {
        try {
            detail(kine, d).andExpect(status().isOk());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void le_detail_emet_le_meme_nombre_de_requetes_pour_2_et_pour_40_factures() throws Exception {
        UUID petite = declarationAvec(2);
        UUID grande = declarationAvec(40);
        lireDetail(petite); // échauffement (caches de statements, première résolution)
        long pour2 = requetes(() -> lireDetail(petite));
        long pour40 = requetes(() -> lireDetail(grande));
        assertThat(pour2).isGreaterThan(0);
        assertThat(pour40).as("le détail ne dépend pas du nombre de factures").isEqualTo(pour2);
    }

    @Test
    void la_liste_emet_le_meme_nombre_de_requetes_pour_1_et_pour_5_declarations_de_40_factures() throws Exception {
        UUID premiere = declarationAvec(40);
        requetes(() -> {
            try {
                kine.get(DECLARATIONS).andExpect(status().isOk());
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        long pourUne = requetes(() -> {
            try {
                kine.get(DECLARATIONS).andExpect(status().isOk());
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        for (int i = 0; i < 3; i++) declarationAvec(40);
        long pourQuatre = requetes(() -> {
            try {
                kine.get(DECLARATIONS).andExpect(status().isOk());
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        assertThat(premiere).isNotNull();
        assertThat(pourQuatre).as("la liste ne dépend ni du nombre de déclarations ni de celui de leurs factures").isEqualTo(pourUne);
    }
}
