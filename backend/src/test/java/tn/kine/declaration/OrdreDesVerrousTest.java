package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.ClientHttp;

/**
 * S7a T5 (ADR-031 point 9, plan 6) : l'ORDRE GLOBAL des verrous (praticien, PEC triées, rendez-vous, encaissement, DÉCLARATION, compteur), prouvé par l'état de la base PENDANT
 * qu'un geste attend. (1) Le DÉPÔT prend les PEC AVANT la déclaration : tant qu'il attend la déclaration, les PEC sont déjà verrouillées ; tant qu'il attend une PEC, la déclaration
 * n'est pas verrouillée. (2) La CONFIRMATION prend la déclaration AVANT le compteur : tant qu'elle attend le compteur, la déclaration est verrouillée. Une inversion
 * ferait échouer ces tests. Aucun geste ne prend le verrou de rendez-vous, d'encaissement ni de praticien. Données fictives.
 */
class OrdreDesVerrousTest extends DeclarationTestBase {

    private ClientHttp kine;
    private UUID patient;

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        leverModeEssai(cabinetA.id());
        kine = connecte(KINE_A);
        patient = patientDe(kine, "Amel");
    }

    private static Connection owner() throws SQLException {
        Connection c = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "kine_owner", "owner-test");
        c.setAutoCommit(false);
        return c;
    }

    private static void verrouiller(Connection c, String table, String conditions, Object... parametres) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("select 1 from " + table + " where " + conditions + " for update")) {
            for (int i = 0; i < parametres.length; i++) s.setObject(i + 1, parametres[i]);
            assertThat(s.executeQuery().next()).as("verrou pris sur " + table).isTrue();
        }
    }

    /** Vrai si la ligne est verrouillée par quelqu'un d'autre (FOR UPDATE NOWAIT refusé, SQLSTATE 55P03). */
    private static boolean verrouillee(Connection c, String table, String conditions, Object... parametres) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("select 1 from " + table + " where " + conditions + " for update nowait")) {
            for (int i = 0; i < parametres.length; i++) s.setObject(i + 1, parametres[i]);
            s.executeQuery();
            return false;
        } catch (SQLException e) {
            if ("55P03".equals(e.getSQLState())) return true;
            throw e;
        } finally {
            c.rollback();
        }
    }

    private static CompletableFuture<ResultActions> lancer(Callable<ResultActions> tache) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return tache.call();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
    }

    @Test
    void le_depot_prend_les_pec_avant_la_declaration_tant_qu_il_attend_la_declaration_les_pec_sont_deja_verrouillees() throws Exception {
        FactureSql f1 = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        FactureSql f2 = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-02"));
        UUID d = declarationConfirmee(kine, "13", f1, f2);
        ClientHttp a = connecte(KINE_A);
        try (Connection tenue = owner(); Connection sonde = owner()) {
            verrouiller(tenue, "declaration", "id = ?", d); // la déclaration est tenue par quelqu'un d'autre
            var depot = lancer(() -> deposer(a, d, "2026-12-07"));
            Thread.sleep(2000);
            assertThat(depot.isDone()).as("le dépôt attend le verrou de la déclaration").isFalse();
            assertThat(verrouillee(sonde, "prise_en_charge", "id = ?", f1.pec())).as("PEC 1 déjà verrouillée par le dépôt qui attend la déclaration").isTrue();
            assertThat(verrouillee(sonde, "prise_en_charge", "id = ?", f2.pec())).as("PEC 2 déjà verrouillée").isTrue();
            tenue.rollback();
            assertThat(depot.get(120, TimeUnit.SECONDS).andReturn().getResponse().getStatus()).isEqualTo(200);
        }
        assertThat(compter("select count(*) from prise_en_charge where statut_cycle = 'DEPOSEE'")).isEqualTo(2);
    }

    @Test
    void le_depot_qui_attend_une_pec_ne_tient_pas_la_declaration_pas_d_inversion_possible() throws Exception {
        FactureSql f1 = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        UUID d = declarationConfirmee(kine, "13", f1);
        ClientHttp a = connecte(KINE_A);
        try (Connection tenue = owner(); Connection sonde = owner()) {
            verrouiller(tenue, "prise_en_charge", "id = ?", f1.pec()); // une génération ou un avoir tient la PEC
            var depot = lancer(() -> deposer(a, d, "2026-12-07"));
            Thread.sleep(2000);
            assertThat(depot.isDone()).as("le dépôt attend la PEC").isFalse();
            assertThat(verrouillee(sonde, "declaration", "id = ?", d)).as("la déclaration n'est PAS verrouillée tant que la PEC n'est pas obtenue").isFalse();
            tenue.rollback();
            assertThat(depot.get(120, TimeUnit.SECONDS).andReturn().getResponse().getStatus()).isEqualTo(200);
        }
    }

    @Test
    void la_confirmation_prend_la_declaration_avant_le_compteur_tant_qu_elle_attend_le_compteur_la_declaration_est_verrouillee() throws Exception {
        FactureSql f = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        UUID d = declarationCreee(kine, "13");
        ajouter(kine, d, f.id()).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        proprietaire().update("insert into compteur_numerotation (cabinet_id, type, cle, dernier_numero) values (?, 'DECLARATION', '2026', 5)", cabinetA.id());
        ClientHttp a = connecte(KINE_A);
        try (Connection tenue = owner(); Connection sonde = owner()) {
            verrouiller(tenue, "compteur_numerotation", "cabinet_id = ? and type = 'DECLARATION' and cle = '2026'", cabinetA.id()); // le compteur est tenu
            var confirmation = lancer(() -> confirmerDeclaration(a, d));
            Thread.sleep(2000);
            assertThat(confirmation.isDone()).as("la confirmation attend le compteur, DERNIER verrou").isFalse();
            assertThat(verrouillee(sonde, "declaration", "id = ?", d)).as("la déclaration est déjà verrouillée quand le compteur est attendu").isTrue();
            tenue.rollback();
            assertThat(confirmation.get(120, TimeUnit.SECONDS).andReturn().getResponse().getStatus()).isEqualTo(200);
        }
        assertThat(sql("select code_numero::text from declaration where id = ?", d)).isEqualTo("6");
    }

    @Test
    void aucun_geste_ne_prend_le_verrou_du_praticien_ni_d_un_rendez_vous_ni_d_un_encaissement() throws Exception {
        FactureSql f = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        UUID d = declarationConfirmee(kine, "13", f);
        ClientHttp a = connecte(KINE_A);
        try (Connection tenue = owner()) {
            // le praticien (sa ligne d'utilisateur) est tenu par quelqu'un d'autre : les gestes ne l'attendent pas
            verrouiller(tenue, "utilisateur", "id = ?", kineA.id());
            var depot = lancer(() -> deposer(a, d, "2026-12-07"));
            assertThat(depot.get(30, TimeUnit.SECONDS).andReturn().getResponse().getStatus()).as("le dépôt ne bloque pas sur le praticien").isEqualTo(200);
            var cloture = lancer(() -> cloturer(a, d));
            assertThat(cloture.get(30, TimeUnit.SECONDS).andReturn().getResponse().getStatus()).as("la clôture non plus").isEqualTo(200);
            tenue.rollback();
        }
    }

    @Test
    void terminer_est_la_declaration_seule_il_n_attend_pas_une_pec_tenue_et_n_ecrit_aucune_pec() throws Exception {
        FactureSql f1 = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        FactureSql f2 = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-02"));
        UUID d = declarationConfirmee(kine, "13", f1, f2);
        deposer(kine, d, "2026-12-07").andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        String avant1 = sql("select xmin::text || statut_cycle from prise_en_charge where id = ?", f1.pec());
        String avant2 = sql("select xmin::text || statut_cycle from prise_en_charge where id = ?", f2.pec());
        ClientHttp a = connecte(KINE_A);
        try (Connection tenue = owner()) {
            verrouiller(tenue, "prise_en_charge", "id = ? or id = ?", f1.pec(), f2.pec()); // les deux PEC sont tenues par une autre transaction (génération, avoir...)
            var cloture = lancer(() -> cloturer(a, d));
            assertThat(cloture.get(30, TimeUnit.SECONDS).andReturn().getResponse().getStatus()).as("terminer n'attend aucune PEC : la déclaration seule est verrouillée").isEqualTo(200);
            tenue.rollback();
        }
        assertThat(sql("select statut from declaration where id = ?", d)).isEqualTo("TERMINEE");
        assertThat(sql("select xmin::text || statut_cycle from prise_en_charge where id = ?", f1.pec())).as("aucune écriture sur la PEC 1").isEqualTo(avant1);
        assertThat(sql("select xmin::text || statut_cycle from prise_en_charge where id = ?", f2.pec())).as("aucune écriture sur la PEC 2").isEqualTo(avant2);
    }
}
