package tn.kine.patient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/** Story S2, critère 4 : consentement (date, version du texte, utilisateur), retrait, historique conservé. Données FICTIVES. */
class ConsentementApiTest extends PatientTestBase {

    private static final Map<String, Object> TEXTE = Map.of("versionTexte", "2026-11-BROUILLON");

    private String consentements(UUID patient) {
        return String.valueOf(proprietaire().queryForList("select version_texte, retire_le is not null as retire from consentement where patient_id = ?"
                + " order by recueilli_le, id", patient));
    }

    @Test
    void s2_4_une_fiche_sans_consentement_l_indique_puis_l_enregistrement_stocke_date_version_et_utilisateur() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID id = creer(secretaire, corps("Fictif", "Amel"));
        horloge.fixer(instant("2026-11-15T09:30:00Z"));

        secretaire.get(API + "/" + id).andExpect(jsonPath("$.consentementRecueilli").value(false)).andExpect(jsonPath("$.consentement").value(nullValue()));
        secretaire.post(API + "/" + id + "/consentements", TEXTE).andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.versionTexte").value("2026-11-BROUILLON"))
                .andExpect(jsonPath("$.recueilliLe").value(org.hamcrest.Matchers.startsWith("2026-11-15T09:30:00")))
                .andExpect(jsonPath("$.recueilliParId").value(secretaireA.id().toString()))
                .andExpect(jsonPath("$.recueilliParNom").value("Secretaire A"))
                .andExpect(jsonPath("$.retireLe").value(nullValue()));

        secretaire.get(API + "/" + id).andExpect(jsonPath("$.consentementRecueilli").value(true))
                .andExpect(jsonPath("$.consentement.versionTexte").value("2026-11-BROUILLON"))
                .andExpect(jsonPath("$.consentement.recueilliParNom").value("Secretaire A"));
        secretaire.get(API + "?q=fictif").andExpect(jsonPath("$.content[0].consentementRecueilli").value(true));

        assertThat(proprietaire().queryForObject("select recueilli_par from consentement where patient_id = ?", UUID.class, id)).isEqualTo(secretaireA.id());
        assertThat(proprietaire().queryForObject("select cabinet_id from consentement where patient_id = ?", UUID.class, id)).isEqualTo(cabinetA.id());
        assertThat(compter("select count(*) from audit_log where cabinet_id = ? and action = 'CREATE_CONSENTEMENT' and patient_id = ?"
                + " and ressource_type = 'CONSENTEMENT' and utilisateur_id = ?", cabinetA.id(), id, secretaireA.id())).isEqualTo(1);
    }

    @Test
    void s2_4_la_version_du_texte_est_obligatoire_et_bornee_et_le_patient_doit_exister() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID id = creer(secretaire, corps("Fictif", "Amel"));

        secretaire.post(API + "/" + id + "/consentements", Map.of()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("versionTexte")).andExpect(jsonPath("$.errors[0].code").value("REQUIRED"));
        secretaire.post(API + "/" + id + "/consentements", Map.of("versionTexte", "  ")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].code").value("REQUIRED"));
        secretaire.post(API + "/" + id + "/consentements", Map.of("versionTexte", "v".repeat(41))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].code").value("INVALID_LENGTH"));
        secretaire.post(API + "/" + UUID.randomUUID() + "/consentements", TEXTE).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE"));
        assertThat(compter("select count(*) from consentement")).isZero();
    }

    @Test
    void s2_4_le_retrait_remet_l_indicateur_a_faux_et_conserve_l_historique() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        ClientHttp kine = connecte("kine.a@a.example.test");
        UUID id = creer(secretaire, corps("Fictif", "Amel"));
        horloge.fixer(instant("2026-11-15T09:30:00Z"));
        secretaire.post(API + "/" + id + "/consentements", TEXTE).andExpect(status().isCreated());
        horloge.fixer(instant("2026-11-16T09:30:00Z"));

        kine.delete(API + "/" + id + "/consentements/courant").andExpect(status().isNoContent()).andExpect(content().string(""));

        // décision CEO 1 : après retrait, le dernier consentement est renvoyé avec retireLe renseigné (pas null) ; l'indicateur est faux
        kine.get(API + "/" + id).andExpect(jsonPath("$.consentementRecueilli").value(false))
                .andExpect(jsonPath("$.consentement.versionTexte").value("2026-11-BROUILLON"))
                .andExpect(jsonPath("$.consentement.retireLe").value(org.hamcrest.Matchers.startsWith("2026-11-16T09:30:00")));
        assertThat(compter("select count(*) from consentement where patient_id = ?", id)).isEqualTo(1); // l'historique est conservé
        assertThat(proprietaire().queryForObject("select retire_par from consentement where patient_id = ?", UUID.class, id)).isEqualTo(kineA.id());
        assertThat(proprietaire().queryForObject("select retire_le is not null from consentement where patient_id = ?", Boolean.class, id)).isTrue();
        assertThat(compter("select count(*) from audit_log where cabinet_id = ? and action = 'UPDATE_CONSENTEMENT' and patient_id = ?"
                + " and ressource_type = 'CONSENTEMENT' and utilisateur_id = ?", cabinetA.id(), id, kineA.id())).isEqualTo(1);

        // un nouveau consentement après retrait : deux lignes, une seule active
        horloge.fixer(instant("2026-11-17T09:30:00Z"));
        kine.post(API + "/" + id + "/consentements", TEXTE).andExpect(status().isCreated());
        assertThat(compter("select count(*) from consentement where patient_id = ?", id)).isEqualTo(2);
        assertThat(compter("select count(*) from consentement where patient_id = ? and retire_le is null", id)).isEqualTo(1);
        kine.get(API + "/" + id).andExpect(jsonPath("$.consentementRecueilli").value(true));
    }

    @Test
    void s2_4_retirer_sans_consentement_courant_donne_404() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID id = creer(secretaire, corps("Fictif", "Amel"));

        secretaire.delete(API + "/" + id + "/consentements/courant").andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE"));
        secretaire.delete(API + "/" + UUID.randomUUID() + "/consentements/courant").andExpect(status().isNotFound());
        assertThat(compterAudit(cabinetA.id(), "UPDATE_CONSENTEMENT")).isZero();
    }

    @Test
    void s2_4_un_consentement_courant_existe_deja_donne_409_CONSENTEMENT_DEJA_ACTIF_sans_rien_changer() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID id = creer(secretaire, corps("Fictif", "Amel"));
        secretaire.post(API + "/" + id + "/consentements", Map.of("versionTexte", "2026-11-BROUILLON")).andExpect(status().isCreated());
        long auditAvant = compterAudit(cabinetA.id(), "CREATE_CONSENTEMENT");

        secretaire.post(API + "/" + id + "/consentements", Map.of("versionTexte", "2026-11-BROUILLON")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONSENTEMENT_DEJA_ACTIF"));

        assertThat(compter("select count(*) from consentement where patient_id = ?", id)).isEqualTo(1);
        assertThat(compter("select count(*) from consentement where patient_id = ? and retire_le is null", id)).isEqualTo(1);
        assertThat(compterAudit(cabinetA.id(), "CREATE_CONSENTEMENT")).isEqualTo(auditAvant);
        secretaire.get(API + "/" + id).andExpect(jsonPath("$.consentement.versionTexte").value("2026-11-BROUILLON"));
    }

    @Test
    void s2_4_une_version_de_texte_inconnue_est_refusee_en_validation_sans_rien_ecrire() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID id = creer(secretaire, corps("Fictif", "Amel"));

        secretaire.post(API + "/" + id + "/consentements", Map.of("versionTexte", "inconnue-xyz")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("versionTexte"))
                .andExpect(jsonPath("$.errors[0].code").value("UNKNOWN_VERSION"));
        assertThat(compter("select count(*) from consentement")).isZero();
        assertThat(compterAudit(cabinetA.id(), "CREATE_CONSENTEMENT")).isZero();
        assertThat(tn.kine.patient.service.VersionsTexteConsentement.CONNUES).contains(tn.kine.patient.service.PatientDemo.VERSION_TEXTE);
    }

    @Test
    void s2_4_deux_enregistrements_concurrents_ne_creent_qu_un_consentement_actif() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID id = creer(secretaire, corps("Fictif", "Amel"));
        int n = 6;
        var pool = java.util.concurrent.Executors.newFixedThreadPool(n);
        var depart = new java.util.concurrent.CountDownLatch(1);
        List<java.util.concurrent.Future<Integer>> resultats = new java.util.ArrayList<>();
        for (int i = 0; i < n; i++) {
            resultats.add(pool.submit(() -> {
                depart.await();
                return secretaire.post(API + "/" + id + "/consentements", TEXTE).andReturn().getResponse().getStatus();
            }));
        }
        depart.countDown();
        List<Integer> statuts = new java.util.ArrayList<>();
        for (var f : resultats) statuts.add(f.get(30, java.util.concurrent.TimeUnit.SECONDS));
        pool.shutdown();

        assertThat(statuts).containsOnly(201, 409);
        assertThat(statuts.stream().filter(s -> s == 201).count()).isEqualTo(1);
        assertThat(compter("select count(*) from consentement where patient_id = ? and retire_le is null", id)).isEqualTo(1);
    }

    @Test
    void s2_4_enregistrer_ou_retirer_un_consentement_ne_change_pas_la_version_de_la_fiche() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID id = creer(secretaire, corps("Fictif", "Amel"));
        secretaire.post(API + "/" + id + "/consentements", TEXTE).andExpect(status().isCreated());
        secretaire.get(API + "/" + id).andExpect(jsonPath("$.version").value(0));
        secretaire.delete(API + "/" + id + "/consentements/courant").andExpect(status().isNoContent());
        secretaire.get(API + "/" + id).andExpect(jsonPath("$.version").value(0));
        assertThat(proprietaire().queryForObject("select version from patient where id = ?", Long.class, id)).isZero();
        // une modification avec la version initiale reste donc possible
        secretaire.put(API + "/" + id, avec(corps("Fictif", "Amel"), "version", 0)).andExpect(status().isOk());
    }

    @Test
    void s2_4_un_patient_archive_donne_404_sur_la_lecture_et_sur_le_consentement() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID id = creer(secretaire, corps("Fictif", "Rafik"));
        secretaire.post(API + "/" + id + "/consentements", TEXTE).andExpect(status().isCreated());
        proprietaire().update("update patient set archive_le = now() where id = ?", id);
        String inconnu = secretaire.get(API + "/" + UUID.randomUUID()).andExpect(status().isNotFound()).andReturn().getResponse().getContentAsString();

        String archive = secretaire.get(API + "/" + id).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE"))
                .andReturn().getResponse().getContentAsString();
        assertThat(archive.replaceAll("\"instance\":\"[^\"]*\"", "")).isEqualTo(inconnu.replaceAll("\"instance\":\"[^\"]*\"", ""));
        secretaire.post(API + "/" + id + "/consentements", TEXTE).andExpect(status().isNotFound());
        secretaire.delete(API + "/" + id + "/consentements/courant").andExpect(status().isNotFound());
    }

    @Test
    void s2_4_la_liste_de_patients_distingue_avec_et_sans_consentement() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID avec = creer(secretaire, corps("Avec", "Consentement"));
        creer(secretaire, corps("Sans", "Consentement"));
        UUID retire = creer(secretaire, corps("Retire", "Consentement"));
        secretaire.post(API + "/" + avec + "/consentements", TEXTE).andExpect(status().isCreated());
        secretaire.post(API + "/" + retire + "/consentements", TEXTE).andExpect(status().isCreated());
        secretaire.delete(API + "/" + retire + "/consentements/courant").andExpect(status().isNoContent());

        var r = secretaire.get(API).andExpect(jsonPath("$.content", hasSize(3)));
        List<Boolean> etats = lire(r, "$.content[*].consentementRecueilli");
        assertThat(etats).containsExactly(true, false, false); // Avec, Retire, Sans (tri par nom)
    }
}
