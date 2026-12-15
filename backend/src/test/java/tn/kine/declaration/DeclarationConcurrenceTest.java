package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.ClientHttp;

/**
 * S7a T3 (L1.5, ADR-031 point 9, plan 6) : courses sur l'ajout. Le verrou de la PEC est LE point de sérialisation (ordre global : praticien, PEC triées, rendez-vous,
 * encaissement, déclaration, compteur) : de deux ajouts simultanés de la même facture un seul réussit et il n'existe qu'un lien actif ; un ajout et l'avoir de la même facture
 * se sérialisent (l'un gagne, l'autre voit l'état validé) ; deux ajouts croisés ne s'interbloquent pas ; l'ajout prend la PEC AVANT la déclaration. Toutes les requêtes se
 * terminent. Données fictives.
 */
class DeclarationConcurrenceTest extends DeclarationTestBase {

    private ClientHttp kine;
    private UUID patient;

    @BeforeEach
    void connecterKine() throws Exception {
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

    @RepeatedTest(5)
    void deux_ajouts_simultanes_de_la_meme_facture_a_deux_declarations_un_seul_reussit_et_un_seul_lien_actif() throws Exception {
        FactureSql f = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        UUID d1 = declarationCreee(kine, "13");
        UUID d2 = declarationCreee(kine, "13");
        ClientHttp a = connecte(KINE_A);
        ClientHttp b = connecte(KINE_A);
        CountDownLatch depart = new CountDownLatch(1);
        var ajoutD1 = asynchrone(depart, () -> ajouter(a, d1, f.id()));
        var ajoutD2 = asynchrone(depart, () -> ajouter(b, d2, f.id()));
        depart.countDown();
        int c1 = code(ajoutD1);
        int c2 = code(ajoutD2);
        assertThat(java.util.List.of(c1, c2)).as("un seul gagne").containsExactlyInAnyOrder(200, 409);
        assertThat(corps(c1 == 409 ? ajoutD1 : ajoutD2)).contains("FACTURE_DEJA_DECLAREE");
        assertThat(compter("select count(*) from declaration_facture where facture_id = ? and not retiree", f.id())).isEqualTo(1);
        assertThat(compter("select count(*) from declaration_facture")).isEqualTo(1);
    }

    @RepeatedTest(5)
    void un_ajout_et_l_avoir_de_la_meme_facture_se_serialisent_l_un_gagne_l_autre_voit_l_etat_valide() throws Exception {
        Dossier d = dossier(kine, "Hela", 10, true, 10, 10);
        UUID facture = facturePecGeneree(kine, d.pec());
        UUID declaration = declarationCreee(kine, "13");
        ClientHttp a = connecte(KINE_A);
        ClientHttp b = connecte(KINE_A);
        CountDownLatch depart = new CountDownLatch(1);
        var ajout = asynchrone(depart, () -> ajouter(a, declaration, facture));
        var avoir = asynchrone(depart, () -> avoirPec(b, facture, "AUTRE"));
        depart.countDown();
        int codeAjout = code(ajout);
        int codeAvoir = code(avoir);
        if (codeAjout == 200) {
            assertThat(codeAvoir).as("l'ajout a gagné : l'avoir est refusé").isEqualTo(409);
            assertThat(corps(avoir)).contains("FACTURE_DECLAREE");
            assertThat(sql("select statut from facture where id = ?", facture)).isEqualTo("EMISE");
            assertThat(liensActifs(declaration)).isEqualTo(1);
            assertThat(compter("select count(*) from facture where type = 'AVOIR'")).isZero();
        } else {
            assertThat(codeAvoir).as("l'avoir a gagné : l'ajout voit la facture annulée").isEqualTo(201);
            assertThat(codeAjout).isEqualTo(409);
            assertThat(corps(ajout)).contains("FACTURE_NON_DECLARABLE").contains("ANNULEE");
            assertThat(sql("select statut from facture where id = ?", facture)).isEqualTo("ANNULEE");
            assertThat(liensActifs(declaration)).isZero();
            assertThat(compter("select count(*) from facture where type = 'AVOIR'")).isEqualTo(1);
        }
        // jamais une facture annulée dans une déclaration active
        assertThat(compter("select count(*) from declaration_facture l join facture f on f.id = l.facture_id where not l.retiree and f.statut = 'ANNULEE'")).isZero();
    }

    @RepeatedTest(3)
    void deux_ajouts_croises_de_deux_factures_dans_deux_ordres_ne_s_interbloquent_pas() throws Exception {
        FactureSql fa = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        FactureSql fb = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-02"));
        UUID d1 = declarationCreee(kine, "13");
        UUID d2 = declarationCreee(kine, "13");
        ClientHttp a = connecte(KINE_A);
        ClientHttp b = connecte(KINE_A);
        CountDownLatch depart = new CountDownLatch(1);
        var ab = asynchrone(depart, () -> ajouter(a, d1, fa.id(), fb.id()));
        var ba = asynchrone(depart, () -> ajouter(b, d2, fb.id(), fa.id()));
        depart.countDown();
        assertThat(java.util.List.of(code(ab), code(ba))).as("toutes les requêtes se terminent : un seul lot passe, l'autre est refusé en entier").containsExactlyInAnyOrder(200, 409);
        assertThat(compter("select count(*) from declaration_facture where not retiree")).isEqualTo(2);
        assertThat(compter("select count(distinct declaration_id) from declaration_facture where not retiree")).isEqualTo(1);
    }

    @RepeatedTest(3)
    void un_ajout_et_un_retrait_dans_la_meme_declaration_reussissent_tous_les_deux() throws Exception {
        FactureSql deja = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        FactureSql nouvelle = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-02"));
        UUID d = declarationCreee(kine, "13");
        ajouter(kine, d, deja.id()).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        ClientHttp a = connecte(KINE_A);
        ClientHttp b = connecte(KINE_A);
        CountDownLatch depart = new CountDownLatch(1);
        var ajout = asynchrone(depart, () -> ajouter(a, d, nouvelle.id()));
        var retrait = asynchrone(depart, () -> retirer(b, d, deja.id()));
        depart.countDown();
        assertThat(code(ajout)).isEqualTo(200);
        assertThat(code(retrait)).isEqualTo(200);
        assertThat(liensActifs(d)).isEqualTo(1);
        assertThat(sommeTtcSql(d)).isEqualTo(115_000);
    }

    @Test
    void l_ajout_prend_le_verrou_de_la_pec_avant_celui_de_la_declaration_ordre_global_des_verrous() throws Exception {
        FactureSql f = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        UUID d = declarationCreee(kine, "13");
        try (Connection tenue = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "kine_owner", "owner-test");
             Connection autre = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "kine_owner", "owner-test")) {
            tenue.setAutoCommit(false);
            autre.setAutoCommit(false);
            // une transaction EN COURS tient la PEC (comme le ferait un avoir ou une génération)
            try (PreparedStatement s = tenue.prepareStatement("select id from prise_en_charge where id = ? for update")) {
                s.setObject(1, f.pec());
                s.executeQuery();
            }
            ClientHttp a = connecte(KINE_A);
            CountDownLatch depart = new CountDownLatch(1);
            var ajout = asynchrone(depart, () -> ajouter(a, d, f.id()));
            depart.countDown();
            Thread.sleep(1500);
            assertThat(ajout.isDone()).as("l'ajout attend la PEC").isFalse();
            // l'ajout, bloqué sur la PEC, ne tient PAS la déclaration : prendre son verrou sans attendre réussit (la déclaration vient APRÈS la PEC dans l'ordre global)
            try (PreparedStatement s = autre.prepareStatement("select id from declaration where id = ? for update nowait")) {
                s.setObject(1, d);
                assertThat(s.executeQuery().next()).as("la déclaration n'est pas verrouillée par l'ajout en attente de la PEC").isTrue();
            }
            autre.rollback();
            tenue.rollback(); // la PEC est relâchée
            assertThat(code(ajout)).isEqualTo(200);
        }
        assertThat(liensActifs(d)).isEqualTo(1);
    }

    @Test
    void la_declaration_ne_retient_jamais_une_pec_en_sens_inverse() throws Exception {
        FactureSql f = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        UUID d = declarationCreee(kine, "13");
        ajouter(kine, d, f.id()).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        try (Connection tenue = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "kine_owner", "owner-test");
             Connection autre = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "kine_owner", "owner-test")) {
            tenue.setAutoCommit(false);
            autre.setAutoCommit(false);
            try (PreparedStatement s = tenue.prepareStatement("select id from declaration where id = ? for update")) {
                s.setObject(1, d);
                s.executeQuery();
            }
            try (PreparedStatement s = autre.prepareStatement("select id from prise_en_charge where id = ? for update nowait")) {
                s.setObject(1, f.pec());
                assertThat(s.executeQuery().next()).as("tenir la déclaration ne retient pas la PEC liée").isTrue();
            }
            autre.rollback();
            tenue.rollback();
        }
    }

    /** Sessions bloquées par un verrou de ligne dont la requête en cours est un SELECT ... FOR [NO KEY] UPDATE sur la table declaration (lu par le superutilisateur du conteneur). */
    private static int sessionsEnAttenteSurLectureVerrouillanteDeDeclaration() throws Exception {
        try (Connection c = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
             PreparedStatement s = c.prepareStatement("select count(*) from pg_stat_activity where wait_event_type = 'Lock' and query ~* '^\\s*select' and query ~* 'from declaration ' and query ~* 'for (no key )?update'")) {
            var r = s.executeQuery();
            r.next();
            return r.getInt(1);
        }
    }

    /** Tient {@code select ... from declaration where id = ? for update} (connexion owner), lance l'opération, vérifie qu'elle ATTEND, relâche, vérifie qu'elle aboutit (200). Tue le retrait de {@code @Lock(PESSIMISTIC_WRITE)}. */
    private void attendLeVerrouDeLaDeclaration(UUID d, java.util.function.Function<ClientHttp, java.util.concurrent.Callable<ResultActions>> operation) throws Exception {
        try (Connection tenue = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "kine_owner", "owner-test")) {
            tenue.setAutoCommit(false);
            try (PreparedStatement s = tenue.prepareStatement("select id from declaration where id = ? for update")) {
                s.setObject(1, d);
                assertThat(s.executeQuery().next()).isTrue();
            }
            ClientHttp a = connecte(KINE_A);
            CountDownLatch depart = new CountDownLatch(1);
            var tache = asynchrone(depart, operation.apply(a));
            depart.countDown();
            Thread.sleep(1500);
            assertThat(tache.isDone()).as("l'opération attend le verrou de la déclaration (SELECT ... FOR UPDATE)").isFalse();
            // ... et elle attend sur la LECTURE verrouillante, pas plus tard sur un UPDATE (une lecture sans verrou suivie d'un UPDATE attendrait aussi, mais après avoir lu un état périmé)
            assertThat(sessionsEnAttenteSurLectureVerrouillanteDeDeclaration()).as("une session attend sur SELECT ... FOR UPDATE de la déclaration").isGreaterThanOrEqualTo(1);
            tenue.rollback();
            assertThat(code(tache)).as("une fois le verrou relâché, l'opération aboutit").isEqualTo(200);
        }
    }

    @Test
    void un_ajout_attend_le_verrou_de_la_declaration_puis_aboutit() throws Exception {
        FactureSql f = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        UUID d = declarationCreee(kine, "13");
        attendLeVerrouDeLaDeclaration(d, a -> () -> ajouter(a, d, f.id()));
        assertThat(liensActifs(d)).isEqualTo(1);
    }

    @Test
    void un_retrait_attend_le_verrou_de_la_declaration_puis_aboutit() throws Exception {
        FactureSql f = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        UUID d = declarationCreee(kine, "13");
        ajouter(kine, d, f.id()).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        attendLeVerrouDeLaDeclaration(d, a -> () -> retirer(a, d, f.id()));
        assertThat(liensActifs(d)).isZero();
    }

    @Test
    void un_changement_de_bureau_attend_le_verrou_de_la_declaration_puis_aboutit() throws Exception {
        UUID d = declarationCreee(kine, "13");
        attendLeVerrouDeLaDeclaration(d, a -> () -> changerBureau(a, d, "99"));
        assertThat(sql("select bureau_cnam from declaration where id = ?", d).strip()).isEqualTo("99");
    }

    @Test
    void un_depot_attend_le_verrou_de_la_declaration_puis_aboutit() throws Exception {
        FactureSql f = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        UUID d = declarationConfirmee(kine, "13", f);
        attendLeVerrouDeLaDeclaration(d, a -> () -> deposer(a, d, "2026-12-07")); // tue LK-3 : lecture de la déclaration sans FOR UPDATE dans deposer
        assertThat(sql("select statut from declaration where id = ?", d)).isEqualTo("DEPOSEE");
    }

    @Test
    void une_confirmation_attend_le_verrou_de_la_declaration_puis_aboutit() throws Exception {
        FactureSql f = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        UUID d = declarationCreee(kine, "13");
        ajouter(kine, d, f.id()).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        attendLeVerrouDeLaDeclaration(d, a -> () -> confirmerDeclaration(a, d));
        assertThat(sql("select statut from declaration where id = ?", d)).isEqualTo("CONFIRMEE");
    }

    @Test
    void une_cloture_attend_le_verrou_de_la_declaration_puis_aboutit() throws Exception {
        FactureSql f = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        UUID d = declarationConfirmee(kine, "13", f);
        deposer(kine, d, "2026-12-07").andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        attendLeVerrouDeLaDeclaration(d, a -> () -> cloturer(a, d));
        assertThat(sql("select statut from declaration where id = ?", d)).isEqualTo("TERMINEE");
    }
}
