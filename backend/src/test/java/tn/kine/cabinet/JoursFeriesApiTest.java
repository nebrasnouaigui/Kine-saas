package tn.kine.cabinet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;
import tn.kine.audit.AuditAction;
import tn.kine.audit.service.AuditService;
import tn.kine.patient.PatientTestBase;
import tn.kine.support.ClientHttp;

/**
 * S3b-1 (plan tests 7, critères 1 à 9) : jours fériés du cabinet, création, doublon, courses, validations, suppression, audit, permissions,
 * période. Libellés et dates FICTIFS. 2026-12-16 est un mercredi.
 */
class JoursFeriesApiTest extends PatientTestBase {

    static final String API_JF = "/api/v1/cabinet/jours-feries";
    static final String KINE_A = "kine.a@a.example.test";
    static final String SECRETAIRE_A = "secretaire.a@a.example.test";

    @MockitoSpyBean AuditService audit;
    @Autowired TransactionTemplate tx;

    static Map<String, Object> ferie(Object jour, Object libelle) {
        Map<String, Object> m = new LinkedHashMap<>();
        if (jour != null) m.put("jour", jour);
        if (libelle != null) m.put("libelle", libelle);
        return m;
    }

    private UUID cree(ClientHttp c, String jour, String libelle) throws Exception {
        return UUID.fromString(lire(c.post(API_JF, ferie(jour, libelle)).andExpect(status().isCreated()), "$.id"));
    }

    private ResultActions liste(ClientHttp c, String from, String to) throws Exception {
        return c.get(API_JF + "?from=" + from + "&to=" + to);
    }

    // ---- critère 1 ----

    @Test
    void S3b_1_1_la_kine_ajoute_un_ferie_il_apparait_trie_et_le_journal_porte_jour_et_libelle_sans_patient() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        cree(kine, "2026-12-25", "Férié fictif B");
        ResultActions r = kine.post(API_JF, ferie("2026-12-16", "  Férié fictif A  "));
        r.andExpect(status().isCreated()).andExpect(jsonPath("$.id").isNotEmpty()).andExpect(jsonPath("$.jour").value("2026-12-16"))
                .andExpect(jsonPath("$.libelle").value("Férié fictif A")); // libellé rogné
        UUID id = UUID.fromString(lire(r, "$.id"));

        liste(kine, "2026-12-01", "2026-12-31").andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(id.toString())).andExpect(jsonPath("$[0].jour").value("2026-12-16"))
                .andExpect(jsonPath("$[1].jour").value("2026-12-25"));

        assertThat(compter("select count(*) from jour_ferie where cabinet_id = ? and created_by = ?", cabinetA.id(), kineA.id())).isEqualTo(2);
        assertThat(compterAudit(cabinetA.id(), "CREATE_JOUR_FERIE")).isEqualTo(2);
        Map<String, Object> ligne = proprietaire().queryForMap(
                "select ressource_type, ressource_id, patient_id, details->>'jour' as jour, details->>'libelle' as libelle, details::text as brut"
                        + " from audit_log where action = 'CREATE_JOUR_FERIE' and ressource_id = ?", id);
        assertThat(ligne.get("ressource_type")).isEqualTo("JOUR_FERIE");
        assertThat(ligne.get("patient_id")).isNull();
        assertThat(ligne.get("jour")).isEqualTo("2026-12-16");
        assertThat(ligne.get("libelle")).isEqualTo("Férié fictif A");
        assertThat(proprietaire().queryForObject("select count(*) from (select jsonb_object_keys(details) k from audit_log where ressource_id = ?) t", Integer.class, id))
                .isEqualTo(2); // exactement jour et libelle
    }

    @Test
    void la_lecture_est_sans_cache_et_non_auditee() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        cree(kine, "2026-12-16", "Férié fictif");
        int avant = idsAudit(cabinetA.id()).size();
        liste(kine, "2026-12-01", "2026-12-31").andExpect(status().isOk()).andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));
        assertThat(idsAudit(cabinetA.id())).hasSize(avant);
    }

    // ---- critère 2 ----

    @Test
    void S3b_1_2_un_doublon_de_date_est_refuse_en_409_sans_rien_ecrire_et_le_meme_jour_va_dans_un_autre_cabinet() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        cree(kine, "2026-12-16", "Férié fictif");
        kine.post(API_JF, ferie("2026-12-16", "Autre libellé")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("JOUR_FERIE_DEJA_EXISTANT"));
        assertThat(compter("select count(*) from jour_ferie where cabinet_id = ?", cabinetA.id())).isEqualTo(1);
        assertThat(compterAudit(cabinetA.id(), "CREATE_JOUR_FERIE")).isEqualTo(1);
        connecte("kine.b@b.example.test").post(API_JF, ferie("2026-12-16", "Férié fictif B")).andExpect(status().isCreated());
    }

    @Test
    void S3b_1_2_deux_creations_simultanees_de_la_meme_date_une_seule_reussit() throws Exception {
        for (int tour = 0; tour < 10; tour++) {
            String jour = java.time.LocalDate.parse("2027-01-04").plusDays(tour).toString();
            List<String> statuts = course(jour);
            assertThat(statuts).as("tour %d", tour).containsExactlyInAnyOrder("201", "409:JOUR_FERIE_DEJA_EXISTANT");
            assertThat(compter("select count(*) from jour_ferie where cabinet_id = ? and jour = ?::date", cabinetA.id(), jour)).isEqualTo(1);
        }
    }

    private List<String> course(String jour) throws Exception {
        ClientHttp un = connecte(KINE_A);
        ClientHttp deux = connecte(KINE_A);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CyclicBarrier depart = new CyclicBarrier(2);
            List<Future<String>> futurs = new ArrayList<>();
            for (ClientHttp c : List.of(un, deux)) {
                futurs.add(pool.submit(() -> {
                    depart.await(10, TimeUnit.SECONDS);
                    var reponse = c.post(API_JF, ferie(jour, "Férié fictif")).andReturn().getResponse();
                    return reponse.getStatus() == 201 ? "201"
                            : reponse.getStatus() + ":" + com.jayway.jsonpath.JsonPath.<String>read(reponse.getContentAsString(java.nio.charset.StandardCharsets.UTF_8), "$.code");
                }));
            }
            List<String> statuts = new ArrayList<>();
            for (Future<String> f : futurs) statuts.add(f.get(60, TimeUnit.SECONDS));
            return statuts;
        } finally {
            pool.shutdownNow();
        }
    }

    // ---- critère 3 ----

    @Test
    void S3b_1_3_validations_par_champ() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        kine.post(API_JF, ferie("2026-12-16", "")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("libelle")).andExpect(jsonPath("$.errors[0].code").value("REQUIRED"));
        kine.post(API_JF, ferie("2026-12-16", "    ")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("libelle"));
        kine.post(API_JF, ferie("2026-12-16", null)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].code").value("REQUIRED"));
        kine.post(API_JF, ferie("2026-12-16", "x".repeat(81))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("libelle")).andExpect(jsonPath("$.errors[0].code").value("INVALID_LENGTH"));
        kine.post(API_JF, ferie(null, "Férié fictif")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("jour")).andExpect(jsonPath("$.errors[0].code").value("REQUIRED"));
        kine.post(API_JF, ferie("16/12/2026", "Férié fictif")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("jour")).andExpect(jsonPath("$.errors[0].code").value("INVALID_FORMAT"));
        kine.post(API_JF, ferie("1999-12-31", "Férié fictif")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("jour")).andExpect(jsonPath("$.errors[0].code").value("OUT_OF_RANGE"));
        kine.post(API_JF, ferie("2101-01-01", "Férié fictif")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].code").value("OUT_OF_RANGE"));
        kine.post(API_JF, ferie("2026-12-16", "x".repeat(80))).andExpect(status().isCreated());
        assertThat(compter("select count(*) from jour_ferie")).isEqualTo(1);
    }

    @Test
    void S3b_1_3_les_deux_champs_invalides_donnent_deux_erreurs() throws Exception {
        connecte(KINE_A).post(API_JF, ferie(null, "")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors", hasSize(2)));
    }

    @Test
    void S3b_1_3_un_libelle_en_arabe_de_40_caracteres_est_accepte_et_relu_a_l_identique() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        String arabe = "عطلة".repeat(10); // 40 caractères, texte fictif
        cree(kine, "2026-12-16", arabe);
        liste(kine, "2026-12-01", "2026-12-31").andExpect(jsonPath("$[0].libelle").value(arabe));
        assertThat(sql("select libelle from jour_ferie")).isEqualTo(arabe);
        String arabe80 = "ع".repeat(80);
        cree(kine, "2026-12-17", arabe80);
    }

    // ---- critère 4 ----

    @Test
    void S3b_1_4_la_suppression_est_physique_auditee_et_la_deuxieme_donne_404() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID id = cree(kine, "2026-12-16", "Férié fictif");
        kine.delete(API_JF + "/" + id).andExpect(status().isNoContent());
        assertThat(compter("select count(*) from jour_ferie")).isZero();
        liste(kine, "2026-12-01", "2026-12-31").andExpect(jsonPath("$", hasSize(0)));
        assertThat(compterAudit(cabinetA.id(), "DELETE_JOUR_FERIE")).isEqualTo(1);
        Map<String, Object> ligne = proprietaire().queryForMap("select ressource_type, ressource_id, patient_id, details->>'jour' as jour,"
                + " details->>'libelle' as libelle from audit_log where action = 'DELETE_JOUR_FERIE'");
        assertThat(ligne.get("ressource_type")).isEqualTo("JOUR_FERIE");
        assertThat(ligne.get("ressource_id")).isEqualTo(id);
        assertThat(ligne.get("patient_id")).isNull();
        assertThat(ligne.get("jour")).isEqualTo("2026-12-16");
        assertThat(ligne.get("libelle")).isEqualTo("Férié fictif");
        kine.delete(API_JF + "/" + id).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE"));
        assertThat(compterAudit(cabinetA.id(), "DELETE_JOUR_FERIE")).isEqualTo(1);
    }

    @Test
    void on_peut_recreer_une_date_apres_suppression() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        kine.delete(API_JF + "/" + cree(kine, "2026-12-16", "Libellé erroné")).andExpect(status().isNoContent());
        cree(kine, "2026-12-16", "Libellé corrigé");
        assertThat(sql("select libelle from jour_ferie")).isEqualTo("Libellé corrigé");
    }

    @Test
    void il_n_existe_ni_put_ni_patch() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID id = cree(kine, "2026-12-16", "Férié fictif");
        kine.put(API_JF + "/" + id, ferie("2026-12-17", "x")).andExpect(status().isMethodNotAllowed());
        kine.patch(API_JF + "/" + id, ferie("2026-12-17", "x")).andExpect(status().isMethodNotAllowed());
        assertThat(sql("select jour::text from jour_ferie")).isEqualTo("2026-12-16");
    }

    // ---- critère 5 : permissions ----

    @Test
    void S3b_1_5_la_secretaire_lit_mais_ne_peut_ni_ajouter_ni_supprimer() throws Exception {
        UUID id = cree(connecte(KINE_A), "2026-12-16", "Férié fictif");
        ClientHttp sec = connecte(SECRETAIRE_A);
        liste(sec, "2026-12-01", "2026-12-31").andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        sec.post(API_JF, ferie("2026-12-17", "Férié fictif")).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
        sec.delete(API_JF + "/" + id).andExpect(status().isForbidden());
        assertThat(compter("select count(*) from jour_ferie")).isEqualTo(1);
        assertThat(compterAudit(cabinetA.id(), "DELETE_JOUR_FERIE")).isZero();
    }

    @Test
    void S3b_1_5_non_authentifie_401() throws Exception {
        ClientHttp anonyme = client();
        anonyme.get(API_JF + "?from=2026-12-01&to=2026-12-31").andExpect(status().isUnauthorized());
        ClientHttp kine = connecte(KINE_A);
        UUID id = cree(kine, "2026-12-16", "Férié fictif");
        ClientHttp sansSession = client();
        sansSession.get("/api/v1/config"); // pose le jeton CSRF sans session
        sansSession.post(API_JF, ferie("2026-12-17", "x")).andExpect(status().isUnauthorized());
        sansSession.delete(API_JF + "/" + id).andExpect(status().isUnauthorized());
        assertThat(compter("select count(*) from jour_ferie")).isEqualTo(1);
    }

    // ---- critère 8 : période ----

    @Test
    void S3b_1_8_periode_invalide_400() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        cree(kine, "2026-12-16", "Férié fictif");
        liste(kine, "2026-12-31", "2026-12-01").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("to"))
                .andExpect(jsonPath("$.errors[0].code").value("OUT_OF_RANGE"));
        liste(kine, "2026-01-01", "2027-01-03").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("to")); // 367 jours d'écart
        liste(kine, "2026-01-01", "2027-01-02").andExpect(status().isOk()); // 366 jours d'écart : accepté
        kine.get(API_JF + "?from=2026-12-01").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("to"))
                .andExpect(jsonPath("$.errors[0].code").value("REQUIRED"));
        kine.get(API_JF + "?from=pas-une-date&to=2026-12-31").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].code").value("INVALID_FORMAT"));
    }

    @Test
    void les_bornes_de_la_periode_sont_incluses() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        cree(kine, "2026-12-01", "Début");
        cree(kine, "2026-12-31", "Fin");
        cree(kine, "2027-01-01", "Hors");
        liste(kine, "2026-12-01", "2026-12-31").andExpect(jsonPath("$", hasSize(2)));
    }

    // ---- critère 9 : échec fermé ----

    private void echouerSur(AuditAction action) {
        tx.executeWithoutResult(s -> doThrow(new IllegalStateException("audit en panne")).when(audit).enregistrer(eq(action), any(), any(), any(), any()));
    }

    @Test
    void S3b_1_9_si_l_audit_echoue_l_ajout_et_la_suppression_echouent_sans_rien_changer() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID id = cree(kine, "2026-12-16", "Férié fictif");
        echouerSur(AuditAction.CREATE_JOUR_FERIE);
        kine.post(API_JF, ferie("2026-12-17", "Autre")).andExpect(status().isInternalServerError());
        assertThat(compter("select count(*) from jour_ferie")).isEqualTo(1);
        echouerSur(AuditAction.DELETE_JOUR_FERIE);
        kine.delete(API_JF + "/" + id).andExpect(status().isInternalServerError());
        assertThat(compter("select count(*) from jour_ferie where id = ?", id)).isEqualTo(1);
    }

    // ---- aucune donnée de santé ni de patient dans le journal ----

    @Test
    void le_journal_des_jours_feries_ne_contient_aucun_patient() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        patient(kine);
        kine.delete(API_JF + "/" + cree(kine, "2026-12-16", "Férié fictif")).andExpect(status().isNoContent());
        assertThat(compter("select count(*) from audit_log where action in ('CREATE_JOUR_FERIE','DELETE_JOUR_FERIE') and patient_id is not null")).isZero();
        assertThat(sql("select string_agg(details::text, ' ') from audit_log where action in ('CREATE_JOUR_FERIE','DELETE_JOUR_FERIE')"))
                .doesNotContain("Fictif").doesNotContain("Amel");
    }

    private UUID patient(ClientHttp c) throws Exception {
        return creer(c, corps("Fictif", "Amel"));
    }

    private String sql(String requete, Object... args) {
        return proprietaire().queryForObject(requete, String.class, args);
    }
}
