package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.ClientHttp;

/**
 * S6b T3 (critère S6b-3, ADR-016) : la suite de numéros reste continue quand des factures CNAM, des factures de séance (et, en T5, des avoirs) sont émises en
 * parallèle ; deux générations simultanées sur la même PEC donnent une facture et un numéro ; la seconde allocation attend la première transaction (validée ou
 * annulée) et reçoit le numéro suivant ou le numéro libéré. Les attentes sont observées dans pg_locks, jamais supposées par une pause.
 */
class FacturePecNumerotationTest extends FacturePecTestBase {

    private final JdbcTemplate supervision = new JdbcTemplate(
            new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword()));

    private ClientHttp kine;

    @BeforeEach
    void connecterKine() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kine = connecte(KINE_A);
    }

    private static <T> CompletableFuture<T> asynchrone(java.util.concurrent.Callable<T> tache) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return tache.call();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private List<Integer> codes(List<CompletableFuture<ResultActions>> envois) throws Exception {
        List<Integer> codes = new ArrayList<>();
        for (CompletableFuture<ResultActions> f : envois) codes.add(f.get(120, TimeUnit.SECONDS).andReturn().getResponse().getStatus());
        return codes;
    }

    private Dossier dossierSemaine(String prenom, int semaine) throws Exception {
        return dossier(kine, prenom, 10, true, 3, 3, LocalDate.parse("2027-01-04").plusWeeks(semaine).toString());
    }

    @Test
    void s6b3_vingt_threads_melant_factures_pec_et_factures_de_seance_donnent_une_suite_continue_1_a_20() throws Exception {
        List<Dossier> dossiers = new ArrayList<>();
        for (int i = 0; i < 10; i++) dossiers.add(dossierSemaine("Patient" + i, i));
        List<UUID> encaissements = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            encaissements.add(encaissementHorsCnam(kine, "Seance" + i, "2027-09-" + String.format("%02d", 1 + i), "09:00", 11_500));
        }
        List<ClientHttp> clients = new ArrayList<>();
        for (int i = 0; i < 20; i++) clients.add(connecte(KINE_A));

        CountDownLatch depart = new CountDownLatch(1);
        List<CompletableFuture<ResultActions>> envois = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            ClientHttp c = clients.get(i);
            UUID pec = dossiers.get(i).pec();
            envois.add(asynchrone(() -> {
                depart.await();
                return generer(c, pec, 3, 34_500L);
            }));
        }
        for (int i = 0; i < 10; i++) {
            ClientHttp c = clients.get(10 + i);
            UUID enc = encaissements.get(i);
            envois.add(asynchrone(() -> {
                depart.await();
                return emettreFacture(c, enc);
            }));
        }
        depart.countDown();
        assertThat(codes(envois)).containsOnly(201);
        assertThat(compter("select count(*) from facture")).isEqualTo(20);
        assertContinuite(cabinetA.id(), true, 2026);
        assertThat(proprietaire().queryForObject("select dernier_numero from compteur_numerotation where type = 'FACTURE_ESSAI'", Integer.class)).isEqualTo(20);
        assertThat(compter("select count(*) from facture where pec_id is not null")).isEqualTo(10);
        assertThat(ecartsDeCoherence()).isEmpty();
    }

    @Test
    void deux_generations_simultanees_sur_la_meme_pec_un_201_un_200_une_facture_un_seul_numero() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 10, 10);
        ClientHttp autre = connecte(KINE_A);
        CountDownLatch depart = new CountDownLatch(1);
        List<CompletableFuture<ResultActions>> envois = new ArrayList<>();
        for (ClientHttp c : List.of(kine, autre)) {
            envois.add(asynchrone(() -> {
                depart.await();
                return generer(c, d.pec(), 10, 115_000L);
            }));
        }
        depart.countDown();
        assertThat(codes(envois)).containsExactlyInAnyOrder(200, 201);
        assertThat(compter("select count(*) from facture")).isEqualTo(1);
        assertThat(compter("select count(*) from facture_seance")).isEqualTo(10);
        assertThat(compter("select dernier_numero from compteur_numerotation")).isEqualTo(1);
        assertContinuite(cabinetA.id(), true, 2026);
    }

    private Connection connexionProprietaire() throws SQLException {
        Connection c = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "kine_owner", "owner-test");
        c.setAutoCommit(false);
        return c;
    }

    private int enAttenteDeVerrou() {
        Integer n = supervision.queryForObject("select count(*) from pg_locks where not granted", Integer.class);
        return n == null ? 0 : n;
    }

    /** Test Q : une transaction concurrente tient la ligne du compteur ; la génération attend, puis reçoit le numéro suivant (validation) ou le numéro libéré (annulation). */
    @ParameterizedTest(name = "la transaction concurrente valide = {0}")
    @ValueSource(booleans = {true, false})
    void la_generation_attend_la_transaction_qui_tient_le_compteur_et_recoit_le_numero_suivant_ou_le_numero_libere(boolean valide) throws Exception {
        Dossier premiere = dossierSemaine("Amel", 0);
        generer(kine, premiere.pec(), 3, 34_500L).andExpect(status().isCreated()).andExpect(jsonPath("$.numero").value(1));
        Dossier seconde = dossierSemaine("Hela", 1);

        try (Connection proprietaire = connexionProprietaire()) {
            try (PreparedStatement ps = proprietaire.prepareStatement("update compteur_numerotation set dernier_numero = dernier_numero + 1 where type = 'FACTURE_ESSAI'")) {
                assertThat(ps.executeUpdate()).isEqualTo(1); // la première transaction a alloué le numéro 2 et n'a pas encore terminé
            }
            CompletableFuture<ResultActions> requete = asynchrone(() -> generer(kine, seconde.pec(), 3, 34_500L));
            long limite = System.currentTimeMillis() + 20_000;
            while (enAttenteDeVerrou() == 0) {
                assertThat(requete.isDone()).as("la génération doit attendre le compteur").isFalse();
                assertThat(System.currentTimeMillis()).as("aucune attente de verrou observée").isLessThan(limite);
                Thread.sleep(25);
            }
            assertThat(requete.isDone()).isFalse();
            if (valide) proprietaire.commit(); else proprietaire.rollback();
            requete.get(30, TimeUnit.SECONDS).andExpect(status().isCreated()).andExpect(jsonPath("$.numero").value(valide ? 3 : 2));
        }
        assertThat(compter("select dernier_numero from compteur_numerotation where type = 'FACTURE_ESSAI'")).isEqualTo(valide ? 3 : 2);
    }
}
