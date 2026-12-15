package tn.kine.priseencharge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/** Plan S4, tests 33 à 38 (S4-19) : rattachement rétroactif d'une série ou d'un rendez-vous, hors accord, détachement, audit, GET /series. */
class RattachementRetroactifTest extends PecTestBase {

    private ClientHttp kine;
    private UUID patient;

    private void preparer() throws Exception {
        kine = connecte(KINE_A);
        patient = patientCnam(kine, "Amel");
    }

    // ---- test 33 : séances faites avant la PEC ----

    @Test
    void trois_seances_faites_avant_la_pec_sont_comptees_sans_aucun_hors_accord_accord_en_attente() throws Exception {
        preparer();
        List<UUID> rdvs = serieSansPec(kine, patient, 5, "2026-12-07");
        effectuer(kine, rdvs, 3);
        UUID pec = pecCreee(kine, pec(patient)); // créée APRÈS les séances, puis datée 30 jours plus tard : aucune comparaison de dates
        proprietaire().update("update prise_en_charge set created_at = created_at + interval '30 days' where id = ?", pec);
        rattacherSerie(kine, pec, serieIdDe(rdvs.get(0)), false).andExpect(status().isOk()).andExpect(jsonPath("$.compteurs.faites").value(3))
                .andExpect(jsonPath("$.compteurs.horsAccord").value(0)).andExpect(jsonPath("$.compteurs.restantes").doesNotExist())
                .andExpect(jsonPath("$.compteurs.planifiees").value(2));
        assertThat(compter("select count(*) from rendez_vous where hors_accord")).isZero();
        assertThat(compter("select count(*) from rendez_vous where pec_id = ?", pec)).isEqualTo(5);
        assertThat(compter("select count(*) from serie_seances where pec_id = ?", pec)).isEqualTo(1);
        liste(kine, "2026-12-01", "2026-12-31").andExpect(jsonPath("$[0].pec.statutAccord").value("EN_ATTENTE"));
        accord(kine, pec, "ACCORDEE", 8).andExpect(status().isOk()).andExpect(jsonPath("$.compteurs.restantes").value(5));
        liste(kine, "2026-12-01", "2026-12-31").andExpect(jsonPath("$[0].pec.restantes").value(5));
    }

    @Test
    void le_resultat_ne_depend_pas_de_la_date_de_creation_de_la_pec() throws Exception {
        preparer();
        UUID pecAvant = pecCreee(kine, pec(patient, "13", 1)); // créée AVANT les séances
        List<UUID> a = serieSansPec(kine, patient, 3, "2026-12-07");
        effectuer(kine, a, 3);
        rattacherSerie(kine, pecAvant, serieIdDe(a.get(0)), false).andExpect(status().isOk()).andExpect(jsonPath("$.compteurs.faites").value(3));
        UUID pecApres = pecCreee(kine, avec(pec(patient, "13", 2), "affiliationRacine", "99000009", "affiliationCle", "56"));
        proprietaire().update("update prise_en_charge set created_at = created_at + interval '400 days' where id = ?", pecApres); // créée longtemps APRÈS
        List<UUID> b = serieSansPec(kine, patient, 3, "2027-12-06");
        effectuer(kine, b, 3);
        rattacherSerie(kine, pecApres, serieIdDe(b.get(0)), false).andExpect(status().isOk()).andExpect(jsonPath("$.compteurs.faites").value(3))
                .andExpect(jsonPath("$.compteurs.horsAccord").value(0));
        assertThat(compter("select count(*) from rendez_vous where hors_accord")).isZero();
    }

    // ---- test 34 : vrai dépassement ----

    @Test
    void vrai_depassement_409_sans_ecriture_puis_confirmation_les_deux_dernieres_sont_hors_accord() throws Exception {
        preparer();
        UUID pec = pecCreee(kine, pec(patient));
        accord(kine, pec, "ACCORDEE", 8).andExpect(status().isOk());
        List<UUID> huit = serieAvecPec(kine, patient, pec, 8);
        effectuer(kine, huit, 8);
        List<UUID> sansPec = serieCreee(kine, serie(patient, 2, "TUESDAY,THURSDAY", "14:00", "2026-12-01"));
        effectuer(kine, sansPec, 2);
        UUID serie = serieIdDe(sansPec.get(0));
        rattacherSerie(kine, pec, serie, false).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("HORS_ACCORD_CONFIRMATION_REQUISE"))
                .andExpect(jsonPath("$.nbHorsAccord").value(2));
        assertThat(compter("select count(*) from rendez_vous where pec_id is null")).isEqualTo(2);
        assertThat(compter("select count(*) from serie_seances where pec_id is null")).isEqualTo(1);
        rattacherSerie(kine, pec, serie, true).andExpect(status().isOk()).andExpect(jsonPath("$.compteurs.faites").value(8))
                .andExpect(jsonPath("$.compteurs.horsAccord").value(2));
        assertThat(compter("select count(*) from rendez_vous where hors_accord and serie_id = ?", serie)).isEqualTo(2);
    }

    @Test
    void un_seul_rendez_vous_meme_regle_et_accord_refuse_demande_toujours_la_confirmation() throws Exception {
        preparer();
        UUID pec = pecCreee(kine, pec(patient));
        accord(kine, pec, "ACCORDEE", 1).andExpect(status().isOk());
        List<UUID> deux = serieSansPec(kine, patient, 2, "2026-12-07");
        effectuer(kine, deux, 2);
        rattacherRdv(kine, deux.get(0), pec, false).andExpect(status().isOk()).andExpect(jsonPath("$.horsAccord").value(false));
        rattacherRdv(kine, deux.get(1), pec, false).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("HORS_ACCORD_CONFIRMATION_REQUISE"))
                .andExpect(jsonPath("$.nbHorsAccord").value(1));
        assertThat(sql("select coalesce(pec_id::text, 'nul') from rendez_vous where id = ?", deux.get(1))).isEqualTo("nul");
        rattacherRdv(kine, deux.get(1), pec, true).andExpect(status().isOk()).andExpect(jsonPath("$.horsAccord").value(true));
        // accord refusé : toute séance EFFECTUE rattachée demande la confirmation
        UUID refusee = pecCreee(kine, avec(pec(patient, "13", 2), "affiliationRacine", "99000009", "affiliationCle", "56"));
        accord(kine, refusee, "REFUSEE", null).andExpect(status().isOk());
        List<UUID> une = serieSansPec(kine, patient, 1, "2027-01-04");
        effectuer(kine, une, 1);
        rattacherRdv(kine, une.get(0), refusee, false).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("HORS_ACCORD_CONFIRMATION_REQUISE"));
    }

    // ---- test 35 : détacher ----

    @Test
    void detacher_remet_pec_nulle_et_hors_accord_faux_et_audite_l_ancienne_pec() throws Exception {
        preparer();
        UUID pec = pecCreee(kine, pec(patient));
        accord(kine, pec, "ACCORDEE", 1).andExpect(status().isOk());
        List<UUID> deux = serieSansPec(kine, patient, 2, "2026-12-07");
        effectuer(kine, deux, 2);
        rattacherRdv(kine, deux.get(0), pec, false).andExpect(status().isOk());
        rattacherRdv(kine, deux.get(1), pec, true).andExpect(status().isOk());
        rattacherRdv(kine, deux.get(1), null, false).andExpect(status().isOk()).andExpect(jsonPath("$.pec").doesNotExist())
                .andExpect(jsonPath("$.horsAccord").value(false));
        assertThat(sql("select coalesce(pec_id::text, 'nul') || hors_accord from rendez_vous where id = ?", deux.get(1))).isEqualTo("nulfalse");
        compteurs(kine, pec).andExpect(jsonPath("$.compteurs.faites").value(1)).andExpect(jsonPath("$.compteurs.horsAccord").value(0));
        assertThat(compter("select count(*) from audit_log where action = 'UPDATE_RDV' and details->'pecId'->>'ancien' = ? and details->'pecId'->>'nouveau' is null"
                + " and patient_id = ?", pec.toString(), patient)).isEqualTo(1);
        int auditAvant = compter("select count(*) from audit_log where action = 'UPDATE_RDV'");
        rattacherRdv(kine, deux.get(1), null, false).andExpect(status().isOk()); // rien à détacher : ni écriture ni audit
        rattacherRdv(kine, deux.get(0), pec, false).andExpect(status().isOk()); // déjà rattaché à cette PEC : idem
        assertThat(compter("select count(*) from audit_log where action = 'UPDATE_RDV'")).isEqualTo(auditAvant);
    }

    // ---- test 36 : une autre PEC ----

    @Test
    void rendez_vous_deja_rattache_a_une_autre_pec_409_et_la_serie_partielle_ne_touche_que_les_sans_pec() throws Exception {
        preparer();
        UUID x = pecCreee(kine, pec(patient, "13", 1));
        UUID y = pecCreee(kine, avec(pec(patient, "13", 2), "affiliationRacine", "99000009", "affiliationCle", "56"));
        List<UUID> rdvs = serieSansPec(kine, patient, 3, "2026-12-07");
        rattacherRdv(kine, rdvs.get(0), x, false).andExpect(status().isOk());
        rattacherRdv(kine, rdvs.get(0), y, false).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("RDV_DEJA_RATTACHE"));
        assertThat(sql("select pec_id::text from rendez_vous where id = ?", rdvs.get(0))).isEqualTo(x.toString());
        rattacherSerie(kine, y, serieIdDe(rdvs.get(0)), false).andExpect(status().isOk());
        assertThat(compter("select count(*) from rendez_vous where pec_id = ?", y)).isEqualTo(2);
        assertThat(sql("select pec_id::text from rendez_vous where id = ?", rdvs.get(0))).isEqualTo(x.toString());
    }

    // ---- m-5 (revue S4) : pas d'écrasement, pas d'audit à vide ----

    @Test
    void rattacher_une_serie_deja_rattachee_ne_change_rien_et_n_ecrit_aucun_audit() throws Exception {
        preparer();
        UUID x = pecCreee(kine, pec(patient, "13", 1));
        UUID y = pecCreee(kine, avec(pec(patient, "13", 2), "affiliationRacine", "99000009", "affiliationCle", "56"));
        List<UUID> rdvs = serieAvecPec(kine, patient, x, 3);
        int auditAvant = compter("select count(*) from audit_log where details->>'operation' = 'RATTACHEMENT'");
        rattacherSerie(kine, y, serieIdDe(rdvs.get(0)), false).andExpect(status().isOk()).andExpect(jsonPath("$.compteurs.planifiees").value(0));
        assertThat(sql("select pec_id::text from serie_seances where id = ?", serieIdDe(rdvs.get(0)))).as("pec_id de la série non écrasé").isEqualTo(x.toString());
        assertThat(compter("select count(*) from rendez_vous where pec_id = ?", x)).isEqualTo(3);
        assertThat(compter("select count(*) from audit_log where details->>'operation' = 'RATTACHEMENT'")).as("0 rattaché : aucun audit").isEqualTo(auditAvant);
    }

    @Test
    void le_pec_id_deja_pose_sur_la_serie_n_est_pas_ecrase_quand_des_rendez_vous_sont_rattaches_apres_coup() throws Exception {
        preparer();
        UUID x = pecCreee(kine, pec(patient, "13", 1));
        UUID y = pecCreee(kine, avec(pec(patient, "13", 2), "affiliationRacine", "99000009", "affiliationCle", "56"));
        List<UUID> rdvs = serieAvecPec(kine, patient, x, 2);
        proprietaire().update("update rendez_vous set pec_id = null where serie_id = ?", serieIdDe(rdvs.get(0))); // état résiduel : série à x, séances libres
        rattacherSerie(kine, y, serieIdDe(rdvs.get(0)), false).andExpect(status().isOk());
        assertThat(compter("select count(*) from rendez_vous where pec_id = ?", y)).isEqualTo(2);
        assertThat(sql("select pec_id::text from serie_seances where id = ?", serieIdDe(rdvs.get(0)))).isEqualTo(x.toString());
    }

    // ---- test 37 : audit ----

    @Test
    void rattacher_une_serie_ecrit_une_seule_ligne_update_pec_sans_identite_et_absent_annule_sont_rattaches() throws Exception {
        preparer();
        UUID pec = pecCreee(kine, pec(patient));
        accord(kine, pec, "ACCORDEE", 8).andExpect(status().isOk());
        List<UUID> rdvs = serieSansPec(kine, patient, 4, "2026-12-07");
        effectuer(kine, rdvs, 2);
        statut(kine, rdvs.get(2), "ABSENT", false).andExpect(status().isOk());
        statut(kine, rdvs.get(3), "ANNULE", false).andExpect(status().isOk());
        int avant = compter("select count(*) from audit_log");
        rattacherSerie(kine, pec, serieIdDe(rdvs.get(0)), false).andExpect(status().isOk()).andExpect(jsonPath("$.compteurs.faites").value(2))
                .andExpect(jsonPath("$.compteurs.planifiees").value(0));
        assertThat(compter("select count(*) from audit_log")).isEqualTo(avant + 1);
        String details = sql("select details::text from audit_log where action = 'UPDATE_PEC' and details->>'operation' = 'RATTACHEMENT'");
        assertThat(details).contains("serieId").contains("nbRattaches").contains("nbHorsAccord").contains("rendezVousIds")
                .doesNotContain("99000001").doesNotContain("Fictif").doesNotContain("Amel");
        assertThat(compter("select count(*) from rendez_vous where pec_id = ?", pec)).isEqualTo(4);
    }

    // ---- test 38 : GET /series ----

    @Test
    void liste_des_series_du_patient_avec_comptes_exacts_pec_id_audit_et_liste_vide_pour_un_autre_cabinet() throws Exception {
        preparer();
        UUID pec = pecCreee(kine, pec(patient));
        List<UUID> avecPec = serieAvecPec(kine, patient, pec, 3);
        List<UUID> sansPec = serieSansPec(kine, patient, 4, "2027-01-04");
        effectuer(kine, sansPec, 1);
        kine.get("/api/v1/series?patientId=" + patient).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].nbRendezVous").value(4)).andExpect(jsonPath("$[0].nbEffectues").value(1)).andExpect(jsonPath("$[0].nbSansPec").value(4))
                .andExpect(jsonPath("$[0].pecId").doesNotExist()).andExpect(jsonPath("$[1].pecId").value(pec.toString()))
                .andExpect(jsonPath("$[1].nbSansPec").value(0)).andExpect(jsonPath("$[1].nombre").value(3));
        rattacherSerie(kine, pec, serieIdDe(sansPec.get(0)), false).andExpect(status().isOk());
        kine.get("/api/v1/series?patientId=" + patient).andExpect(jsonPath("$[0].pecId").value(pec.toString())).andExpect(jsonPath("$[0].nbSansPec").value(0));
        assertThat(compter("select count(*) from audit_log where action = 'LIST_RDV' and details->>'serie' = 'true' and patient_id = ?", patient)).isEqualTo(2);
        connecte(KINE_B).get("/api/v1/series?patientId=" + patient).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        connecte(KINE_A).get("/api/v1/series?patientId=" + UUID.randomUUID()).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        connecte(SECRETAIRE_A).get("/api/v1/series?patientId=" + patient).andExpect(status().isOk());
        assertThat(avecPec).hasSize(3);
    }

    @Test
    void la_serie_d_un_autre_patient_400_et_d_un_autre_cabinet_404() throws Exception {
        preparer();
        UUID pec = pecCreee(kine, pec(patient));
        UUID autre = patientCnam(kine, "Sami");
        List<UUID> deAutre = serieSansPec(kine, autre, 1, "2026-12-07");
        rattacherSerie(kine, pec, serieIdDe(deAutre.get(0)), false).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("serieId"))
                .andExpect(jsonPath("$.errors[0].code").value("INVALID"));
        ClientHttp kineB = connecte(KINE_B);
        UUID patientB = patientCnam(kineB, "Hela");
        List<UUID> deB = serieSansPec(kineB, patientB, 1, "2026-12-07");
        rattacherSerie(kine, pec, serieIdDe(deB.get(0)), false).andExpect(status().isNotFound());
    }

    // ---- test 41 : D-26 minimisation ----

    @Test
    void les_reponses_de_l_agenda_et_de_la_pec_ne_portent_ni_telephone_ni_date_de_naissance() throws Exception {
        kine = connecte(KINE_A);
        patient = creer(kine, avec(corps("Fictif", "Amel", "00 000 777"), "dateNaissance", "1990-05-12", "numeroAffiliation", "99000001/12",
                "typeAssure", "ASSURE_PRINCIPAL"));
        UUID pec = pecCreee(kine, pec(patient));
        List<UUID> rdvs = serieAvecPec(kine, patient, pec, 2);
        List<String> reponses = List.of(
                texte(liste(kine, "2026-12-01", "2026-12-31")),
                texte(creerSerie(kine, serie(patient, 1, "TUESDAY", "15:00", "2027-03-02"))),
                texte(statut(kine, rdvs.get(0), "EFFECTUE", false)),
                texte(rattacherRdv(kine, rdvs.get(1), pec, false)),
                texte(lirePec(kine, pec)),
                texte(kine.get(PEC + "/pre-saisie?patientId=" + patient)));
        for (String r : reponses) {
            assertThat(r).doesNotContain("telephone").doesNotContain("dateNaissance").doesNotContain("champsManquants\"").doesNotContain("00 000 777")
                    .doesNotContain("1990-05-12");
            assertThat(r).contains("consentementRecueilli");
        }
    }
}
