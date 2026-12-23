package tn.kine.rendezvous;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManagerFactory;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.ClientHttp;

/**
 * S3b-2 (plan test 9, 11, 12, 13) : une série saute les jours fériés du cabinet ET garde son nombre de séances. Exemple de référence : lun/mer/ven, 10
 * séances, 09:00 (08:00Z en décembre), début lundi 2026-12-07, férié fictif le mercredi 2026-12-09. Données FICTIVES.
 */
class SerieJoursFeriesApiTest extends AgendaTestBase {

    private static final String SIMULATION = "/api/v1/series/simulation";
    private static final String API_JF = "/api/v1/cabinet/jours-feries";
    private static final List<String> DATES_AVEC_FERIE = List.of("2026-12-07", "2026-12-11", "2026-12-14", "2026-12-16", "2026-12-18", "2026-12-21",
            "2026-12-23", "2026-12-25", "2026-12-28", "2026-12-30");
    private static final List<String> DATES_SANS_FERIE = List.of("2026-12-07", "2026-12-09", "2026-12-11", "2026-12-14", "2026-12-16", "2026-12-18",
            "2026-12-21", "2026-12-23", "2026-12-25", "2026-12-28");

    @Autowired EntityManagerFactory emf;

    private void ferie(String email, String jour) throws Exception {
        connecte(email).post(API_JF, Map.of("jour", jour, "libelle", "Férié fictif " + jour)).andExpect(status().isCreated());
    }

    private static List<String> dates(String corps, String chemin) {
        List<String> debuts = lireDans(corps, chemin);
        return debuts.stream().map(d -> d.substring(0, 10)).toList();
    }

    private Map<String, Object> serie10(UUID patient) {
        return serie(patient, 10, LUN_MER_VEN, "09:00", "2026-12-07");
    }

    private Map<String, Object> creation(Map<String, Object> corps, String surConflit) {
        Map<String, Object> m = new LinkedHashMap<>(corps);
        m.put("surConflit", surConflit);
        return m;
    }

    private List<Map<String, Object>> etatSql() {
        return proprietaire().queryForList("select id, serie_id, statut, debut, fin, version, updated_at from rendez_vous order by id");
    }

    // ---- critère 1 : exemple de référence ----

    @Test
    void S3b_2_1_exemple_de_reference_simulation_et_creation_donnent_dix_seances_sans_le_9_et_listent_le_ferie_sauté() throws Exception {
        ferie(KINE_A, "2026-12-09");
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID patient = patient(sec, "Amel");

        ResultActions simulation = sec.post(SIMULATION, serie10(patient));
        simulation.andExpect(status().isOk()).andExpect(jsonPath("$.occurrences", hasSize(10))).andExpect(jsonPath("$.nombreConflits").value(0))
                .andExpect(jsonPath("$.joursFeriesSautes", hasSize(1))).andExpect(jsonPath("$.joursFeriesSautes[0].jour").value("2026-12-09"))
                .andExpect(jsonPath("$.joursFeriesSautes[0].libelle").value("Férié fictif 2026-12-09"));
        assertThat(dates(json(simulation), "$.occurrences[*].debut")).isEqualTo(DATES_AVEC_FERIE);
        assertThat(nombreRendezVous()).isZero(); // la simulation n'écrit rien

        ResultActions creation = creerSerie(sec, serie10(patient));
        creation.andExpect(status().isCreated()).andExpect(jsonPath("$.rendezVous", hasSize(10))).andExpect(jsonPath("$.datesSautees", hasSize(0)))
                .andExpect(jsonPath("$.joursFeriesSautes", hasSize(1))).andExpect(jsonPath("$.joursFeriesSautes[0].jour").value("2026-12-09"))
                .andExpect(jsonPath("$.joursFeriesSautes[0].libelle").value("Férié fictif 2026-12-09"));
        String corps = json(creation);
        assertThat(dates(corps, "$.rendezVous[*].debut")).isEqualTo(DATES_AVEC_FERIE); // mêmes dates que la simulation
        String serieId = lireDans(corps, "$.serieId");
        assertThat(sql("select nombre::text from serie_seances where id = ?::uuid", serieId)).isEqualTo("10"); // la série garde son nombre
        assertThat(compter("select count(*) from rendez_vous where serie_id = ?::uuid and cabinet_id = ?", serieId, cabinetA.id())).isEqualTo(10);
        assertThat(compter("select count(*) from rendez_vous where (debut at time zone 'Africa/Tunis')::date = date '2026-12-09'")).isZero();
        assertThat(sql("select max((debut at time zone 'Africa/Tunis')::date)::text from rendez_vous")).isEqualTo("2026-12-30");
    }

    // ---- critère 2 : le férié n'est pas un conflit ----

    @Test
    void S3b_2_2_un_rendez_vous_pose_le_jour_ferie_ne_gene_pas_la_serie_en_REFUSER() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID patient = patient(sec, "Amel");
        UUID autre = patient(sec, "Sami");
        rendezVousUnique(sec, autre, "2026-12-09", "09:00", null); // posé AVANT que le jour soit férié
        ferie(KINE_A, "2026-12-09");
        sec.post(SIMULATION, serie10(patient)).andExpect(status().isOk()).andExpect(jsonPath("$.nombreConflits").value(0));
        sec.post(SERIES, creation(serie10(patient), "REFUSER")).andExpect(status().isCreated()).andExpect(jsonPath("$.rendezVous", hasSize(10)))
                .andExpect(jsonPath("$.datesSautees", hasSize(0))).andExpect(jsonPath("$.joursFeriesSautes", hasSize(1)));
    }

    // ---- critère 3 : férié ET conflit ----

    @Test
    void S3b_2_3_ferie_et_conflit_REFUSER_liste_le_seul_conflit_SAUTER_cree_neuf_seances() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID patient = patient(sec, "Amel");
        UUID autre = patient(sec, "Sami");
        rendezVousUnique(sec, autre, "2026-12-11", "09:00", null);
        ferie(KINE_A, "2026-12-09");
        int avant = nombreRendezVous();

        sec.post(SERIES, creation(serie10(patient), "REFUSER")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CRENEAU_OCCUPE"))
                .andExpect(jsonPath("$.conflits", hasSize(1))).andExpect(jsonPath("$.conflits[0].debut").value("2026-12-11T08:00:00Z"));
        assertThat(nombreRendezVous()).isEqualTo(avant);
        assertThat(nombreSeries()).isEqualTo(1); // seulement celle du rendez-vous isolé

        ResultActions r = sec.post(SERIES, creation(serie10(patient), "SAUTER"));
        r.andExpect(status().isCreated()).andExpect(jsonPath("$.rendezVous", hasSize(9))).andExpect(jsonPath("$.datesSautees", hasSize(1)))
                .andExpect(jsonPath("$.datesSautees[0].debut").value("2026-12-11T08:00:00Z")).andExpect(jsonPath("$.joursFeriesSautes", hasSize(1)))
                .andExpect(jsonPath("$.joursFeriesSautes[0].jour").value("2026-12-09"));
        assertThat(nombreRendezVous()).isEqualTo(avant + 9);
        // la série garde son nombre demandé : 10 (9 créées plus un conflit sauté)
        assertThat(sql("select nombre::text from serie_seances where id = ?::uuid", (String) lireDans(json(r), "$.serieId"))).isEqualTo("10");
    }

    // ---- critère 4 : sauterJoursFeries ----

    @Test
    void S3b_2_4_sauterJoursFeries_faux_pose_la_seance_le_jour_ferie_et_champ_absent_vaut_vrai() throws Exception {
        ferie(KINE_A, "2026-12-09");
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID patient = patient(sec, "Amel");
        Map<String, Object> faux = serie10(patient);
        faux.put("sauterJoursFeries", false);
        ResultActions simulation = sec.post(SIMULATION, faux);
        simulation.andExpect(status().isOk()).andExpect(jsonPath("$.joursFeriesSautes", hasSize(0)));
        assertThat(dates(json(simulation), "$.occurrences[*].debut")).isEqualTo(DATES_SANS_FERIE);
        ResultActions creation = creerSerie(sec, faux);
        creation.andExpect(status().isCreated()).andExpect(jsonPath("$.joursFeriesSautes", hasSize(0)));
        assertThat(dates(json(creation), "$.rendezVous[*].debut")).isEqualTo(DATES_SANS_FERIE);

        // explicite vrai et champ absent donnent le même résultat (autre patient pour éviter le conflit de créneau : autre praticien impossible, on simule)
        Map<String, Object> vrai = serie10(patient);
        vrai.put("sauterJoursFeries", true);
        String simVrai = json(sec.post(SIMULATION, vrai));
        String simAbsent = json(sec.post(SIMULATION, serie10(patient)));
        assertThat(dates(simVrai, "$.occurrences[*].debut")).isEqualTo(DATES_AVEC_FERIE);
        assertThat(dates(simAbsent, "$.occurrences[*].debut")).isEqualTo(DATES_AVEC_FERIE);
    }

    // ---- critère 5 : fériés hors série non listés ----

    @Test
    void S3b_2_5_un_ferie_non_demande_avant_le_debut_ou_apres_la_derniere_occurrence_n_est_pas_liste_et_la_serie_est_celle_d_un_cabinet_sans_ferie() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID patient = patient(sec, "Amel");
        String sansFerie = json(sec.post(SIMULATION, serie10(patient)));
        for (String jour : List.of("2026-12-08", "2026-12-06", "2026-12-29", "2027-01-04")) ferie(KINE_A, jour); // mardi, dimanche, mardi, lundi (après la 10e)
        ResultActions avec = sec.post(SIMULATION, serie10(patient));
        avec.andExpect(status().isOk()).andExpect(jsonPath("$.joursFeriesSautes", hasSize(0)));
        assertThat(json(avec)).isEqualTo(sansFerie);
        assertThat(dates(sansFerie, "$.occurrences[*].debut")).isEqualTo(DATES_SANS_FERIE);
    }

    // ---- critère 7 : isolation ----

    @Test
    void S3b_2_7_les_feries_de_A_ne_sautent_rien_dans_une_serie_de_B_et_sautent_dans_celle_de_A() throws Exception {
        ferie(KINE_A, "2026-12-09");
        ClientHttp secB = connecte(SECRETAIRE_B);
        UUID patientB = patient(secB, "Hela");
        ResultActions simB = secB.post(SIMULATION, serie10(patientB));
        simB.andExpect(status().isOk()).andExpect(jsonPath("$.joursFeriesSautes", hasSize(0)));
        assertThat(dates(json(simB), "$.occurrences[*].debut")).isEqualTo(DATES_SANS_FERIE);
        ResultActions creeB = creerSerie(secB, serie10(patientB));
        creeB.andExpect(status().isCreated()).andExpect(jsonPath("$.joursFeriesSautes", hasSize(0)));
        assertThat(dates(json(creeB), "$.rendezVous[*].debut")).isEqualTo(DATES_SANS_FERIE);

        ClientHttp secA = connecte(SECRETAIRE_A);
        ResultActions simA = secA.post(SIMULATION, serie10(patient(secA, "Amel")));
        assertThat(dates(json(simA), "$.occurrences[*].debut")).isEqualTo(DATES_AVEC_FERIE);
        // et inversement : un férié de B ne touche pas A
        ferie("kine.b@b.example.test", "2026-12-11");
        assertThat(dates(json(secA.post(SIMULATION, serie10(patient(secA, "Sami")))), "$.occurrences[*].debut")).isEqualTo(DATES_AVEC_FERIE);
    }

    // ---- critère 8 : nombre = 1 ----

    @Test
    void S3b_2_8_une_seule_seance_sur_un_ferie_est_decalee_ou_posee_selon_la_case() throws Exception {
        ferie(KINE_A, "2026-12-09");
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID patient = patient(sec, "Amel");
        Map<String, Object> une = serie(patient, 1, LUN_MER_VEN, "09:00", "2026-12-09");
        sec.post(SIMULATION, une).andExpect(status().isOk()).andExpect(jsonPath("$.occurrences", hasSize(1)))
                .andExpect(jsonPath("$.occurrences[0].debut").value("2026-12-11T08:00:00Z")).andExpect(jsonPath("$.joursFeriesSautes[0].jour").value("2026-12-09"));
        une.put("sauterJoursFeries", false);
        sec.post(SERIES, une).andExpect(status().isCreated()).andExpect(jsonPath("$.rendezVous[0].debut").value("2026-12-09T08:00:00Z"))
                .andExpect(jsonPath("$.joursFeriesSautes", hasSize(0)));
    }

    // ---- critère 9 : horizon ----

    @Test
    void S3b_2_9_tous_les_jours_demandes_feries_sur_plus_de_400_jours_donnent_400_TROP_DE_JOURS_FERIES_sans_rien_ecrire() throws Exception {
        UUID createur = kineA.id();
        for (int i = 0; i < 60; i++) { // 60 mercredis consécutifs à partir du 2026-12-09 : couvre plus de 400 jours
            proprietaire().update("insert into jour_ferie (id, cabinet_id, jour, libelle, created_by) values (?, ?, ?::date, ?, ?)", UUID.randomUUID(),
                    cabinetA.id(), LocalDate.parse("2026-12-09").plusWeeks(i).toString(), "Férié fictif", createur);
        }
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID patient = patient(sec, "Amel");
        Map<String, Object> mercredis = serie(patient, 3, "WEDNESDAY", "09:00", "2026-12-09");
        sec.post(SIMULATION, mercredis).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("joursSemaine")).andExpect(jsonPath("$.errors[0].code").value("TROP_DE_JOURS_FERIES"));
        sec.post(SERIES, mercredis).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].code").value("TROP_DE_JOURS_FERIES"));
        assertThat(nombreSeries()).isZero();
        assertThat(nombreRendezVous()).isZero();
        assertThat(compterAudit(cabinetA.id(), "CREATE_SERIE")).isZero();
    }

    // ---- critère 10 : aucun effet rétroactif ----

    @Test
    void S3b_2_10_ajouter_ou_supprimer_un_ferie_apres_coup_ne_modifie_ni_serie_ni_rendez_vous() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        creerSerie(sec, serie10(patient(sec, "Amel"))).andExpect(status().isCreated());
        List<Map<String, Object>> avantRdv = etatSql();
        List<Map<String, Object>> avantSerie = proprietaire().queryForList("select * from serie_seances");
        int audits = compterAudit(cabinetA.id(), "UPDATE_RDV");

        ClientHttp kine = connecte(KINE_A);
        UUID id = UUID.fromString(lireDans(json(kine.post(API_JF, Map.of("jour", "2026-12-09", "libelle", "Férié fictif")).andExpect(status().isCreated())), "$.id"));
        assertThat(etatSql()).isEqualTo(avantRdv);
        kine.delete(API_JF + "/" + id).andExpect(status().isNoContent());
        assertThat(etatSql()).isEqualTo(avantRdv);
        assertThat(proprietaire().queryForList("select * from serie_seances")).isEqualTo(avantSerie);
        assertThat(compterAudit(cabinetA.id(), "UPDATE_RDV")).isEqualTo(audits).isZero();
    }

    // ---- audit de la série : un entier, jamais de date ni de libellé ----

    @Test
    void CREATE_SERIE_porte_le_nombre_de_feries_sautes_seulement_s_il_est_positif_sans_date_ni_libelle() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID patient = patient(sec, "Amel");
        creerSerie(sec, serie(patient, 3, LUN_MER_VEN, "09:00", "2026-11-02")).andExpect(status().isCreated());
        assertThat(sql("select details::text from audit_log where action = 'CREATE_SERIE'")).doesNotContain("joursFeriesSautes");
        proprietaire().update("delete from audit_log where action = 'CREATE_SERIE'");

        ferie(KINE_A, "2026-12-09");
        ferie(KINE_A, "2026-12-11");
        creerSerie(sec, serie10(patient)).andExpect(status().isCreated());
        assertThat(sql("select details->>'joursFeriesSautes' from audit_log where action = 'CREATE_SERIE'")).isEqualTo("2");
        assertThat(sql("select jsonb_typeof(details->'joursFeriesSautes') from audit_log where action = 'CREATE_SERIE'")).isEqualTo("number");
        assertThat(sql("select details::text from audit_log where action = 'CREATE_SERIE'")).doesNotContain("2026-12-09").doesNotContain("Férié").doesNotContain("Fictif")
                .doesNotContain("Amel");
    }

    // ---- test 12 : une requête de plus, constante ----

    @Test
    void preparer_ajoute_exactement_une_requete_de_lecture_des_feries_quel_que_soit_leur_nombre() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID patient = patient(sec, "Amel");
        Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        List<Long> parNombre = new ArrayList<>();
        int pose = 0;
        for (int cible : new int[] {0, 5, 50}) {
            while (pose < cible) {
                proprietaire().update("insert into jour_ferie (id, cabinet_id, jour, libelle, created_by) values (?, ?, ?::date, ?, ?)", UUID.randomUUID(),
                        cabinetA.id(), LocalDate.parse("2027-06-01").plusDays(pose).toString(), "Férié fictif", kineA.id());
                pose++;
            }
            // même requête sans le saut (aucune lecture des fériés) : l'écart d'ordres SQL est exactement la lecture des fériés
            Map<String, Object> sansSaut = serie10(patient);
            sansSaut.put("sauterJoursFeries", false);
            stats.clear();
            sec.post(SIMULATION, sansSaut).andExpect(status().isOk());
            long sans = stats.getPrepareStatementCount();
            stats.clear();
            sec.post(SIMULATION, serie10(patient)).andExpect(status().isOk());
            parNombre.add(stats.getPrepareStatementCount() - sans);
        }
        stats.setStatisticsEnabled(false);
        assertThat(parNombre).containsExactly(1L, 1L, 1L);
    }

    // ---- test 13 : aucun verrou sur jour_ferie ----

    @Test
    void POST_series_ne_prend_aucun_verrou_sur_jour_ferie_un_verrou_externe_ne_le_bloque_pas() throws Exception {
        ferie(KINE_A, "2026-12-09");
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID patient = patient(sec, "Amel");
        try (Connection verrou = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "kine_owner", "owner-test")) {
            verrou.setAutoCommit(false);
            verrou.createStatement().execute("select * from jour_ferie for update"); // verrou de ligne tenu pendant toute la requête
            CompletableFuture<Integer> appel = CompletableFuture.supplyAsync(() -> {
                try {
                    return creerSerie(sec, serie10(patient)).andReturn().getResponse().getStatus();
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
            assertThat(appel.get(15, TimeUnit.SECONDS)).isEqualTo(201); // une lecture avec FOR UPDATE aurait attendu le verrou
            verrou.rollback();
        }
    }

    // ---- test 11 : course ----

    @Test
    void rattrapage_de_course_une_serie_perdante_repond_409_sans_le_ferie_dans_les_conflits_et_rien_n_est_ecrit_en_double() throws Exception {
        ferie(KINE_A, "2026-12-09");
        UUID patient1 = patient(connecte(SECRETAIRE_A), "Amel");
        UUID patient2 = patient(connecte(SECRETAIRE_A), "Sami");
        ClientHttp un = connecte(SECRETAIRE_A);
        ClientHttp deux = connecte(KINE_A);
        List<String> corps = new ArrayList<>();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CyclicBarrier depart = new CyclicBarrier(2);
            List<Future<int[]>> futurs = new ArrayList<>();
            for (Object[] a : new Object[][] {{un, patient1}, {deux, patient2}}) {
                ClientHttp client = (ClientHttp) a[0];
                UUID patient = (UUID) a[1];
                futurs.add(pool.submit(() -> {
                    depart.await(10, TimeUnit.SECONDS);
                    var r = client.post(SERIES, serie10(patient)).andReturn().getResponse();
                    synchronized (corps) {
                        corps.add(r.getStatus() + "|" + r.getContentAsString());
                    }
                    return new int[] {r.getStatus()};
                }));
            }
            for (Future<int[]> f : futurs) f.get(60, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        List<String> statuts = corps.stream().map(c -> c.substring(0, 3)).toList();
        assertThat(statuts).containsExactlyInAnyOrder("201", "409");
        String perdant = corps.stream().filter(c -> c.startsWith("409")).findFirst().orElseThrow();
        assertThat(perdant).contains("CRENEAU_OCCUPE").doesNotContain("2026-12-09"); // le férié n'est pas un conflit
        assertThat(nombreRendezVous()).isEqualTo(10);
        assertThat(nombreSeries()).isEqualTo(1);
    }
}
