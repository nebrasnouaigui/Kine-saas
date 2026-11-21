package tn.kine.priseencharge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.ClientHttp;

/** Plan S4, tests 4, 13, 15, 16, 18, 30 et 40 (création) : S4-1, S4-11, S4-13, S4-14, S4-16, S4-18, S4-20. Données fictives. */
class PecCreationApiTest extends PecTestBase {

    // ---- test 4 (S4-1) ----

    @Test
    void creation_201_brouillon_en_attente_compteurs_a_zero_bureau_nomme_et_audit_avec_patient() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patientCnam(kine, "Amel");
        ResultActions r = creerPec(kine, pec(patient, "13", 1)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.statutCycle").value("BROUILLON")).andExpect(jsonPath("$.statutAccord").value("EN_ATTENTE"))
                .andExpect(jsonPath("$.nbAutorisees").value(0)).andExpect(jsonPath("$.nbPrescrites").value(10))
                .andExpect(jsonPath("$.code").value("13/2026/0001")).andExpect(jsonPath("$.bureauCnam").value("13"))
                .andExpect(jsonPath("$.bureauCnamNom").value("Ben Arous")).andExpect(jsonPath("$.avertissements").isEmpty())
                .andExpect(jsonPath("$.compteurs.faites").value(0)).andExpect(jsonPath("$.compteurs.restantes").doesNotExist())
                .andExpect(jsonPath("$.compteurs.alerte").value(false)).andExpect(jsonPath("$.patient.id").value(patient.toString()))
                .andExpect(jsonPath("$.responsable.id").value(kineA.id().toString())).andExpect(jsonPath("$.affiliationRacine").value("99000001"))
                .andExpect(jsonPath("$.affiliationCle").value("12")).andExpect(jsonPath("$.tarifCnamMillimes").value(11_500))
                .andExpect(jsonPath("$.champsManquantsPourConfirmer").isEmpty()).andExpect(jsonPath("$.version").value(0));
        UUID id = UUID.fromString(lire(r, "$.id"));
        assertThat(compter("select count(*) from audit_log where cabinet_id = ? and action = 'CREATE_PEC' and ressource_id = ? and patient_id = ?",
                cabinetA.id(), id, patient)).isEqualTo(1);
    }

    @Test
    void creation_avec_champs_obligatoires_manquants_400() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patientCnam(kine, "Amel");
        creerPec(kine, avec(pec(patient), "nbPrescrites", null)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("nbPrescrites")).andExpect(jsonPath("$.errors[0].code").value("REQUIRED"));
        creerPec(kine, avec(pec(patient), "nbPrescrites", 201)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("nbPrescrites")).andExpect(jsonPath("$.errors[0].code").value("OUT_OF_RANGE"));
        creerPec(kine, avec(pec(patient), "annee", 1999)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("annee"));
        creerPec(kine, avec(pec(patient), "numeroOrdre", 0)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("numeroOrdre"));
        creerPec(kine, avec(pec(patient), "tarifCnamMillimes", 0)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("tarifCnamMillimes"));
        creerPec(kine, avec(pec(patient), "frequenceParSemaine", 8)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("frequenceParSemaine"));
        Map<String, Object> sansPatient = pec(patient);
        sansPatient.remove("patientId");
        creerPec(kine, sansPatient).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("patientId"));
        assertThat(compter("select count(*) from prise_en_charge")).isZero();
    }

    @Test
    void creation_pour_un_patient_inconnu_ou_d_un_autre_cabinet_404() throws Exception {
        UUID patientB = patientCnam(connecte(KINE_B), "Sami");
        creerPec(connecte(KINE_A), pec(patientB)).andExpect(status().isNotFound());
        creerPec(connecte(KINE_A), pec(UUID.randomUUID())).andExpect(status().isNotFound());
        assertThat(compter("select count(*) from prise_en_charge")).isZero();
    }

    // ---- test 13 (S4-11) ----

    @Test
    void meme_code_dans_le_meme_cabinet_409_et_dans_l_autre_cabinet_201() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patientCnam(kine, "Amel");
        UUID autrePatient = patientCnam(kine, "Sami");
        pecCreee(kine, pec(patient, "13", 1));
        creerPec(kine, pec(autrePatient, "13", 1)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CODE_PEC_DEJA_UTILISE"));
        pecCreee(kine, pec(autrePatient, "13", 2));
        ClientHttp kineB = connecte(KINE_B);
        pecCreee(kineB, pec(patientCnam(kineB, "Hela"), "13", 1)); // même code dans B : sans conflit
        assertThat(compter("select count(*) from prise_en_charge")).isEqualTo(3);
    }

    @Test
    void deux_creations_simultanees_du_meme_code_une_seule_reussit() throws Exception {
        ClientHttp k1 = connecte(KINE_A);
        ClientHttp k2 = connecte(KINE_A);
        UUID p1 = patientCnam(k1, "Amel");
        UUID p2 = patientCnam(k1, "Sami");
        var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            var depart = new java.util.concurrent.CountDownLatch(1);
            var f1 = pool.submit(() -> { depart.await(); return creerPec(k1, pec(p1, "13", 7)).andReturn().getResponse().getStatus(); });
            var f2 = pool.submit(() -> { depart.await(); return creerPec(k2, pec(p2, "13", 7)).andReturn().getResponse().getStatus(); });
            depart.countDown();
            assertThat(java.util.List.of(f1.get(), f2.get())).containsExactlyInAnyOrder(201, 409);
        } finally {
            pool.shutdownNow();
        }
        assertThat(compter("select count(*) from prise_en_charge")).isEqualTo(1);
    }

    // ---- test 15 (S4-13) ----

    @Test
    void patient_sans_consentement_la_creation_n_est_pas_bloquee_et_le_drapeau_est_faux() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patientCnam(kine, "Amel"); // aucun consentement recueilli
        UUID id = UUID.fromString(lire(creerPec(kine, pec(patient)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.patient.consentementRecueilli").value(false)), "$.id"));
        lirePec(kine, id).andExpect(status().isOk()).andExpect(jsonPath("$.patient.consentementRecueilli").value(false));
    }

    // ---- test 16 (S4-14) ----

    @Test
    void un_seul_kine_actif_le_responsable_est_lui() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        creerPec(kine, pec(patientCnam(kine, "Amel"))).andExpect(status().isCreated()).andExpect(jsonPath("$.responsable.id").value(kineA.id().toString()));
    }

    @Test
    void deux_kines_le_responsable_est_le_kine_connecte() throws Exception {
        var second = secondKineA();
        ClientHttp kine = connecte(KINE_A);
        creerPec(kine, pec(patientCnam(kine, "Amel"))).andExpect(status().isCreated()).andExpect(jsonPath("$.responsable.id").value(kineA.id().toString()));
        ClientHttp kine2 = connecte("kine2.a@a.example.test");
        creerPec(kine2, pec(patientCnam(kine2, "Sami"), "13", 2)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.responsable.id").value(second.id().toString()));
    }

    @Test
    void responsable_invalide_ou_d_un_autre_cabinet_400_sur_responsableId() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patientCnam(kine, "Amel");
        for (Object invalide : new Object[] {kineB.id().toString(), UUID.randomUUID().toString(), secretaireA.id().toString()}) {
            creerPec(kine, avec(pec(patient), "responsableId", invalide)).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("responsableId")).andExpect(jsonPath("$.errors[0].code").value("PRATICIEN_INVALIDE"));
        }
    }

    // ---- test 18 (S4-16) ----

    @Test
    void patient_hors_cnam_liste_vide_rendez_vous_sans_pec_et_creation_toujours_possible() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patient(kine, "Amel"); // sans affiliation : hors CNAM
        kine.get(PEC + "?patientId=" + patient).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.content").isEmpty());
        rendezVousUnique(kine, patient, "2026-12-07", "09:00", null);
        liste(kine, "2026-12-01", "2026-12-31").andExpect(status().isOk()).andExpect(jsonPath("$[0].pec").doesNotExist())
                .andExpect(jsonPath("$[0].horsAccord").value(false));
        creerPec(kine, pec(patient)).andExpect(status().isCreated());
    }

    // ---- test 30 (S4-18) : bureau CNAM ----

    @Test
    void bureau_connu_nom_et_aucun_avertissement() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        creerPec(kine, pec(patientCnam(kine, "Amel"), "13", 1)).andExpect(status().isCreated()).andExpect(jsonPath("$.bureauCnamNom").value("Ben Arous"))
                .andExpect(jsonPath("$.avertissements").isEmpty());
    }

    @Test
    void bureau_inconnu_99_n_est_pas_refuse_nom_nul_avertissement_et_relu_pareil() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID id = UUID.fromString(lire(creerPec(kine, pec(patientCnam(kine, "Amel"), "99", 1)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.bureauCnamNom").doesNotExist()).andExpect(jsonPath("$.avertissements[0]").value("BUREAU_CNAM_INCONNU"))
                .andExpect(jsonPath("$.code").value("99/2026/0001")), "$.id"));
        lirePec(kine, id).andExpect(status().isOk()).andExpect(jsonPath("$.bureauCnamNom").doesNotExist())
                .andExpect(jsonPath("$.avertissements[0]").value("BUREAU_CNAM_INCONNU"));
    }

    @Test
    void format_libre_1_ou_abc_accepte_avec_avertissement_et_vide_400() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patientCnam(kine, "Amel");
        creerPec(kine, pec(patient, "1", 1)).andExpect(status().isCreated()).andExpect(jsonPath("$.avertissements[0]").value("BUREAU_CNAM_INCONNU"));
        creerPec(kine, pec(patient, "abc", 2)).andExpect(status().isCreated()).andExpect(jsonPath("$.avertissements[0]").value("BUREAU_CNAM_INCONNU"));
        creerPec(kine, pec(patient, "", 3)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("bureauCnam"))
                .andExpect(jsonPath("$.errors[0].code").value("REQUIRED"));
        creerPec(kine, pec(patient, "12345678901", 4)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("bureauCnam"));
    }

    @Test
    void bureau_desactive_par_migration_garde_son_nom_et_n_avertit_pas() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        // le bureau 27 est désactivé par la migration de test V9002 : il garde son nom pour les PEC existantes
        creerPec(kine, pec(patientCnam(kine, "Amel"), "27", 1)).andExpect(status().isCreated()).andExpect(jsonPath("$.bureauCnamNom").value("Eljadida"))
                .andExpect(jsonPath("$.avertissements").isEmpty());
    }

    @Test
    void modifier_le_bureau_en_brouillon_fait_disparaitre_l_avertissement_et_en_confirmee_409_figee() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID id = pecCreee(kine, pec(patientCnam(kine, "Amel"), "99", 1));
        kine.put(PEC + "/" + id, remplacement(kine, id, "bureauCnam", "13")).andExpect(status().isOk())
                .andExpect(jsonPath("$.bureauCnamNom").value("Ben Arous")).andExpect(jsonPath("$.avertissements").isEmpty());
        confirmer(kine, id).andExpect(status().isOk());
        kine.put(PEC + "/" + id, remplacement(kine, id, "bureauCnam", "99")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PEC_FIGEE")).andExpect(jsonPath("$.champsManquants[0]").value("bureauCnam"));
    }

    @Test
    void creation_d_une_pec_au_bureau_inconnu_ecrit_une_seule_ligne_d_audit() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        pecCreee(kine, pec(patientCnam(kine, "Amel"), "99", 1));
        assertThat(compterAudit(cabinetA.id(), "CREATE_PEC")).isEqualTo(1);
        kine.get(REFERENTIEL).andExpect(status().isOk());
        assertThat(compterAudit(cabinetA.id(), "CREATE_PEC")).isEqualTo(1);
        assertThat(compter("select count(*) from audit_log where cabinet_id = ? and ressource_type = 'PEC'", cabinetA.id())).isEqualTo(1);
    }

    // ---- test 40 (S4-20) ----

    @Test
    void creation_sans_qualite_201_qualite_nulle_et_confirmable() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID id = UUID.fromString(lire(creerPec(kine, pec(patientCnam(kine, "Amel"))).andExpect(status().isCreated())
                .andExpect(jsonPath("$.qualite").doesNotExist()), "$.id"));
        confirmer(kine, id).andExpect(status().isOk()).andExpect(jsonPath("$.statutCycle").value("CONFIRMEE"));
    }

    @Test
    void les_trois_qualites_sont_acceptees_et_une_autre_valeur_400_invalid_format_sur_qualite() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patientCnam(kine, "Amel");
        creerPec(kine, avec(pec(patient, "13", 1), "qualite", "ASSURE")).andExpect(status().isCreated()).andExpect(jsonPath("$.qualite").value("ASSURE"));
        creerPec(kine, avec(pec(patient, "13", 2), "qualite", "CONJOINT")).andExpect(status().isCreated()).andExpect(jsonPath("$.qualite").value("CONJOINT"));
        creerPec(kine, avec(pec(patient, "13", 3), "qualite", "AUTRE")).andExpect(status().isCreated()).andExpect(jsonPath("$.qualite").value("AUTRE"));
        creerPec(kine, avec(pec(patient, "13", 4), "qualite", "ENFANT")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("qualite")).andExpect(jsonPath("$.errors[0].code").value("INVALID_FORMAT"));
        assertThat(compter("select count(*) from prise_en_charge")).isEqualTo(3);
    }

    @Test
    void liste_des_pec_d_un_patient_paginee_sans_numero_d_assure() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patientCnam(kine, "Amel");
        pecCreee(kine, pec(patient, "13", 1));
        pecCreee(kine, pec(patient, "15", 1));
        ResultActions r = kine.get(PEC + "?patientId=" + patient).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content.length()").value(2)).andExpect(jsonPath("$.content[0].compteurs.prescrites").value(10));
        assertThat(texte(r)).doesNotContain("99000001").doesNotContain("affiliation").doesNotContain("nomAssure");
        kine.get(PEC + "?patientId=" + patient + "&statutCycle=CONFIRMEE").andExpect(jsonPath("$.totalElements").value(0));
        kine.get(PEC + "?patientId=" + patient + "&page=0&size=1").andExpect(jsonPath("$.content.length()").value(1)).andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void la_reponse_de_creation_ne_porte_pas_de_telephone_ni_de_date_de_naissance_du_patient() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = creer(kine, avec(corps("Fictif", "Amel", "00 000 777"), "dateNaissance", "1990-05-12", "numeroAffiliation", "99000001/12"));
        String corps = texte(creerPec(kine, pec(patient)).andExpect(status().isCreated()));
        assertThat(corps).doesNotContain("telephone").doesNotContain("dateNaissance").doesNotContain("00 000 777").doesNotContain("1990-05-12");
        assertThat(corps).doesNotContain("champsManquants\":[\"").contains("consentementRecueilli");
    }

    /** m-1 (revue S4) : le résumé porte le code du bureau (le front ne découpe plus « bureau/année/n° »), même pour un bureau absent du référentiel. */
    @Test
    void la_liste_porte_le_code_du_bureau_de_chaque_pec() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patientCnam(kine, "Amel");
        pecCreee(kine, pec(patient, "13", 1));
        pecCreee(kine, avec(pec(patient, "99", 2), "affiliationRacine", "99000002", "affiliationCle", "34"));
        kine.get(PEC + "?patientId=" + patient).andExpect(status().isOk()).andExpect(jsonPath("$.content[?(@.code=='13/2026/0001')].bureauCnam").value("13"))
                .andExpect(jsonPath("$.content[?(@.code=='99/2026/0002')].bureauCnam").value("99"));
    }
}
