package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import tn.kine.support.ClientHttp;

/**
 * S7a T4 (ADR-016 amendé, ADR-031 point 6, plan 5.4) : la numérotation DEC. Suite ANNUELLE par cabinet, SANS TROU, attribuée à la confirmation, année et mois du cabinet (fuseau
 * de Tunis, jamais UTC), format {@code DEC/MM/AAAA/NNN}. Vingt confirmations simultanées donnent 1 à 20 ; deux cabinets sont indépendants ; le 31 décembre à 23 h 30 UTC est
 * déjà le 1er janvier à Tunis ; un échec avant la fin annule le numéro (voir {@code ConfirmerDeclarationTest}). Données fictives.
 */
class NumeroDeclarationTest extends DeclarationTestBase {

    private ClientHttp kine;
    private UUID patient;

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        leverModeEssai(cabinetA.id());
        kine = connecte(KINE_A);
        patient = patientDe(kine, "Amel");
    }

    private UUID brouillonAvecUneFacture(ClientHttp c, UUID cabinet, UUID kineId, UUID patientId) throws Exception {
        FactureSql f = factureReelle(cabinet, kineId, patientId, "Amel", "13", LocalDate.parse("2026-12-01"));
        UUID d = declarationCreee(c, "13");
        ajouter(c, d, f.id()).andExpect(status().isOk());
        return d;
    }

    /** Contrôle de continuité (alerte du runbook, jamais de correction) : les codes DEC d'une année sont 1..max. */
    private void assertContinuite(UUID cabinet, int annee) {
        List<Integer> codes = proprietaire().queryForList("select code_numero from declaration where cabinet_id = ? and code_annee = ? order by code_numero", Integer.class,
                cabinet, annee);
        assertThat(codes).as("codes DEC de %d sans trou", annee).isEqualTo(java.util.stream.IntStream.rangeClosed(1, codes.size()).boxed().toList());
        if (!codes.isEmpty()) {
            assertThat(proprietaire().queryForObject("select dernier_numero from compteur_numerotation where cabinet_id = ? and type = 'DECLARATION' and cle = ?", Integer.class,
                    cabinet, Integer.toString(annee))).as("le compteur suit le dernier code").isEqualTo(codes.size());
        }
    }

    @Test
    void les_confirmations_successives_donnent_1_2_3_au_format_dec_mm_aaaa_nnn() throws Exception {
        List<String> codes = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            UUID d = brouillonAvecUneFacture(kine, cabinetA.id(), kineA.id(), patient);
            codes.add(lire(confirmerDeclaration(kine, d).andExpect(status().isOk()), "$.codeAffiche"));
        }
        assertThat(codes).containsExactly("DEC/12/2026/001", "DEC/12/2026/002", "DEC/12/2026/003");
        assertContinuite(cabinetA.id(), 2026);
    }

    @Test
    void le_numero_depasse_trois_chiffres_sans_se_tronquer() throws Exception {
        proprietaire().update("insert into compteur_numerotation (cabinet_id, type, cle, dernier_numero) values (?, 'DECLARATION', '2026', 999)", cabinetA.id());
        UUID d = brouillonAvecUneFacture(kine, cabinetA.id(), kineA.id(), patient);
        confirmerDeclaration(kine, d).andExpect(status().isOk()).andExpect(jsonPath("$.codeAffiche").value("DEC/12/2026/1000")).andExpect(jsonPath("$.code.numero").value(1000));
    }

    @Test
    void vingt_confirmations_simultanees_de_vingt_declarations_donnent_1_a_20_sans_trou_ni_doublon() throws Exception {
        List<UUID> declarations = new ArrayList<>();
        List<ClientHttp> clients = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            declarations.add(brouillonAvecUneFacture(kine, cabinetA.id(), kineA.id(), patient));
            clients.add(connecte(KINE_A));
        }
        CountDownLatch depart = new CountDownLatch(1);
        List<CompletableFuture<Integer>> futures = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            ClientHttp c = clients.get(i);
            UUID d = declarations.get(i);
            futures.add(CompletableFuture.supplyAsync(() -> {
                try {
                    depart.await();
                    return confirmerDeclaration(c, d).andReturn().getResponse().getStatus();
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }));
        }
        depart.countDown();
        for (CompletableFuture<Integer> f : futures) assertThat(f.get(180, TimeUnit.SECONDS)).isEqualTo(200);
        assertContinuite(cabinetA.id(), 2026);
        assertThat(compter("select count(distinct code_numero) from declaration where code_annee = 2026")).isEqualTo(20);
        assertThat(compter("select count(*) from declaration where statut = 'CONFIRMEE'")).isEqualTo(20);
    }

    @Test
    void deux_cabinets_ont_chacun_leur_suite_a_partir_de_1() throws Exception {
        ClientHttp kineB2 = connecte(KINE_B);
        leverModeEssai(cabinetB.id());
        UUID patientB = patientDe(kineB2, "Hela");
        UUID dA1 = brouillonAvecUneFacture(kine, cabinetA.id(), kineA.id(), patient);
        UUID dA2 = brouillonAvecUneFacture(kine, cabinetA.id(), kineA.id(), patient);
        UUID dB1 = brouillonAvecUneFacture(kineB2, cabinetB.id(), kineB.id(), patientB);
        confirmerDeclaration(kine, dA1).andExpect(status().isOk()).andExpect(jsonPath("$.code.numero").value(1));
        confirmerDeclaration(kine, dA2).andExpect(status().isOk()).andExpect(jsonPath("$.code.numero").value(2));
        confirmerDeclaration(kineB2, dB1).andExpect(status().isOk()).andExpect(jsonPath("$.code.numero").value(1)).andExpect(jsonPath("$.codeAffiche").value("DEC/12/2026/001"));
        assertContinuite(cabinetA.id(), 2026);
        assertContinuite(cabinetB.id(), 2026);
    }

    @Test
    void le_31_decembre_a_23h30_utc_est_le_1er_janvier_a_tunis_et_la_suite_repart_a_001() throws Exception {
        UUID dDecembre = brouillonAvecUneFacture(kine, cabinetA.id(), kineA.id(), patient);
        UUID dJanvier = brouillonAvecUneFacture(kine, cabinetA.id(), kineA.id(), patient);
        UUID dJanvier2 = brouillonAvecUneFacture(kine, cabinetA.id(), kineA.id(), patient);
        confirmerDeclaration(kine, dDecembre).andExpect(status().isOk()).andExpect(jsonPath("$.codeAffiche").value("DEC/12/2026/001"));
        fixer(Instant.parse("2026-12-31T23:30:00Z")); // 00 h 30 le 1er janvier 2027 à Tunis
        kine = connecte(KINE_A);
        confirmerDeclaration(kine, dJanvier).andExpect(status().isOk()).andExpect(jsonPath("$.codeAffiche").value("DEC/01/2027/001")).andExpect(jsonPath("$.code.annee").value(2027))
                .andExpect(jsonPath("$.code.mois").value(1));
        confirmerDeclaration(kine, dJanvier2).andExpect(status().isOk()).andExpect(jsonPath("$.codeAffiche").value("DEC/01/2027/002"));
        assertContinuite(cabinetA.id(), 2026);
        assertContinuite(cabinetA.id(), 2027);
    }

    @Test
    void le_mois_est_celui_du_cabinet_pas_celui_d_utc() throws Exception {
        fixer(Instant.parse("2026-11-30T23:30:00Z")); // 30 novembre en UTC, déjà le 1er décembre à Tunis
        kine = connecte(KINE_A);
        UUID d = brouillonAvecUneFacture(kine, cabinetA.id(), kineA.id(), patient);
        confirmerDeclaration(kine, d).andExpect(status().isOk()).andExpect(jsonPath("$.codeAffiche").value("DEC/12/2026/001")).andExpect(jsonPath("$.code.mois").value(12));
    }

    @Test
    void une_nouvelle_annee_ne_touche_pas_la_suite_de_l_annee_precedente() throws Exception {
        UUID d1 = brouillonAvecUneFacture(kine, cabinetA.id(), kineA.id(), patient);
        confirmerDeclaration(kine, d1).andExpect(status().isOk());
        fixer(Instant.parse("2027-02-10T09:00:00Z"));
        kine = connecte(KINE_A);
        UUID d2 = brouillonAvecUneFacture(kine, cabinetA.id(), kineA.id(), patient);
        confirmerDeclaration(kine, d2).andExpect(status().isOk()).andExpect(jsonPath("$.codeAffiche").value("DEC/02/2027/001"));
        assertThat(compter("select count(*) from compteur_numerotation where type = 'DECLARATION'")).isEqualTo(2);
    }

    @Test
    void la_suite_est_annuelle_un_changement_de_mois_ne_la_remet_pas_a_zero_adr_016_amende() throws Exception {
        fixer(Instant.parse("2026-11-20T09:00:00Z")); // novembre 2026
        kine = connecte(KINE_A);
        UUID novembre = brouillonAvecUneFacture(kine, cabinetA.id(), kineA.id(), patient);
        confirmerDeclaration(kine, novembre).andExpect(status().isOk()).andExpect(jsonPath("$.codeAffiche").value("DEC/11/2026/001"));
        fixer(Instant.parse("2026-12-07T10:00:00Z")); // décembre 2026, MÊME année : la suite continue
        kine = connecte(KINE_A);
        UUID decembre = brouillonAvecUneFacture(kine, cabinetA.id(), kineA.id(), patient);
        confirmerDeclaration(kine, decembre).andExpect(status().isOk()).andExpect(jsonPath("$.codeAffiche").value("DEC/12/2026/002")).andExpect(jsonPath("$.code.numero").value(2));
        assertThat(compter("select count(*) from compteur_numerotation where type = 'DECLARATION'")).as("une seule ligne de compteur par année").isEqualTo(1);
        assertContinuite(cabinetA.id(), 2026);
    }

    @Test
    void les_brouillons_abandonnes_ne_consomment_aucun_numero() throws Exception {
        declarationCreee(kine, "13");
        declarationCreee(kine, "99");
        UUID vrai = brouillonAvecUneFacture(kine, cabinetA.id(), kineA.id(), patient);
        confirmerDeclaration(kine, vrai).andExpect(status().isOk()).andExpect(jsonPath("$.code.numero").value(1));
    }
}
