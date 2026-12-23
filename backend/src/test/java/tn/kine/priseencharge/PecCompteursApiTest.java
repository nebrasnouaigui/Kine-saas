package tn.kine.priseencharge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/** Plan S4, tests 6 à 11, 19, 20 et 21 : compteurs, alerte, hors accord, sans accord, détachement implicite, verrou de PEC, concurrence. */
class PecCompteursApiTest extends PecTestBase {

    private record Contexte(ClientHttp kine, UUID patient, UUID pec) {}

    private Contexte contexte(String bureau, int numero) throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patientCnam(kine, "Amel");
        return new Contexte(kine, patient, pecCreee(kine, pec(patient, bureau, numero)));
    }

    // ---- test 6 (S4-3, S4-4) ----

    @Test
    void huit_autorisees_trois_faites_quatre_planifiees_donnent_restantes_5_et_a_planifier_1() throws Exception {
        Contexte c = contexte("13", 1);
        accord(c.kine(), c.pec(), "ACCORDEE", 8).andExpect(status().isOk());
        List<UUID> rdvs = serieAvecPec(c.kine(), c.patient(), c.pec(), 7);
        effectuer(c.kine(), rdvs, 3);
        compteurs(c.kine(), c.pec()).andExpect(jsonPath("$.compteurs.faites").value(3)).andExpect(jsonPath("$.compteurs.planifiees").value(4))
                .andExpect(jsonPath("$.compteurs.restantes").value(5)).andExpect(jsonPath("$.compteurs.aPlanifier").value(1))
                .andExpect(jsonPath("$.compteurs.autorisees").value(8)).andExpect(jsonPath("$.compteurs.prescrites").value(10))
                .andExpect(jsonPath("$.premiereSeance").value("2026-12-07")).andExpect(jsonPath("$.derniereSeance").value("2026-12-11"));
    }

    // ---- test 7 (S4-5) ----

    @Test
    void alerte_a_deux_restantes_pas_a_trois_et_pas_si_accord_en_attente() throws Exception {
        Contexte c = contexte("13", 1);
        List<UUID> rdvs = serieAvecPec(c.kine(), c.patient(), c.pec(), 7);
        effectuer(c.kine(), rdvs, 2);
        compteurs(c.kine(), c.pec()).andExpect(jsonPath("$.compteurs.alerte").value(false)); // accord en attente
        accord(c.kine(), c.pec(), "ACCORDEE", 5).andExpect(status().isOk()).andExpect(jsonPath("$.compteurs.restantes").value(3))
                .andExpect(jsonPath("$.compteurs.alerte").value(false));
        statut(c.kine(), rdvs.get(2), "EFFECTUE", false).andExpect(status().isOk());
        compteurs(c.kine(), c.pec()).andExpect(jsonPath("$.compteurs.restantes").value(2)).andExpect(jsonPath("$.compteurs.alerte").value(true));
    }

    // ---- test 8 (S4-6) ----

    @Test
    void restantes_zero_effectue_sans_confirmation_409_puis_avec_confirmation_hors_accord() throws Exception {
        Contexte c = contexte("13", 1);
        accord(c.kine(), c.pec(), "ACCORDEE", 2).andExpect(status().isOk());
        List<UUID> rdvs = serieAvecPec(c.kine(), c.patient(), c.pec(), 3);
        effectuer(c.kine(), rdvs, 2);
        int avant = compter("select count(*) from audit_log where action = 'UPDATE_RDV'");
        statut(c.kine(), rdvs.get(2), "EFFECTUE", false).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("HORS_ACCORD_CONFIRMATION_REQUISE")).andExpect(jsonPath("$.nbHorsAccord").value(1));
        assertThat(sql("select statut from rendez_vous where id = ?", rdvs.get(2))).isEqualTo("PLANIFIE");
        assertThat(compter("select count(*) from audit_log where action = 'UPDATE_RDV'")).isEqualTo(avant);
        statut(c.kine(), rdvs.get(2), "EFFECTUE", true).andExpect(status().isOk()).andExpect(jsonPath("$.horsAccord").value(true));
        compteurs(c.kine(), c.pec()).andExpect(jsonPath("$.compteurs.faites").value(2)).andExpect(jsonPath("$.compteurs.horsAccord").value(1))
                .andExpect(jsonPath("$.compteurs.restantes").value(0));
        assertThat(compter("select count(*) from audit_log where action = 'UPDATE_RDV' and details->>'horsAccord' = 'true'")).isEqualTo(1);
    }

    // ---- test 9 (S4-7) ----

    @Test
    void accord_en_attente_effectue_sans_confirmation_signal_sans_accord_puis_il_disparait() throws Exception {
        Contexte c = contexte("13", 1);
        List<UUID> rdvs = serieAvecPec(c.kine(), c.patient(), c.pec(), 3);
        effectuer(c.kine(), rdvs, 2);
        compteurs(c.kine(), c.pec()).andExpect(jsonPath("$.compteurs.faites").value(2)).andExpect(jsonPath("$.compteurs.restantes").doesNotExist());
        liste(c.kine(), "2026-12-01", "2026-12-31").andExpect(jsonPath("$[0].pec.statutAccord").value("EN_ATTENTE"))
                .andExpect(jsonPath("$[0].pec.code").value("13/2026/0001")).andExpect(jsonPath("$[0].horsAccord").value(false));
        assertThat(compter("select count(*) from rendez_vous where hors_accord")).isZero();
        accord(c.kine(), c.pec(), "ACCORDEE", 8).andExpect(status().isOk());
        liste(c.kine(), "2026-12-01", "2026-12-31").andExpect(jsonPath("$[0].pec.statutAccord").value("REDUITE"))
                .andExpect(jsonPath("$[0].pec.restantes").value(6));
    }

    // ---- test 10 (S4-8) ----

    @Test
    void effectue_puis_absent_recalcule_les_compteurs_et_remet_hors_accord_a_faux() throws Exception {
        Contexte c = contexte("13", 1);
        accord(c.kine(), c.pec(), "ACCORDEE", 1).andExpect(status().isOk());
        List<UUID> rdvs = serieAvecPec(c.kine(), c.patient(), c.pec(), 2);
        effectuer(c.kine(), rdvs, 1);
        statut(c.kine(), rdvs.get(1), "EFFECTUE", true).andExpect(status().isOk());
        assertThat(compter("select count(*) from rendez_vous where hors_accord")).isEqualTo(1);
        statut(c.kine(), rdvs.get(1), "ABSENT", false).andExpect(status().isOk()).andExpect(jsonPath("$.horsAccord").value(false));
        assertThat(compter("select count(*) from rendez_vous where hors_accord")).isZero();
        statut(c.kine(), rdvs.get(0), "ABSENT", false).andExpect(status().isOk());
        compteurs(c.kine(), c.pec()).andExpect(jsonPath("$.compteurs.faites").value(0)).andExpect(jsonPath("$.compteurs.horsAccord").value(0))
                .andExpect(jsonPath("$.compteurs.restantes").value(1));
        assertThat(compter("select count(*) from audit_log where action = 'UPDATE_RDV'")).isGreaterThanOrEqualTo(4);
    }

    // ---- test 11 (S4-9) ----

    @Test
    void deux_pec_du_meme_patient_ont_des_compteurs_et_des_numeros_separes() throws Exception {
        Contexte c = contexte("13", 1);
        UUID autre = pecCreee(c.kine(), avec(pec(c.patient(), "15", 1), "affiliationRacine", "99000002", "affiliationCle", "34"));
        accord(c.kine(), c.pec(), "ACCORDEE", 8).andExpect(status().isOk());
        accord(c.kine(), autre, "ACCORDEE", 4).andExpect(status().isOk());
        List<UUID> r1 = serieAvecPec(c.kine(), c.patient(), c.pec(), 3);
        effectuer(c.kine(), r1, 2);
        compteurs(c.kine(), c.pec()).andExpect(jsonPath("$.compteurs.faites").value(2)).andExpect(jsonPath("$.compteurs.restantes").value(6));
        compteurs(c.kine(), autre).andExpect(jsonPath("$.compteurs.faites").value(0)).andExpect(jsonPath("$.compteurs.restantes").value(4))
                .andExpect(jsonPath("$.code").value("15/2026/0001")).andExpect(jsonPath("$.affiliationRacine").value("99000002"));
        assertThat(compter("select count(distinct affiliation_bidx) from prise_en_charge")).isEqualTo(2);
    }

    // ---- test 19 (S4-17) : PEC DEPOSEE posée en SQL ----

    @Test
    void une_pec_deposee_refuse_rattachement_detachement_serie_et_passage_a_effectue() throws Exception {
        Contexte c = contexte("13", 1);
        List<UUID> rdvs = serieAvecPec(c.kine(), c.patient(), c.pec(), 3);
        List<UUID> sansPec = serieSansPec(c.kine(), c.patient(), 2, "2027-01-04");
        proprietaire().update("update prise_en_charge set statut_cycle = 'DEPOSEE' where id = ?", c.pec());
        statut(c.kine(), rdvs.get(0), "EFFECTUE", false).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PEC_VERROUILLEE"));
        rattacherRdv(c.kine(), rdvs.get(0), null, false).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PEC_VERROUILLEE"));
        rattacherRdv(c.kine(), sansPec.get(0), c.pec(), false).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PEC_VERROUILLEE"));
        rattacherSerie(c.kine(), c.pec(), serieIdDe(sansPec.get(0)), false).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PEC_VERROUILLEE"));
        creerSerie(c.kine(), avec(serie(c.patient(), 1, "MONDAY", "10:00", "2027-02-01"), "pecId", c.pec().toString())).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PEC_VERROUILLEE"));
    }

    // ---- test 20 : rattachement à la création ----

    @Test
    void serie_creee_avec_pec_rattache_tous_les_rendez_vous_et_la_serie() throws Exception {
        Contexte c = contexte("13", 1);
        List<UUID> rdvs = serieAvecPec(c.kine(), c.patient(), c.pec(), 3);
        assertThat(compter("select count(*) from rendez_vous where pec_id = ?", c.pec())).isEqualTo(3);
        assertThat(compter("select count(*) from serie_seances where pec_id = ?", c.pec())).isEqualTo(1);
        assertThat(rdvs).hasSize(3);
    }

    @Test
    void serie_avec_pec_d_un_autre_patient_400_d_un_autre_cabinet_404_et_simulation_sans_controle() throws Exception {
        Contexte c = contexte("13", 1);
        UUID autrePatient = patientCnam(c.kine(), "Sami");
        creerSerie(c.kine(), avec(serie(autrePatient, 1, "MONDAY", "09:00", "2026-12-07"), "pecId", c.pec().toString())).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("pecId")).andExpect(jsonPath("$.errors[0].code").value("INVALID"));
        ClientHttp kineB = connecte(KINE_B);
        UUID patientB = patientCnam(kineB, "Hela");
        UUID pecB = pecCreee(kineB, pec(patientB, "13", 1));
        creerSerie(c.kine(), avec(serie(c.patient(), 1, "MONDAY", "09:00", "2026-12-07"), "pecId", pecB.toString())).andExpect(status().isNotFound());
        assertThat(nombreSeries()).isZero();
        // la simulation ignore pecId : aucune vérification ni verrou
        c.kine().post("/api/v1/series/simulation", avec(serie(c.patient(), 2, LUN_MER_VEN, "09:00", "2026-12-07"), "pecId", pecB.toString()))
                .andExpect(status().isOk());
    }

    @Test
    void rendez_vous_d_un_autre_patient_refuse_aussi_par_la_cle_composite_en_sql() throws Exception {
        Contexte c = contexte("13", 1);
        UUID autrePatient = patientCnam(c.kine(), "Sami");
        UUID rdv = rendezVousUnique(c.kine(), autrePatient, "2026-12-07", "09:00", null);
        rattacherRdv(c.kine(), rdv, c.pec(), false).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("pecId"));
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> proprietaire().update("update rendez_vous set pec_id = ? where id = ?", c.pec(), rdv))
                .hasMessageContaining("fk_rdv_pec");
    }

    // ---- test 21 : concurrence ----

    @Test
    void deux_passages_simultanes_a_effectue_avec_une_restante_un_normal_et_une_demande_de_confirmation() throws Exception {
        Contexte c = contexte("13", 1);
        accord(c.kine(), c.pec(), "ACCORDEE", 1).andExpect(status().isOk());
        List<UUID> rdvs = serieAvecPec(c.kine(), c.patient(), c.pec(), 2);
        ClientHttp k1 = connecte(KINE_A);
        ClientHttp k2 = connecte(KINE_A);
        long v0 = versionRdv(rdvs.get(0));
        long v1 = versionRdv(rdvs.get(1));
        var pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch depart = new CountDownLatch(1);
            var f1 = pool.submit(() -> { depart.await(); return k1.put(RDV + "/" + rdvs.get(0) + "/statut",
                    java.util.Map.of("statut", "EFFECTUE", "version", v0)).andReturn().getResponse().getStatus(); });
            var f2 = pool.submit(() -> { depart.await(); return k2.put(RDV + "/" + rdvs.get(1) + "/statut",
                    java.util.Map.of("statut", "EFFECTUE", "version", v1)).andReturn().getResponse().getStatus(); });
            depart.countDown();
            assertThat(List.of(f1.get(), f2.get())).containsExactlyInAnyOrder(200, 409);
        } finally {
            pool.shutdownNow();
        }
        assertThat(compter("select count(*) from rendez_vous where statut = 'EFFECTUE'")).isEqualTo(1);
        assertThat(compter("select count(*) from rendez_vous where hors_accord")).isZero();
    }
}
