package tn.kine.rendezvous;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.ClientHttp;
import tn.kine.utilisateur.service.UtilisateurInfo;

/** Liste, déplacement, durée par séance, réaffectation et statuts (plan S3, tests 7, 8, 9, 13, 14, 22, 23). */
class RendezVousApiTest extends AgendaTestBase {

    private static String url(UUID id) { return RDV + "/" + id; }

    private static Map<String, Object> modif(long version, Object... clesValeurs) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < clesValeurs.length; i += 2) m.put((String) clesValeurs[i], clesValeurs[i + 1]);
        m.put("version", version);
        return m;
    }

    private static Map<String, Object> statut(String statut, long version) {
        return Map.of("statut", statut, "version", version);
    }

    // ---- S3-5 : liste ----

    @Test
    void S3_5_liste_de_la_semaine_triee_avec_prenom_nom_et_patient_id() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID p1 = patient(sec, "Amel");
        UUID p2 = patient(sec, "Sami");
        rendezVousUnique(sec, p2, "2026-12-09", "10:00", null);
        rendezVousUnique(sec, p1, "2026-12-07", "09:00", null);
        rendezVousUnique(sec, p1, "2026-12-11", "08:00", null);
        rendezVousUnique(sec, p1, "2026-12-14", "08:00", null); // hors de la semaine

        liste(sec, "2026-12-07", "2026-12-13").andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[*].debut", contains("2026-12-07T08:00:00Z", "2026-12-09T09:00:00Z", "2026-12-11T07:00:00Z")))
                .andExpect(jsonPath("$[0].patient.id").value(p1.toString()))
                .andExpect(jsonPath("$[0].patient.prenom").value("Amel"))
                .andExpect(jsonPath("$[0].patient.nom").value("Fictif"))
                .andExpect(jsonPath("$[1].patient.prenom").value("Sami"))
                .andExpect(jsonPath("$[0].praticien.id").value(kineA.id().toString()))
                .andExpect(jsonPath("$[0].statut").value("PLANIFIE"))
                .andExpect(jsonPath("$[0].version").value(0));
    }

    @Test
    void la_periode_est_interpretee_dans_le_fuseau_du_cabinet() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID p1 = patient(sec, "Amel");
        rendezVousUnique(sec, p1, "2026-12-07", "00:30", null); // 2026-12-06T23:30Z : le 7 à Tunis
        liste(sec, "2026-12-06", "2026-12-06").andExpect(jsonPath("$", hasSize(0)));
        liste(sec, "2026-12-07", "2026-12-07").andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void S3_5_periode_de_plus_de_31_jours_400_31_jours_acceptes() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        liste(sec, "2026-12-01", "2027-01-01").andExpect(status().isOk());
        liste(sec, "2026-12-01", "2027-01-02").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("to")).andExpect(jsonPath("$.errors[0].code").value("OUT_OF_RANGE"));
        liste(sec, "2026-12-10", "2026-12-01").andExpect(status().isBadRequest());
        sec.get(RDV + "?from=2026-12-01").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("to"));
        sec.get(RDV + "?from=pas-une-date&to=2026-12-02").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].code").value("INVALID_FORMAT"));
        assertThat(compterAudit(cabinetA.id(), "LIST_RDV")).as("une requête refusée n'est pas auditée").isEqualTo(1);
    }

    @Test
    void la_liste_est_auditee_avec_la_periode_et_le_filtre_sans_nom_de_patient() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID p1 = patient(sec, "Amel");
        rendezVousUnique(sec, p1, "2026-12-07", "09:00", null);
        liste(sec, "2026-12-07", "2026-12-13", "&praticienId=" + kineA.id()).andExpect(status().isOk());
        assertThat(compterAudit(cabinetA.id(), "LIST_RDV")).isEqualTo(1);
        assertThat(sql("select details->>'from' from audit_log where action = 'LIST_RDV'")).isEqualTo("2026-12-07");
        assertThat(sql("select details->>'to' from audit_log where action = 'LIST_RDV'")).isEqualTo("2026-12-13");
        assertThat(sql("select details->>'praticienId' from audit_log where action = 'LIST_RDV'")).isEqualTo(kineA.id().toString());
        assertThat(sql("select details::text from audit_log where action = 'LIST_RDV'")).doesNotContain("Amel").doesNotContain("Fictif");
    }

    // ---- S3-3 : statuts ----

    @Test
    void S3_3_absent_ou_annule_reste_en_base_visible_avec_inclureInactifs_et_libere_le_creneau() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID p1 = patient(sec, "Amel");
        UUID p2 = patient(sec, "Sami");
        UUID absent = rendezVousUnique(sec, p1, "2026-12-07", "09:00", null);
        UUID annule = rendezVousUnique(sec, p1, "2026-12-08", "09:00", null);

        sec.put(url(absent) + "/statut", statut("ABSENT", 0)).andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("ABSENT"))
                .andExpect(jsonPath("$.version").value(1));
        sec.put(url(annule) + "/statut", statut("ANNULE", 0)).andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("ANNULE"));
        assertThat(compter("select count(*) from rendez_vous")).isEqualTo(2);

        liste(sec, "2026-12-07", "2026-12-13").andExpect(jsonPath("$", hasSize(2)));
        liste(sec, "2026-12-07", "2026-12-13", "&inclureInactifs=true").andExpect(jsonPath("$", hasSize(2)));
        liste(sec, "2026-12-07", "2026-12-13", "&inclureInactifs=false").andExpect(jsonPath("$", hasSize(0)));

        // créneau reprenable
        UUID repris = rendezVousUnique(sec, p2, "2026-12-07", "09:00", null);
        assertThat(repris).isNotNull();
        // retour à PLANIFIE sur un créneau repris : 409
        sec.put(url(absent) + "/statut", statut("PLANIFIE", 1)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CRENEAU_OCCUPE"))
                .andExpect(jsonPath("$.conflits", hasSize(1)));
        assertThat(sql("select statut from rendez_vous where id = ?", absent)).isEqualTo("ABSENT");
        // le créneau libre se reprend : retour à PLANIFIE accepté
        sec.put(url(annule) + "/statut", statut("PLANIFIE", 1)).andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("PLANIFIE"));
        // le statut est audité sans nom de patient
        assertThat(compterAudit(cabinetA.id(), "UPDATE_RDV")).isEqualTo(3);
        assertThat(sql("select details->'statut'->>'ancien' from audit_log where action = 'UPDATE_RDV' order by occurred_at limit 1")).isEqualTo("PLANIFIE");
        assertThat(sql("select details->'statut'->>'nouveau' from audit_log where action = 'UPDATE_RDV' order by occurred_at limit 1")).isEqualTo("ABSENT");
        assertThat(sql("select string_agg(details::text, ' ') from audit_log where action = 'UPDATE_RDV'")).doesNotContain("Amel").doesNotContain("Fictif");
    }

    @Test
    void statut_identique_ne_change_rien_et_n_est_pas_audite_version_perimee_409() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID rdv = rendezVousUnique(sec, patient(sec, "Amel"), "2026-12-07", "09:00", null);
        sec.put(url(rdv) + "/statut", statut("PLANIFIE", 0)).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(0));
        assertThat(compterAudit(cabinetA.id(), "UPDATE_RDV")).isZero();
        sec.put(url(rdv) + "/statut", statut("EFFECTUE", 0)).andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("EFFECTUE"));
        sec.put(url(rdv) + "/statut", statut("ABSENT", 0)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));
        sec.put(url(rdv) + "/statut", Map.of("statut", "INCONNU", "version", 1)).andExpect(status().isBadRequest());
        sec.put(url(rdv) + "/statut", Map.of("version", 1)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("statut"));
    }

    @Test
    void effectue_occupe_encore_le_creneau() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID p1 = patient(sec, "Amel");
        UUID rdv = rendezVousUnique(sec, p1, "2026-12-07", "09:00", null);
        sec.put(url(rdv) + "/statut", statut("EFFECTUE", 0)).andExpect(status().isOk());
        Map<String, Object> autre = serie(patient(sec, "Sami"), 1, "MONDAY", "09:00", "2026-12-07");
        creerSerie(sec, autre).andExpect(status().isConflict());
    }

    // ---- S3-4 : déplacer ----

    @Test
    void S3_4_patch_deplace_seulement_ce_rendez_vous_la_serie_et_les_autres_lignes_restent_intactes() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        List<UUID> ids = serieCreee(sec, serie(patient(sec, "Amel"), 5, LUN_MER_VEN, "09:00", "2026-12-07"));
        List<Map<String, Object>> avant = proprietaire().queryForList("select id, debut, fin, statut, version, serie_id from rendez_vous order by debut");
        List<Map<String, Object>> serieAvant = proprietaire().queryForList("select * from serie_seances");

        sec.patch(url(ids.get(1)), modif(0, "debut", "2026-12-10T10:00:00Z")).andExpect(status().isOk())
                .andExpect(jsonPath("$.debut").value("2026-12-10T10:00:00Z"))
                .andExpect(jsonPath("$.fin").value("2026-12-10T10:30:00Z")) // la durée actuelle est conservée
                .andExpect(jsonPath("$.dureeMinutes").value(30))
                .andExpect(jsonPath("$.version").value(1));

        List<Map<String, Object>> apres = proprietaire().queryForList("select id, debut, fin, statut, version, serie_id from rendez_vous order by debut");
        assertThat(apres).hasSize(5);
        for (Map<String, Object> ligne : apres) {
            if (ligne.get("id").equals(ids.get(1))) continue;
            assertThat(avant).contains(ligne); // toutes les autres lignes sont identiques
        }
        assertThat(proprietaire().queryForList("select * from serie_seances")).isEqualTo(serieAvant);
        assertThat(sql("select details->'debut'->>'nouveau' from audit_log where action = 'UPDATE_RDV'")).startsWith("2026-12-10T10:00:00");
    }

    @Test
    void S3_4_creneau_occupe_409_version_perimee_409_VERSION_CONFLICT() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID p1 = patient(sec, "Amel");
        UUID p2 = patient(sec, "Sami");
        UUID a = rendezVousUnique(sec, p1, "2026-12-07", "09:00", null);
        rendezVousUnique(sec, p2, "2026-12-07", "10:00", null);

        sec.patch(url(a), modif(0, "debut", "2026-12-07T09:15:00Z")).andExpect(status().isConflict()) // 10:15 locale : chevauche 10:00-10:30
                .andExpect(jsonPath("$.code").value("CRENEAU_OCCUPE")).andExpect(jsonPath("$.conflits", hasSize(1)))
                .andExpect(jsonPath("$.conflits[0].debut").value("2026-12-07T09:15:00Z"));
        sec.patch(url(a), modif(7, "debut", "2026-12-07T12:00:00Z")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));
        assertThat(sql("select to_char(debut at time zone 'UTC', 'YYYY-MM-DD HH24:MI') from rendez_vous where id = ?", a)).isEqualTo("2026-12-07 08:00");
    }

    @Test
    void deplacer_en_adjacence_est_accepte_et_se_deplacer_sur_soi_meme_aussi() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID a = rendezVousUnique(sec, patient(sec, "Amel"), "2026-12-07", "09:00", null);
        sec.patch(url(a), modif(0, "debut", "2026-12-07T08:15:00Z")).andExpect(status().isOk()); // 09:15 locale : chevauche l'ancienne position de a, pas un autre
        sec.patch(url(a), modif(1, "debut", "2026-12-07T08:15:00Z")).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1)); // aucun changement
        assertThat(compterAudit(cabinetA.id(), "UPDATE_RDV")).isEqualTo(1);
    }

    // ---- S3-13 : durée par séance ----

    @Test
    void S3_13_duree_seule_ne_change_que_ce_rendez_vous_audit_ancienne_et_nouvelle_duree() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        List<UUID> ids = serieCreee(sec, serie(patient(sec, "Amel"), 10, LUN_MER_VEN, "09:00", "2026-12-07"));
        String serieAvant = sql("select row(s.*)::text from serie_seances s");

        sec.patch(url(ids.get(2)), modif(0, "dureeMinutes", 60)).andExpect(status().isOk())
                .andExpect(jsonPath("$.dureeMinutes").value(60))
                .andExpect(jsonPath("$.debut").value("2026-12-11T08:00:00Z")) // le début ne bouge pas
                .andExpect(jsonPath("$.fin").value("2026-12-11T09:00:00Z"));

        assertThat(compter("select count(*) from rendez_vous where (fin - debut) = interval '30 minutes'")).isEqualTo(9);
        assertThat(compter("select count(*) from rendez_vous where (fin - debut) = interval '60 minutes' and id = ?", ids.get(2))).isEqualTo(1);
        assertThat(sql("select row(s.*)::text from serie_seances s")).isEqualTo(serieAvant);
        assertThat(sql("select details->'dureeMinutes'->>'ancien' from audit_log where action = 'UPDATE_RDV'")).isEqualTo("30");
        assertThat(sql("select details->'dureeMinutes'->>'nouveau' from audit_log where action = 'UPDATE_RDV'")).isEqualTo("60");
    }

    @Test
    void S3_13_un_autre_rendez_vous_du_praticien_a_debut_plus_30_donne_409() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        List<UUID> ids = serieCreee(sec, serie(patient(sec, "Amel"), 3, LUN_MER_VEN, "09:00", "2026-12-07"));
        rendezVousUnique(sec, patient(sec, "Sami"), "2026-12-09", "09:30", null); // à début + 30 de la séance n°2
        sec.patch(url(ids.get(1)), modif(0, "dureeMinutes", 60)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CRENEAU_OCCUPE"));
        sec.patch(url(ids.get(1)), modif(0, "dureeMinutes", 30)).andExpect(status().isOk()); // inchangée : accepté, sans écriture
        sec.patch(url(ids.get(1)), modif(0, "dureeMinutes", 20)).andExpect(status().isOk()).andExpect(jsonPath("$.fin").value("2026-12-09T08:20:00Z"));
    }

    @Test
    void S3_13_patch_sans_aucun_champ_400_corps_REQUIRED() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID a = rendezVousUnique(sec, patient(sec, "Amel"), "2026-12-07", "09:00", null);
        sec.patch(url(a), Map.of("version", 0)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("corps")).andExpect(jsonPath("$.errors[0].code").value("REQUIRED"));
        sec.patch(url(a), Map.of("dureeMinutes", 45)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("version"));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -10, 4, 481})
    void S3_16_duree_hors_bornes_au_patch_400_OUT_OF_RANGE(int minutes) throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID a = rendezVousUnique(sec, patient(sec, "Amel"), "2026-12-07", "09:00", null);
        sec.patch(url(a), modif(0, "dureeMinutes", minutes)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value("dureeMinutes")).andExpect(jsonPath("$.errors[0].code").value("OUT_OF_RANGE"));
        assertThat(compter("select count(*) from rendez_vous where (fin - debut) = interval '30 minutes'")).isEqualTo(1);
    }

    @Test
    void S3_14_rendez_vous_09h_09h45_deplacer_un_autre_a_09h30_409_a_09h45_200() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        rendezVousUnique(sec, patient(sec, "Amel"), "2026-12-09", "09:00", 45);
        UUID b = rendezVousUnique(sec, patient(sec, "Sami"), "2026-12-09", "11:00", 30);
        sec.patch(url(b), modif(0, "debut", "2026-12-09T08:30:00Z")).andExpect(status().isConflict()); // 09:30 locale
        sec.patch(url(b), modif(0, "debut", "2026-12-09T08:45:00Z")).andExpect(status().isOk()); // 09:45 locale : adjacent
    }

    // ---- multi-praticiens ----

    @Test
    void S3_22_filtre_praticien_ne_renvoie_que_lui_sans_filtre_tous_autre_cabinet_liste_vide_mal_forme_400() throws Exception {
        UtilisateurInfo second = secondKineA();
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID p1 = patient(sec, "Amel");
        UUID p2 = patient(sec, "Sami");
        rendezVousUnique(sec, p1, kineA.id(), "2026-12-07", "09:00", null);
        rendezVousUnique(sec, p2, second.id(), "2026-12-07", "10:00", null);

        liste(sec, "2026-12-07", "2026-12-13").andExpect(jsonPath("$", hasSize(2)));
        liste(sec, "2026-12-07", "2026-12-13", "&praticienId=" + kineA.id()).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].praticien.id").value(kineA.id().toString()));
        liste(sec, "2026-12-07", "2026-12-13", "&praticienId=" + second.id()).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].praticien.nom").value("Imaginaire"));
        liste(sec, "2026-12-07", "2026-12-13", "&praticienId=" + kineB.id()).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        liste(sec, "2026-12-07", "2026-12-13", "&praticienId=pas-un-uuid").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("praticienId")).andExpect(jsonPath("$.errors[0].code").value("INVALID_FORMAT"));
        // filtre patient
        liste(sec, "2026-12-07", "2026-12-13", "&patientId=" + p2).andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].patient.id").value(p2.toString()));
    }

    @Test
    void S3_23_reaffectation_vers_un_praticien_libre_200_occupe_409_inactif_ou_autre_cabinet_400() throws Exception {
        UtilisateurInfo second = secondKineA();
        UtilisateurInfo inactif = kineInactifA();
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID p1 = patient(sec, "Amel");
        UUID p2 = patient(sec, "Sami");
        UUID a = rendezVousUnique(sec, p1, kineA.id(), "2026-12-07", "09:00", null);
        rendezVousUnique(sec, p2, second.id(), "2026-12-14", "09:00", null);
        UUID b = rendezVousUnique(sec, p1, kineA.id(), "2026-12-14", "09:00", null);

        sec.patch(url(a), modif(0, "praticienId", second.id().toString())).andExpect(status().isOk())
                .andExpect(jsonPath("$.praticien.id").value(second.id().toString()));
        assertThat(sql("select details->'praticienId'->>'ancien' from audit_log where action = 'UPDATE_RDV'")).isEqualTo(kineA.id().toString());
        assertThat(sql("select details->'praticienId'->>'nouveau' from audit_log where action = 'UPDATE_RDV'")).isEqualTo(second.id().toString());

        sec.patch(url(b), modif(0, "praticienId", second.id().toString())).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CRENEAU_OCCUPE"));
        for (UUID invalide : List.of(inactif.id(), kineB.id(), secretaireA.id())) {
            sec.patch(url(b), modif(0, "praticienId", invalide.toString())).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("praticienId")).andExpect(jsonPath("$.errors[0].code").value("PRATICIEN_INVALIDE"));
        }
        assertThat(sql("select praticien_id::text from rendez_vous where id = ?", b)).isEqualTo(kineA.id().toString());
    }

    @Test
    void un_praticien_desactive_garde_ses_rendez_vous_visibles_et_aucun_nouveau_a_son_nom() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UtilisateurInfo second = secondKineA();
        UUID p1 = patient(sec, "Amel");
        rendezVousUnique(sec, p1, second.id(), "2026-12-07", "09:00", null);
        proprietaire().update("update utilisateur set actif = false where id = ?", second.id());

        liste(sec, "2026-12-07", "2026-12-13").andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].praticien.id").value(second.id().toString()))
                .andExpect(jsonPath("$[0].praticien.nom").value("Imaginaire"));
        Map<String, Object> nouveau = serie(p1, 1, "TUESDAY", "09:00", "2026-12-08");
        nouveau.put("praticienId", second.id().toString());
        creerSerie(sec, nouveau).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].code").value("PRATICIEN_INVALIDE"));
        // sans praticienId : le seul KINE actif restant est kine.a
        creerSerie(sec, serie(p1, 1, "TUESDAY", "09:00", "2026-12-08")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.rendezVous[0].praticien.id").value(kineA.id().toString()));
    }

    @Test
    void patient_archive_garde_son_rendez_vous_avec_un_resume_vide() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID p1 = patient(sec, "Amel");
        rendezVousUnique(sec, p1, "2026-12-07", "09:00", null);
        proprietaire().update("update patient set archive_le = now() where id = ?", p1);
        ResultActions r = liste(sec, "2026-12-07", "2026-12-13").andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].patient.id").value(p1.toString())).andExpect(jsonPath("$[0].patient.nom").value(""));
        assertThat(texte(r)).doesNotContain("Amel");
    }
}
