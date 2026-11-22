package tn.kine.commun.numerotation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.support.AbstractApiTest;

/**
 * ADR-016 (amendé) : numérotation SANS TROU par cabinet, type et clé. La preuve de l'absence de trou est une course déterministe : une transaction
 * alloue puis tient son numéro, une seconde demande le même compteur et ATTEND (verrou observé dans pg_locks), la première annule : la seconde
 * reçoit le numéro libéré. Aucune pause arbitraire n'est un critère de réussite.
 */
class NumerotationTest extends AbstractApiTest {

    @Autowired Numerotation numerotation;
    @Autowired PlatformTransactionManager gestionnaire;

    private ExecutorService pool;

    @BeforeEach
    void preparerPool() {
        pool = Executors.newFixedThreadPool(24);
    }

    @AfterEach
    void arreterPool() {
        pool.shutdownNow();
    }

    private TransactionTemplate transaction() {
        return new TransactionTemplate(gestionnaire);
    }

    private int allouer(UUID cabinet, TypeNumero type, String cle) {
        return TenantContext.executerPour(cabinet, () -> transaction().execute(s -> numerotation.allouer(cabinet, type, cle)));
    }

    private void attendreUneAttenteDeVerrou() throws InterruptedException {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (System.nanoTime() < limite) {
            Integer attentes = proprietaire().queryForObject("select count(*) from pg_locks where not granted", Integer.class);
            if (attentes != null && attentes > 0) return;
            Thread.sleep(20);
        }
        throw new AssertionError("aucune attente de verrou observée : la seconde allocation n'est pas sérialisée");
    }

    @Test
    void vingt_threads_obtiennent_les_numeros_1_a_20_sans_trou_ni_doublon() throws Exception {
        CountDownLatch depart = new CountDownLatch(1);
        List<Future<Integer>> futurs = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            futurs.add(pool.submit(() -> {
                depart.await();
                return allouer(cabinetA.id(), TypeNumero.FACTURE_ESSAI, "2026");
            }));
        }
        depart.countDown();
        List<Integer> obtenus = new ArrayList<>();
        for (Future<Integer> f : futurs) obtenus.add(f.get(60, TimeUnit.SECONDS));
        assertThat(obtenus).containsExactlyInAnyOrder(java.util.stream.IntStream.rangeClosed(1, 20).boxed().toArray(Integer[]::new));
        assertThat(proprietaire().queryForObject("select dernier_numero from compteur_numerotation where cabinet_id = ? and type = 'FACTURE_ESSAI' and cle = '2026'",
                Integer.class, cabinetA.id())).isEqualTo(20);
    }

    @Test
    void un_echec_apres_l_allocation_annule_l_increment_et_le_numero_est_reutilise() {
        assertThat(allouer(cabinetA.id(), TypeNumero.FACTURE_ESSAI, "2026")).isEqualTo(1);
        Integer perdu = TenantContext.executerPour(cabinetA.id(), () -> transaction().execute(s -> {
            int n = numerotation.allouer(cabinetA.id(), TypeNumero.FACTURE_ESSAI, "2026");
            s.setRollbackOnly(); // l'insertion du document échoue : la transaction entière est annulée
            return n;
        }));
        assertThat(perdu).isEqualTo(2);
        assertThat(allouer(cabinetA.id(), TypeNumero.FACTURE_ESSAI, "2026")).isEqualTo(2); // même numéro : aucun trou
    }

    @ParameterizedTest(name = "compteur deja cree = {0}")
    @ValueSource(booleans = {false, true})
    void course_deterministe_la_seconde_allocation_attend_puis_recoit_le_numero_libere_par_l_annulation(boolean compteurDejaCree) throws Exception {
        if (compteurDejaCree) allouer(cabinetA.id(), TypeNumero.FACTURE, "2026");
        int attendu = compteurDejaCree ? 2 : 1;
        CountDownLatch aAlloue = new CountDownLatch(1);
        CountDownLatch aLibere = new CountDownLatch(1);
        Future<Integer> a = pool.submit(() -> TenantContext.executerPour(cabinetA.id(), () -> transaction().execute(s -> {
            int n = numerotation.allouer(cabinetA.id(), TypeNumero.FACTURE, "2026");
            aAlloue.countDown();
            try {
                aLibere.await(30, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            s.setRollbackOnly();
            return n;
        })));
        assertThat(aAlloue.await(30, TimeUnit.SECONDS)).isTrue();
        Future<Integer> b = pool.submit(() -> allouer(cabinetA.id(), TypeNumero.FACTURE, "2026"));
        attendreUneAttenteDeVerrou();
        assertThat(b.isDone()).as("B doit attendre le verrou de A").isFalse();
        aLibere.countDown();
        assertThat(a.get(30, TimeUnit.SECONDS)).isEqualTo(attendu);
        assertThat(b.get(30, TimeUnit.SECONDS)).as("le numéro de A, annulé, est donné à B").isEqualTo(attendu);
        assertThat(allouer(cabinetA.id(), TypeNumero.FACTURE, "2026")).isEqualTo(attendu + 1);
    }

    @ParameterizedTest(name = "compteur deja cree = {0}")
    @ValueSource(booleans = {false, true})
    void course_deterministe_la_seconde_allocation_attend_puis_recoit_le_numero_suivant_quand_la_premiere_transaction_valide(boolean compteurDejaCree)
            throws Exception {
        if (compteurDejaCree) allouer(cabinetA.id(), TypeNumero.FACTURE, "2026");
        int attendu = compteurDejaCree ? 2 : 1;
        CountDownLatch aAlloue = new CountDownLatch(1);
        CountDownLatch aValide = new CountDownLatch(1);
        Future<Integer> a = pool.submit(() -> TenantContext.executerPour(cabinetA.id(), () -> transaction().execute(s -> {
            int n = numerotation.allouer(cabinetA.id(), TypeNumero.FACTURE, "2026");
            aAlloue.countDown();
            try {
                aValide.await(30, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return n; // la transaction VALIDE : le numéro est consommé
        })));
        assertThat(aAlloue.await(30, TimeUnit.SECONDS)).isTrue();
        Future<Integer> b = pool.submit(() -> allouer(cabinetA.id(), TypeNumero.FACTURE, "2026"));
        attendreUneAttenteDeVerrou();
        assertThat(b.isDone()).as("B doit attendre le verrou de A").isFalse();
        aValide.countDown();
        assertThat(a.get(30, TimeUnit.SECONDS)).isEqualTo(attendu);
        assertThat(b.get(30, TimeUnit.SECONDS)).as("A a validé : B reçoit le numéro SUIVANT, jamais le même").isEqualTo(attendu + 1);
        assertThat(proprietaire().queryForObject("select dernier_numero from compteur_numerotation where cabinet_id = ? and type = 'FACTURE' and cle = '2026'",
                Integer.class, cabinetA.id())).isEqualTo(attendu + 1);
    }

    @Test
    void la_cle_est_independante_une_nouvelle_annee_repart_a_1() {
        assertThat(allouer(cabinetA.id(), TypeNumero.FACTURE, "2026")).isEqualTo(1);
        assertThat(allouer(cabinetA.id(), TypeNumero.FACTURE, "2026")).isEqualTo(2);
        assertThat(allouer(cabinetA.id(), TypeNumero.FACTURE, "2027")).isEqualTo(1);
        assertThat(allouer(cabinetA.id(), TypeNumero.FACTURE, "2026")).isEqualTo(3);
    }

    @Test
    void deux_cabinets_ont_des_compteurs_independants() {
        assertThat(allouer(cabinetA.id(), TypeNumero.FACTURE, "2026")).isEqualTo(1);
        assertThat(allouer(cabinetA.id(), TypeNumero.FACTURE, "2026")).isEqualTo(2);
        assertThat(allouer(cabinetB.id(), TypeNumero.FACTURE, "2026")).isEqualTo(1);
    }

    @Test
    void les_types_sont_independants_et_la_suite_d_essai_ne_touche_pas_la_suite_reelle() {
        assertThat(allouer(cabinetA.id(), TypeNumero.FACTURE_ESSAI, "2026")).isEqualTo(1);
        assertThat(allouer(cabinetA.id(), TypeNumero.FACTURE_ESSAI, "2026")).isEqualTo(2);
        assertThat(allouer(cabinetA.id(), TypeNumero.RECU, "2026")).isEqualTo(1);
        assertThat(proprietaire().queryForObject("select count(*) from compteur_numerotation where cabinet_id = ? and type = 'FACTURE'", Integer.class,
                cabinetA.id())).as("aucune ligne FACTURE créée par l'essai").isZero();
        assertThat(allouer(cabinetA.id(), TypeNumero.FACTURE, "2026")).isEqualTo(1);
    }

    @Test
    void sans_transaction_l_allocation_est_refusee() {
        assertThatThrownBy(() -> TenantContext.executerPour(cabinetA.id(), () -> numerotation.allouer(cabinetA.id(), TypeNumero.FACTURE, "2026")))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void le_cabinet_demande_doit_etre_le_cabinet_courant_echec_ferme() {
        assertThatThrownBy(() -> TenantContext.executerPour(cabinetA.id(), () -> transaction().execute(s -> numerotation.allouer(cabinetB.id(), TypeNumero.FACTURE, "2026"))))
                .isInstanceOf(IllegalStateException.class);
        assertThat(proprietaire().queryForObject("select count(*) from compteur_numerotation", Integer.class)).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "2026'; drop table facture; --", "xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx"}) // dernière valeur : 41 caractères
    void une_cle_vide_ou_invalide_est_refusee_sans_ecrire(String cle) {
        assertThatThrownBy(() -> TenantContext.executerPour(cabinetA.id(), () -> transaction().execute(s -> numerotation.allouer(cabinetA.id(), TypeNumero.FACTURE, cle))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(proprietaire().queryForObject("select count(*) from compteur_numerotation", Integer.class)).isZero();
    }
}
