package tn.kine.rendezvous;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.ClientHttp;
import tn.kine.utilisateur.service.UtilisateurInfo;

/** Création et simulation de séries (plan S3, tests 5, 6, 11, 12, 15, 16, 21, 25, 27). Deux cabinets, patients fictifs. */
class SerieApiTest extends AgendaTestBase {

    private static final String SIMULATION = "/api/v1/series/simulation";

    // ---- S3-1 ----

    @Test
    void S3_1_dix_seances_lundi_mercredi_vendredi_creees_visibles_et_auditees_avec_praticien_deduit() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID patient = patient(sec, "Amel");

        ResultActions r = creerSerie(sec, serie(patient, 10, LUN_MER_VEN, "09:00", "2026-12-07"));
        r.andExpect(status().isCreated())
                .andExpect(jsonPath("$.serieId").isNotEmpty())
                .andExpect(jsonPath("$.dureeMinutes").value(30))
                .andExpect(jsonPath("$.rendezVous", hasSize(10)))
                .andExpect(jsonPath("$.datesSautees", hasSize(0)))
                .andExpect(jsonPath("$.rendezVous[0].debut").value("2026-12-07T08:00:00Z"))
                .andExpect(jsonPath("$.rendezVous[0].fin").value("2026-12-07T08:30:00Z"))
                .andExpect(jsonPath("$.rendezVous[0].dureeMinutes").value(30))
                .andExpect(jsonPath("$.rendezVous[9].debut").value("2026-12-28T08:00:00Z"))
                .andExpect(jsonPath("$.rendezVous[*].statut", everyItem(is("PLANIFIE"))))
                .andExpect(jsonPath("$.rendezVous[0].praticien.id").value(kineA.id().toString()))
                .andExpect(jsonPath("$.rendezVous[0].patient.id").value(patient.toString()))
                .andExpect(jsonPath("$.rendezVous[0].patient.nom").value("Fictif"))
                .andExpect(jsonPath("$.rendezVous[0].patient.prenom").value("Amel"));
        String serieId = lire(r, "$.serieId");
        assertThat(compter("select count(*) from rendez_vous where serie_id = ?::uuid and cabinet_id = ?", serieId, cabinetA.id())).isEqualTo(10);

        liste(sec, "2026-12-07", "2026-12-31").andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(10)))
                .andExpect(jsonPath("$[0].serieId").value(serieId));

        assertThat(compterAudit(cabinetA.id(), "CREATE_SERIE")).isEqualTo(1);
        assertThat(sql("select details->>'nombre' from audit_log where action = 'CREATE_SERIE'")).isEqualTo("10");
        assertThat(sql("select details->>'dureeMinutes' from audit_log where action = 'CREATE_SERIE'")).isEqualTo("30");
        assertThat(sql("select details->>'praticienId' from audit_log where action = 'CREATE_SERIE'")).isEqualTo(kineA.id().toString());
        assertThat(sql("select details->>'serieId' from audit_log where action = 'CREATE_SERIE'")).isEqualTo(serieId);
        assertThat(sql("select patient_id::text from audit_log where action = 'CREATE_SERIE'")).isEqualTo(patient.toString());
        // jamais de nom de patient dans le journal
        assertThat(sql("select details::text from audit_log where action = 'CREATE_SERIE'")).doesNotContain("Fictif").doesNotContain("Amel");
    }

    // ---- S3-2 : conflits ----

    @Test
    void S3_2_simulation_marque_le_conflit_et_ecrit_rien() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID p1 = patient(sec, "Amel");
        UUID p2 = patient(sec, "Sami");
        rendezVousUnique(sec, p2, "2026-12-09", "09:00", null); // mercredi 09:00 déjà pris
        int avant = nombreRendezVous();

        sec.post(SIMULATION, serie(p1, 10, LUN_MER_VEN, "09:00", "2026-12-07")).andExpect(status().isOk())
                .andExpect(jsonPath("$.nombreConflits").value(1))
                .andExpect(jsonPath("$.dureeMinutes").value(30))
                .andExpect(jsonPath("$.praticien.id").value(kineA.id().toString()))
                .andExpect(jsonPath("$.occurrences", hasSize(10)))
                .andExpect(jsonPath("$.occurrences[0].conflit").value(false))
                .andExpect(jsonPath("$.occurrences[1].debut").value("2026-12-09T08:00:00Z"))
                .andExpect(jsonPath("$.occurrences[1].conflit").value(true));
        assertThat(nombreRendezVous()).isEqualTo(avant);
        assertThat(nombreSeries()).isEqualTo(1);
    }

    @Test
    void S3_2_creation_par_defaut_refuse_409_liste_la_date_et_ne_cree_aucune_ligne() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID p1 = patient(sec, "Amel");
        UUID p2 = patient(sec, "Sami");
        rendezVousUnique(sec, p2, "2026-12-09", "09:00", null);

        creerSerie(sec, serie(p1, 10, LUN_MER_VEN, "09:00", "2026-12-07")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CRENEAU_OCCUPE"))
                .andExpect(jsonPath("$.conflits", hasSize(1)))
                .andExpect(jsonPath("$.conflits[0].debut").value("2026-12-09T08:00:00Z"))
                .andExpect(jsonPath("$.conflits[0].fin").value("2026-12-09T08:30:00Z"))
                .andExpect(jsonPath("$.conflits[0].conflit").value(true));
        assertThat(nombreRendezVous()).isEqualTo(1);
        assertThat(nombreSeries()).isEqualTo(1);
        assertThat(compterAudit(cabinetA.id(), "CREATE_SERIE")).isEqualTo(1); // seule la série du rendez-vous initial

        // refus explicite : même résultat
        Map<String, Object> explicite = serie(p1, 10, LUN_MER_VEN, "09:00", "2026-12-07");
        explicite.put("surConflit", "REFUSER");
        creerSerie(sec, explicite).andExpect(status().isConflict());
    }

    @Test
    void S3_2_sauter_cree_neuf_seances_et_liste_la_date_sautee() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID p1 = patient(sec, "Amel");
        UUID p2 = patient(sec, "Sami");
        rendezVousUnique(sec, p2, "2026-12-09", "09:00", null);

        Map<String, Object> corps = serie(p1, 10, LUN_MER_VEN, "09:00", "2026-12-07");
        corps.put("surConflit", "SAUTER");
        creerSerie(sec, corps).andExpect(status().isCreated())
                .andExpect(jsonPath("$.rendezVous", hasSize(9)))
                .andExpect(jsonPath("$.datesSautees", hasSize(1)))
                .andExpect(jsonPath("$.datesSautees[0].debut").value("2026-12-09T08:00:00Z"))
                .andExpect(jsonPath("$.datesSautees[0].conflit").value(true));
        assertThat(nombreRendezVous()).isEqualTo(10); // 1 existant + 9
        assertThat(sql("select details->>'nombre' from audit_log where action = 'CREATE_SERIE' order by occurred_at desc limit 1")).isEqualTo("9");
    }

    @Test
    void course_entre_verification_et_ecriture_la_contrainte_d_exclusion_donne_409_et_rollback_complet() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID p1 = patient(sec, "Amel");
        UUID p2 = patient(sec, "Sami");
        Map<String, Object> corps = serie(p1, 10, LUN_MER_VEN, "09:00", "2026-12-07");

        try (Connection concurrente = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "kine_owner", "owner-test")) {
            concurrente.setAutoCommit(false);
            // Rendez-vous concurrent du mercredi 09:00, pas encore validé : la vérification Java ne peut pas le voir.
            try (PreparedStatement ps = concurrente.prepareStatement("insert into rendez_vous(id, cabinet_id, patient_id, praticien_id, debut, fin, statut)"
                    + " values (?, ?, ?, ?, ?, ?, 'PLANIFIE')")) {
                ps.setObject(1, UUID.randomUUID());
                ps.setObject(2, cabinetA.id());
                ps.setObject(3, p2);
                ps.setObject(4, kineA.id());
                ps.setObject(5, OffsetDateTime.parse("2026-12-09T08:00:00Z"));
                ps.setObject(6, OffsetDateTime.parse("2026-12-09T08:30:00Z"));
                ps.executeUpdate();
            }
            CompletableFuture<ResultActions> requete = CompletableFuture.supplyAsync(() -> {
                try {
                    return creerSerie(sec, corps);
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
            // la requête bloque sur l'insertion du 9 décembre, en attente de la transaction concurrente
            // le superutilisateur de l'image voit les sessions du rôle applicatif (le propriétaire du schéma ne les voit pas)
            JdbcTemplate supervision = new JdbcTemplate(new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword()));
            long limite = System.currentTimeMillis() + 15_000;
            while (supervision.queryForObject("select count(*) from pg_stat_activity where datname = current_database() and wait_event_type = 'Lock'", Integer.class) == 0) {
                assertThat(System.currentTimeMillis()).as("la requête doit attendre le verrou (terminée : " + requete.isDone() + ")").isLessThan(limite);
                Thread.sleep(50);
            }
            concurrente.commit();
            requete.get(20, TimeUnit.SECONDS).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CRENEAU_OCCUPE"))
                    .andExpect(jsonPath("$.conflits", hasSize(1)))
                    .andExpect(jsonPath("$.conflits[0].debut").value("2026-12-09T08:00:00Z"));
        }
        assertThat(nombreRendezVous()).as("seul le rendez-vous concurrent subsiste").isEqualTo(1);
        assertThat(nombreSeries()).as("la série est annulée avec ses rendez-vous").isZero();
        assertThat(compterAudit(cabinetA.id(), "CREATE_SERIE")).isZero();
    }

    // ---- durées (S3-11, 12, 16) ----

    @Test
    void S3_11_sans_duree_chaque_rendez_vous_prend_la_duree_du_cabinet_30_puis_45() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patient(kine, "Amel");
        creerSerie(kine, serie(patient, 3, LUN_MER_VEN, "09:00", "2026-12-07")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.dureeMinutes").value(30))
                .andExpect(jsonPath("$.rendezVous[*].dureeMinutes", contains(30, 30, 30)));

        kine.patch("/api/v1/cabinet/parametres", Map.of("dureeSeanceDefautMinutes", 45)).andExpect(status().isOk());
        creerSerie(kine, serie(patient, 3, LUN_MER_VEN, "11:00", "2026-12-07")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.dureeMinutes").value(45))
                .andExpect(jsonPath("$.rendezVous[*].dureeMinutes", contains(45, 45, 45)))
                .andExpect(jsonPath("$.rendezVous[0].fin").value("2026-12-07T10:45:00Z"));
    }

    @Test
    void S3_12_serie_a_45_minutes_puis_defaut_a_20_les_series_existantes_restent_inchangees() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patient(kine, "Amel");
        Map<String, Object> corps = serie(patient, 4, LUN_MER_VEN, "09:00", "2026-12-07");
        corps.put("dureeMinutes", 45);
        creerSerie(kine, corps).andExpect(status().isCreated()).andExpect(jsonPath("$.dureeMinutes").value(45))
                .andExpect(jsonPath("$.rendezVous[*].dureeMinutes", contains(45, 45, 45, 45)))
                .andExpect(jsonPath("$.rendezVous[1].fin").value("2026-12-09T08:45:00Z"));
        assertThat(sql("select string_agg(distinct (extract(epoch from fin - debut) / 60)::int::text, ',') from rendez_vous")).isEqualTo("45");
        assertThat(sql("select duree_minutes::text from serie_seances")).isEqualTo("45");

        kine.patch("/api/v1/cabinet/parametres", Map.of("dureeSeanceDefautMinutes", 20)).andExpect(status().isOk());

        // existant INCHANGÉ (lu en SQL)
        assertThat(sql("select string_agg(distinct (extract(epoch from fin - debut) / 60)::int::text, ',') from rendez_vous")).isEqualTo("45");
        assertThat(sql("select duree_minutes::text from serie_seances")).isEqualTo("45");
        // une nouvelle série sans durée prend 20
        creerSerie(kine, serie(patient, 2, LUN_MER_VEN, "14:00", "2026-12-07")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.dureeMinutes").value(20)).andExpect(jsonPath("$.rendezVous[*].dureeMinutes", contains(20, 20)));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -10, 4, 481})
    void S3_16_duree_hors_bornes_400_OUT_OF_RANGE_sur_dureeMinutes_en_creation_et_en_simulation(int minutes) throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID patient = patient(sec, "Amel");
        Map<String, Object> corps = serie(patient, 3, LUN_MER_VEN, "09:00", "2026-12-07");
        corps.put("dureeMinutes", minutes);
        for (String url : List.of(SERIES, SIMULATION)) {
            sec.post(url, corps).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.errors", hasSize(1)))
                    .andExpect(jsonPath("$.errors[0].field").value("dureeMinutes"))
                    .andExpect(jsonPath("$.errors[0].code").value("OUT_OF_RANGE"));
        }
        assertThat(nombreRendezVous()).isZero();
        assertThat(nombreSeries()).isZero();
    }

    @Test
    void S3_16_bornes_5_et_480_acceptees() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID patient = patient(sec, "Amel");
        Map<String, Object> court = serie(patient, 1, "MONDAY", "08:00", "2026-12-07");
        court.put("dureeMinutes", 5);
        creerSerie(sec, court).andExpect(status().isCreated()).andExpect(jsonPath("$.rendezVous[0].dureeMinutes").value(5));
        Map<String, Object> long_ = serie(patient, 1, "TUESDAY", "08:00", "2026-12-08");
        long_.put("dureeMinutes", 480);
        creerSerie(sec, long_).andExpect(status().isCreated()).andExpect(jsonPath("$.rendezVous[0].dureeMinutes").value(480));
    }

    @Test
    void validation_des_autres_champs_un_message_par_champ() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID patient = patient(sec, "Amel");
        for (int nombre : new int[] {0, 31}) {
            creerSerie(sec, serie(patient, nombre, LUN_MER_VEN, "09:00", "2026-12-07")).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("nombre")).andExpect(jsonPath("$.errors[0].code").value("OUT_OF_RANGE"));
        }
        Map<String, Object> sansJours = serie(patient, 3, LUN_MER_VEN, "09:00", "2026-12-07");
        sansJours.put("joursSemaine", List.of());
        creerSerie(sec, sansJours).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("joursSemaine")).andExpect(jsonPath("$.errors[0].code").value("REQUIRED"));
        Map<String, Object> sansHeure = serie(patient, 3, LUN_MER_VEN, "09:00", "2026-12-07");
        sansHeure.remove("heureDebut");
        sansHeure.remove("dateDebut");
        creerSerie(sec, sansHeure).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors", hasSize(2)));
        Map<String, Object> jourInconnu = serie(patient, 3, LUN_MER_VEN, "09:00", "2026-12-07");
        jourInconnu.put("joursSemaine", List.of("FUNDAY"));
        creerSerie(sec, jourInconnu).andExpect(status().isBadRequest());
        assertThat(nombreRendezVous()).isZero();
    }

    @Test
    void patient_inconnu_ou_archive_donne_404_et_rien_n_est_cree() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        creerSerie(sec, serie(UUID.randomUUID(), 3, LUN_MER_VEN, "09:00", "2026-12-07")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE"));
        UUID archive = patient(sec, "Amel");
        proprietaire().update("update patient set archive_le = now() where id = ?", archive);
        creerSerie(sec, serie(archive, 3, LUN_MER_VEN, "09:00", "2026-12-07")).andExpect(status().isNotFound());
        assertThat(nombreSeries()).isZero();
    }

    // ---- S3-15 : série sans PEC ----

    @Test
    void S3_15_serie_de_dix_sans_PEC_aucun_compteur_pec_nul_dans_la_reponse() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID horsCnam = patient(sec, "Exemple");
        ResultActions r = creerSerie(sec, serie(horsCnam, 10, LUN_MER_VEN, "11:00", "2026-12-07"));
        r.andExpect(status().isCreated()).andExpect(jsonPath("$.rendezVous", hasSize(10)));
        String corps = json(r);
        // S4 : « pec » est nul et « horsAccord » faux pour un patient sans PEC ; aucun compteur
        assertThat(corps).contains("\"pec\":null").contains("\"horsAccord\":false").doesNotContain("restantes").doesNotContain("pecId");
    }

    // ---- multi-praticiens (ADR-020) ----

    @Test
    void S3_25_secretaire_avec_deux_kines_actifs_sans_praticienId_400_REQUIRED_le_kine_agit_a_son_nom() throws Exception {
        UtilisateurInfo second = secondKineA();
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID patient = patient(sec, "Amel");

        creerSerie(sec, serie(patient, 3, LUN_MER_VEN, "09:00", "2026-12-07")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("praticienId")).andExpect(jsonPath("$.errors[0].code").value("REQUIRED"));
        sec.post(SIMULATION, serie(patient, 3, LUN_MER_VEN, "09:00", "2026-12-07")).andExpect(status().isBadRequest());
        assertThat(nombreSeries()).isZero();

        // le second KINE (acteur KINE sans praticienId) : à son nom
        creerSerie(connecte("kine2.a@a.example.test"), serie(patient, 3, LUN_MER_VEN, "09:00", "2026-12-07")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.rendezVous[0].praticien.id").value(second.id().toString()));
        // l'autre KINE aussi : à son nom, et pas de conflit avec l'agenda du second
        creerSerie(connecte(KINE_A), serie(patient, 3, LUN_MER_VEN, "09:00", "2026-12-07")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.rendezVous[0].praticien.id").value(kineA.id().toString()));
    }

    @Test
    void praticienId_explicite_valide_ou_invalide() throws Exception {
        UtilisateurInfo second = secondKineA();
        UtilisateurInfo inactif = kineInactifA();
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID patient = patient(sec, "Amel");

        Map<String, Object> corps = serie(patient, 2, LUN_MER_VEN, "09:00", "2026-12-07");
        corps.put("praticienId", second.id().toString());
        creerSerie(sec, corps).andExpect(status().isCreated()).andExpect(jsonPath("$.rendezVous[0].praticien.id").value(second.id().toString()))
                .andExpect(jsonPath("$.rendezVous[0].praticien.nom").value("Imaginaire"));
        assertThat(sql("select praticien_id::text from serie_seances")).isEqualTo(second.id().toString());

        for (UUID invalide : List.of(inactif.id(), secretaireA.id(), kineB.id(), UUID.randomUUID())) {
            corps.put("praticienId", invalide.toString());
            creerSerie(sec, corps).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.errors[0].field").value("praticienId")).andExpect(jsonPath("$.errors[0].code").value("PRATICIEN_INVALIDE"));
        }
        assertThat(nombreSeries()).isEqualTo(1);
    }

    @Test
    void S3_21_meme_creneau_chez_deux_praticiens_accepte_meme_praticien_refuse_et_la_simulation_ne_marque_que_le_praticien_demande() throws Exception {
        UtilisateurInfo second = secondKineA();
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID p1 = patient(sec, "Amel");
        UUID p2 = patient(sec, "Sami");
        rendezVousUnique(sec, p1, kineA.id(), "2026-12-09", "09:00", null);

        // autre praticien : accepté
        UUID chezSecond = rendezVousUnique(sec, p2, second.id(), "2026-12-09", "09:00", null);
        assertThat(chezSecond).isNotNull();
        // même praticien : 409
        Map<String, Object> encore = serie(p2, 1, "WEDNESDAY", "09:00", "2026-12-09");
        encore.put("praticienId", kineA.id().toString());
        creerSerie(sec, encore).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CRENEAU_OCCUPE"));

        // simulation : le conflit dépend du praticien demandé
        sec.post(SIMULATION, encore).andExpect(jsonPath("$.nombreConflits").value(1));
        encore.put("praticienId", second.id().toString());
        sec.post(SIMULATION, encore).andExpect(jsonPath("$.nombreConflits").value(1)); // le second est aussi occupé à 09:00
        Map<String, Object> libre = serie(p2, 1, "WEDNESDAY", "10:00", "2026-12-09");
        libre.put("praticienId", second.id().toString());
        sec.post(SIMULATION, libre).andExpect(jsonPath("$.nombreConflits").value(0));
    }

    @Test
    void patient_simultane_chez_deux_praticiens_est_accepte() throws Exception {
        UtilisateurInfo second = secondKineA();
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID patient = patient(sec, "Amel");
        // cas non traité volontairement (ADR-020 point 5) : documenté par ce test, pas de seconde contrainte
        rendezVousUnique(sec, patient, kineA.id(), "2026-12-09", "09:00", null);
        rendezVousUnique(sec, patient, second.id(), "2026-12-09", "09:00", null);
        assertThat(compter("select count(*) from rendez_vous where patient_id = ?", patient)).isEqualTo(2);
    }

    // ---- conflit adjacent par la création (S3-14) ----

    @Test
    void S3_14_rendez_vous_09h_09h45_creer_a_09h30_de_30_minutes_409_a_09h45_201() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID p1 = patient(sec, "Amel");
        UUID p2 = patient(sec, "Sami");
        rendezVousUnique(sec, p1, "2026-12-09", "09:00", 45);

        Map<String, Object> a0930 = serie(p2, 1, "WEDNESDAY", "09:30", "2026-12-09");
        a0930.put("dureeMinutes", 30);
        creerSerie(sec, a0930).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CRENEAU_OCCUPE"));
        Map<String, Object> a0945 = serie(p2, 1, "WEDNESDAY", "09:45", "2026-12-09");
        a0945.put("dureeMinutes", 30);
        creerSerie(sec, a0945).andExpect(status().isCreated());
    }

    @Test
    void S3_14_la_meme_serie_a_45_minutes_entre_en_conflit_avec_un_rendez_vous_adjacent_de_09h30_pas_a_30_minutes() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID p1 = patient(sec, "Amel");
        UUID p2 = patient(sec, "Sami");
        rendezVousUnique(sec, p2, "2026-12-09", "09:30", 30);

        creerSerie(sec, serie(p1, 3, LUN_MER_VEN, "09:00", "2026-12-07")).andExpect(status().isCreated()); // 30 min : adjacent, aucun conflit
        UUID p3 = patient(sec, "Leila");
        Map<String, Object> a45 = serie(p3, 3, LUN_MER_VEN, "09:00", "2026-12-14");
        a45.put("dureeMinutes", 45);
        creerSerie(sec, a45).andExpect(status().isCreated()); // semaines suivantes : libre
        Map<String, Object> encore = serie(p3, 1, "WEDNESDAY", "09:00", "2026-12-09");
        encore.put("dureeMinutes", 45);
        sec.post(SIMULATION, encore).andExpect(jsonPath("$.nombreConflits").value(1)); // chevauche 09:30-10:00
        assertThat(nombreRendezVous()).isEqualTo(7);
    }
}
