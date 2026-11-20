package tn.kine.patient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/** Story S2, critères 1, 2, 3, 6, 7, 11, 12, 13 et 14 (politique par défaut) côté API, sur deux cabinets. Données FICTIVES. */
class PatientApiTest extends PatientTestBase {

    // ---- S2-1 ----

    @Test
    void s2_1_la_secretaire_cree_une_fiche_avec_nom_prenom_telephone_et_l_action_est_auditee() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");

        var r = secretaire.post(API, corps("Fictif", "Amel", "00 000 101")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.nom").value("Fictif"))
                .andExpect(jsonPath("$.prenom").value("Amel"))
                .andExpect(jsonPath("$.telephone").value("00 000 101"))
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.consentementRecueilli").value(false))
                .andExpect(jsonPath("$.consentement").value(nullValue()))
                .andExpect(jsonPath("$.champsManquants", contains("PIECE_IDENTITE", "PRESCRIPTEUR_OU_PATHOLOGIE")))
                .andExpect(jsonPath("$.numeroPiece").value(nullValue()))
                .andExpect(jsonPath("$.numeroAffiliation").value(nullValue()))
                .andExpect(jsonPath("$.typeAssure").value(nullValue()))
                .andExpect(jsonPath("$.typePiece").value(nullValue()))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());
        UUID id = UUID.fromString(lire(r, "$.id"));

        assertThat(compter("select count(*) from patient where id = ? and cabinet_id = ?", id, cabinetA.id())).isEqualTo(1);
        assertThat(compter("select count(*) from patient where cabinet_id = ?", cabinetB.id())).isZero();
        assertThat(compter("select count(*) from audit_log where cabinet_id = ? and action = 'CREATE_PATIENT' and patient_id = ? and ressource_id = ?"
                + " and ressource_type = 'PATIENT' and utilisateur_id = ?", cabinetA.id(), id, id, secretaireA.id())).isEqualTo(1);
    }

    // ---- S2-2 ----

    @Test
    void s2_2_sans_nom_prenom_ni_telephone_une_erreur_REQUIRED_par_champ_et_rien_n_est_ecrit() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");

        secretaire.post(API, Map.of("adresse", "1 rue Imaginaire")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors", hasSize(3)))
                .andExpect(jsonPath("$.errors[?(@.field=='nom')].code").value(contains("REQUIRED")))
                .andExpect(jsonPath("$.errors[?(@.field=='prenom')].code").value(contains("REQUIRED")))
                .andExpect(jsonPath("$.errors[?(@.field=='telephone')].code").value(contains("REQUIRED")));
        secretaire.post(API, corps("   ", "Amel", "00 000 101")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("nom")).andExpect(jsonPath("$.errors[0].code").value("REQUIRED"));

        assertThat(compter("select count(*) from patient")).isZero();
        assertThat(compterAudit(cabinetA.id(), "CREATE_PATIENT")).isZero();
    }

    @Test
    void s2_2_longueur_date_future_et_telephone_invalides() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");

        secretaire.post(API, corps("x".repeat(101), "Amel")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("nom")).andExpect(jsonPath("$.errors[0].code").value("INVALID_LENGTH"));
        secretaire.post(API, avec(corps("Fictif", "Amel"), "dateNaissance", "2999-01-01")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("dateNaissance")).andExpect(jsonPath("$.errors[0].code").value("DATE_FUTURE"));
        secretaire.post(API, corps("Fictif", "Amel", "pas un numéro")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("telephone")).andExpect(jsonPath("$.errors[0].code").value("INVALID_FORMAT"));
        secretaire.post(API, avec(corps("Fictif", "Amel"), "dateNaissance", "pas-une-date")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        assertThat(compter("select count(*) from patient")).isZero();
    }

    @Test
    void s2_2_l_absence_de_piece_de_prescripteur_et_de_pathologie_n_est_pas_une_erreur() throws Exception {
        connecte("secretaire.a@a.example.test").post(API, corps("Fictif", "Amel")).andExpect(status().isCreated());
    }

    // ---- S2-3 ----

    @Test
    void s2_3_recherche_insensible_a_la_casse_et_aux_accents_limitee_au_cabinet() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        creer(secretaire, corps("Ben Salah", "Exemple", "00 000 201"));
        creer(secretaire, corps("Imaginaire", "Sami", "00 000 202"));
        creer(secretaire, corps("Fictif", "Amel", "00 000 203"));
        creer(secretaire, corps("تَجْرِيبِي", "سلمى", "00 000 204"));
        creer(connecte("secretaire.b@b.example.test"), corps("Ben Salah", "Autre", "00 000 205")); // cabinet B : jamais visible

        for (String q : List.of("ben sal", "BEN", "bén", "salah ben", "BÉN SÂLAH")) {
            secretaire.get(API + "?q=" + q).andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalElements").value(1))
                    .andExpect(jsonPath("$.content[0].nom").value("Ben Salah"))
                    .andExpect(jsonPath("$.content[0].prenom").value("Exemple"));
        }
        secretaire.get(API + "?q=" + "تجريبي").andExpect(jsonPath("$.totalElements").value(1));
        secretaire.get(API + "?q=00000202").andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].nom").value("Imaginaire"));
        secretaire.get(API + "?q=introuvable").andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.content", hasSize(0)));
        secretaire.get(API).andExpect(jsonPath("$.totalElements").value(4)); // sans q : liste du cabinet, jamais celui de B
    }

    @Test
    void s2_3_la_liste_est_triee_paginee_et_ne_revele_ni_piece_ni_affiliation() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        creer(secretaire, avec(corps("Zeta", "Un"), "typePiece", "CIN", "numeroPiece", "00000001", "numeroAffiliation", "99000001"));
        creer(secretaire, corps("Alpha", "Deux"));
        creer(secretaire, corps("Alpha", "Un"));

        secretaire.get(API + "?size=2&page=0").andExpect(jsonPath("$.content", hasSize(2))).andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.page").value(0)).andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.content[0].nom").value("Alpha")).andExpect(jsonPath("$.content[0].prenom").value("Deux"))
                .andExpect(jsonPath("$.content[1].prenom").value("Un"));
        secretaire.get(API + "?size=2&page=1").andExpect(jsonPath("$.content", hasSize(1))).andExpect(jsonPath("$.content[0].nom").value("Zeta"))
                .andExpect(jsonPath("$.content[0].numeroPiece").doesNotExist()).andExpect(jsonPath("$.content[0].numeroAffiliation").doesNotExist())
                .andExpect(jsonPath("$.content[0].consentementRecueilli").value(false))
                .andExpect(jsonPath("$.content[0].champsManquants", contains("PRESCRIPTEUR_OU_PATHOLOGIE")));
        secretaire.get(API + "?size=101").andExpect(status().isBadRequest());
        secretaire.get(API + "?page=-1").andExpect(status().isBadRequest());
        secretaire.get(API + "?page=2147483647&size=100").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        secretaire.get(API + "?page=10001").andExpect(status().isBadRequest());
        secretaire.get(API + "?page=10000").andExpect(status().isOk());
        secretaire.get(API + "?numeroPiece=" + "1".repeat(31)).andExpect(status().isBadRequest());
        secretaire.get(API + "?numeroAffiliation=" + "1".repeat(31)).andExpect(status().isBadRequest());
        secretaire.get(API + "?q=" + "a".repeat(101)).andExpect(status().isBadRequest());
        secretaire.get(API + "?typePiece=INCONNU").andExpect(status().isBadRequest());
    }

    @Test
    void s2_3_un_patient_archive_n_apparait_pas_dans_les_recherches() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID id = creer(secretaire, corps("Fictif", "Rafik"));
        creer(secretaire, corps("Fictif", "Sarra"));
        proprietaire().update("update patient set archive_le = now() where id = ?", id);

        secretaire.get(API + "?q=fictif").andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].prenom").value("Sarra"));
    }

    @Test
    void s2_3_la_recherche_est_auditee_sans_le_terme_recherche() throws Exception {
        ClientHttp kine = connecte("kine.a@a.example.test");
        creer(kine, corps("Ben Salah", "Exemple"));

        kine.get(API + "?q=ben salah").andExpect(status().isOk());

        assertThat(compter("select count(*) from audit_log where cabinet_id = ? and action = 'SEARCH_PATIENT' and ressource_type = 'PATIENT'"
                + " and patient_id is null and details = '{\"resultats\": 1}'::jsonb", cabinetA.id())).isEqualTo(1);
        assertThat(compter("select count(*) from audit_log where details::text ilike '%salah%' or details::text ilike '%ben%'")).isZero();
    }

    // ---- S2-6 ----

    @Test
    void s2_6_la_lecture_est_auditee_READ_PATIENT_avec_l_identifiant_du_patient() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID id = creer(secretaire, corps("Fictif", "Amel"));

        secretaire.get(API + "/" + id).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.nom").value("Fictif")).andExpect(jsonPath("$.version").value(0));

        assertThat(compter("select count(*) from audit_log where cabinet_id = ? and action = 'READ_PATIENT' and patient_id = ? and ressource_id = ?"
                + " and ressource_type = 'PATIENT' and utilisateur_id = ?", cabinetA.id(), id, id, secretaireA.id())).isEqualTo(1);
    }

    @Test
    void s2_6_la_modification_est_auditee_avec_les_noms_des_champs_jamais_les_valeurs() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID id = creer(secretaire, corps("Fictif", "Amel", "00 000 101"));

        secretaire.put(API + "/" + id, avec(corps("Imaginaire", "Amel", "00 000 999"), "version", 0)).andExpect(status().isOk())
                .andExpect(jsonPath("$.nom").value("Imaginaire")).andExpect(jsonPath("$.version").value(1));

        assertThat(compter("select count(*) from audit_log where action = 'UPDATE_PATIENT' and patient_id = ? and ressource_id = ?"
                + " and details = '{\"champs\": [\"nom\", \"telephone\"]}'::jsonb", id, id)).isEqualTo(1);
        assertThat(compter("select count(*) from audit_log where details::text ilike '%Imaginaire%' or details::text like '%999%'")).isZero();
        assertThat(proprietaire().queryForObject("select recherche from patient where id = ?", String.class, id)).isEqualTo("imaginaire amel 00000999");
    }

    @Test
    void s2_6_une_modification_sans_changement_n_ecrit_ni_version_ni_audit() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID id = creer(secretaire, corps("Fictif", "Amel"));

        secretaire.put(API + "/" + id, avec(corps("Fictif", "Amel"), "version", 0)).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(0));

        assertThat(compterAudit(cabinetA.id(), "UPDATE_PATIENT")).isZero();
    }

    @Test
    void s2_6_modifier_valide_comme_a_la_creation_et_un_id_inconnu_donne_404() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID id = creer(secretaire, corps("Fictif", "Amel"));

        secretaire.put(API + "/" + id, avec(corps("", "Amel"), "version", 0)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("nom"));
        secretaire.put(API + "/" + id, corps("Fictif", "Amel")).andExpect(status().isBadRequest()); // version obligatoire
        secretaire.put(API + "/" + UUID.randomUUID(), avec(corps("Fictif", "Amel"), "version", 0)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE"));
        secretaire.get(API + "/" + UUID.randomUUID()).andExpect(status().isNotFound());
        secretaire.get(API + "/pas-un-uuid").andExpect(status().isBadRequest());
    }

    // ---- S2-7 ----

    @Test
    void s2_7_piece_et_affiliation_sont_chiffrees_au_repos_et_relues_en_clair_par_l_api() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID cin = creer(secretaire, avec(corps("Fictif", "Amel"), "typePiece", "CIN", "numeroPiece", "00000001", "numeroAffiliation", "99000001",
                "typeAssure", "ASSURE_PRINCIPAL"));
        UUID passeport = creer(secretaire, avec(corps("Imaginaire", "Sami"), "typePiece", "PASSEPORT", "numeroPiece", "XX000006"));

        for (UUID id : List.of(cin, passeport)) {
            Map<String, Object> ligne = proprietaire().queryForMap(
                    "select numero_piece_chiffre, piece_bidx, numero_affiliation_chiffre, affiliation_bidx, recherche from patient where id = ?", id);
            String piece = (String) ligne.get("numero_piece_chiffre");
            assertThat(piece).startsWith("v2:").doesNotContain("00000001").doesNotContain("XX000006");
            assertThat((String) ligne.get("piece_bidx")).hasSize(64).doesNotContain("00000001").doesNotContain("XX000006");
            assertThat((String) ligne.get("recherche")).doesNotContain("00000001").doesNotContain("xx000006");
        }
        Map<String, Object> ligne = proprietaire().queryForMap("select numero_affiliation_chiffre, affiliation_bidx from patient where id = ?", cin);
        assertThat((String) ligne.get("numero_affiliation_chiffre")).startsWith("v2:").doesNotContain("99000001");
        assertThat((String) ligne.get("affiliation_bidx")).hasSize(64).doesNotContain("99000001");

        secretaire.get(API + "/" + cin).andExpect(jsonPath("$.numeroPiece").value("00000001")).andExpect(jsonPath("$.typePiece").value("CIN"))
                .andExpect(jsonPath("$.numeroAffiliation").value("99000001")).andExpect(jsonPath("$.typeAssure").value("ASSURE_PRINCIPAL"));
        secretaire.get(API + "/" + passeport).andExpect(jsonPath("$.numeroPiece").value("XX000006")).andExpect(jsonPath("$.typePiece").value("PASSEPORT"));
    }

    @Test
    void s2_7_un_patient_sans_affiliation_a_des_colonnes_vides_et_se_lit_sans_erreur() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID id = creer(secretaire, corps("Fictif", "Amel"));

        Map<String, Object> ligne = proprietaire().queryForMap(
                "select numero_affiliation_chiffre, affiliation_bidx, numero_piece_chiffre, piece_bidx, type_piece, type_assure from patient where id = ?", id);
        assertThat(ligne.values()).containsOnlyNulls();
        secretaire.get(API + "/" + id).andExpect(status().isOk()).andExpect(jsonPath("$.numeroAffiliation").value(nullValue()));
    }

    @Test
    void s2_7_l_index_aveugle_est_propre_au_cabinet() throws Exception {
        UUID a = creer(connecte("secretaire.a@a.example.test"), avec(corps("Fictif", "Amel"), "typePiece", "CIN", "numeroPiece", "00000001"));
        UUID b = creer(connecte("secretaire.b@b.example.test"), avec(corps("Fictif", "Amel"), "typePiece", "CIN", "numeroPiece", "00000001"));

        String bidxA = proprietaire().queryForObject("select piece_bidx from patient where id = ?", String.class, a);
        String bidxB = proprietaire().queryForObject("select piece_bidx from patient where id = ?", String.class, b);
        assertThat(bidxA).isNotEqualTo(bidxB);
    }

    @Test
    void s2_7_une_affiliation_sans_caractere_exploitable_est_refusee_car_non_indexable() throws Exception {
        connecte("secretaire.a@a.example.test").post(API, avec(corps("Fictif", "Amel"), "numeroAffiliation", "---"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("numeroAffiliation"))
                .andExpect(jsonPath("$.errors[0].code").value("INVALID_FORMAT"));
        assertThat(compter("select count(*) from patient")).isZero();
    }

    // ---- S2-11 ----

    @Test
    void s2_11_un_patient_hors_cnam_se_cree_sans_affiliation_ni_type_et_sans_conflit_meme_deux_fois() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");

        secretaire.post(API, corps("Simulé", "Mariem")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.numeroAffiliation").value(nullValue())).andExpect(jsonPath("$.typeAssure").value(nullValue()));
        secretaire.post(API, corps("Simulé", "Tarek")).andExpect(status().isCreated());
        secretaire.post(API, avec(corps("Témoin", "Salma"), "numeroAffiliation", "  ", "typeAssure", null)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.numeroAffiliation").value(nullValue()));
        assertThat(compter("select count(*) from patient where affiliation_bidx is not null")).isZero();
    }

    // ---- S2-12 ----

    @Test
    void s2_12_passeport_avec_numero_enregistre_ni_type_ni_numero_enregistre_aussi() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        secretaire.post(API, avec(corps("Inventé", "Walid"), "typePiece", "PASSEPORT", "numeroPiece", "XX000006")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.typePiece").value("PASSEPORT")).andExpect(jsonPath("$.numeroPiece").value("XX000006"));
        secretaire.post(API, corps("Inventée", "Hana")).andExpect(status().isCreated());
    }

    @Test
    void s2_12_type_sans_numero_ou_numero_sans_type_donne_400_REQUIRED_sur_le_champ_manquant() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        secretaire.post(API, avec(corps("Fictif", "Amel"), "typePiece", "CIN")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasSize(1))).andExpect(jsonPath("$.errors[0].field").value("numeroPiece"))
                .andExpect(jsonPath("$.errors[0].code").value("REQUIRED"));
        secretaire.post(API, avec(corps("Fictif", "Amel"), "numeroPiece", "00000001")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasSize(1))).andExpect(jsonPath("$.errors[0].field").value("typePiece"))
                .andExpect(jsonPath("$.errors[0].code").value("REQUIRED"));
        secretaire.post(API, avec(corps("Fictif", "Amel"), "typePiece", "CIN", "numeroPiece", "12")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].code").value("INVALID_LENGTH"));
        secretaire.post(API, avec(corps("Fictif", "Amel"), "typePiece", "VISA", "numeroPiece", "00000001")).andExpect(status().isBadRequest());
        assertThat(compter("select count(*) from patient")).isZero();
    }

    @Test
    void s2_12_le_serveur_normalise_puis_valide_le_numero_de_piece() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        // séparateurs et casse : acceptés (5 à 20 alphanumériques APRÈS normalisation)
        UUID id = creer(secretaire, avec(corps("Fictif", "Amel"), "typePiece", "PASSEPORT", "numeroPiece", " xx-000 006 "));
        assertThat(compter("select count(*) from patient where id = ? and piece_bidx is not null", id)).isEqualTo(1);
        // même pièce saisie autrement : doublon détecté sur la valeur normalisée
        secretaire.post(API, avec(corps("Fictif", "Autre"), "typePiece", "PASSEPORT", "numeroPiece", "XX 000/006")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.champsEnDoublon[0]").value("PIECE"));
        // 4 alphanumériques seulement après normalisation : refusé, même si la saisie brute fait plus de 5 caractères
        secretaire.post(API, avec(corps("Fictif", "Trois"), "typePiece", "CIN", "numeroPiece", "1-2 3/4")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("numeroPiece")).andExpect(jsonPath("$.errors[0].code").value("INVALID_LENGTH"));
        // 21 alphanumériques : refusé
        secretaire.post(API, avec(corps("Fictif", "Quatre"), "typePiece", "CIN", "numeroPiece", "1".repeat(21))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].code").value("INVALID_LENGTH"));
    }

    @Test
    void s2_12_modifier_la_piece_met_a_jour_l_index_aveugle_et_la_retirer_le_vide() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID id = creer(secretaire, avec(corps("Fictif", "Amel"), "typePiece", "CIN", "numeroPiece", "00000001"));
        String avant = proprietaire().queryForObject("select piece_bidx from patient where id = ?", String.class, id);

        secretaire.put(API + "/" + id, avec(corps("Fictif", "Amel"), "typePiece", "PASSEPORT", "numeroPiece", "XX000006", "version", 0))
                .andExpect(status().isOk()).andExpect(jsonPath("$.typePiece").value("PASSEPORT")).andExpect(jsonPath("$.version").value(1));
        String apres = proprietaire().queryForObject("select piece_bidx from patient where id = ?", String.class, id);
        assertThat(apres).isNotEqualTo(avant).hasSize(64);

        secretaire.put(API + "/" + id, avec(corps("Fictif", "Amel"), "version", 1)).andExpect(status().isOk()).andExpect(jsonPath("$.numeroPiece").value(nullValue()));
        assertThat(proprietaire().queryForMap("select type_piece, numero_piece_chiffre, piece_bidx from patient where id = ?", id).values()).containsOnlyNulls();
    }

    // ---- S2-13 et S2-14 ----

    @Test
    void s2_13_prescripteur_seul_pathologie_seule_ou_les_deux_sont_enregistres_et_renvoyes() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        secretaire.post(API, avec(corps("Fictif", "Un"), "medecinPrescripteur", "Dr Imaginaire")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.medecinPrescripteur").value("Dr Imaginaire")).andExpect(jsonPath("$.pathologie").value(nullValue()));
        secretaire.post(API, avec(corps("Fictif", "Deux"), "pathologie", "lombalgie (exemple)")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.pathologie").value("lombalgie (exemple)")).andExpect(jsonPath("$.medecinPrescripteur").value(nullValue()));
        var r = secretaire.post(API, avec(corps("Fictif", "Trois"), "medecinPrescripteur", "Dr Imaginaire", "pathologie", "lombalgie (exemple)"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.medecinPrescripteur").value("Dr Imaginaire"))
                .andExpect(jsonPath("$.pathologie").value("lombalgie (exemple)"));
        secretaire.get(API + "/" + lire(r, "$.id")).andExpect(jsonPath("$.pathologie").value("lombalgie (exemple)"));
    }

    @Test
    void s2_14_fiche_sans_piece_signalee_fiche_complete_sans_signal_politique_par_defaut() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        secretaire.post(API, avec(corps("Fictif", "Un"), "medecinPrescripteur", "Dr Imaginaire")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.champsManquants", contains("PIECE_IDENTITE")));
        secretaire.post(API, avec(corps("Fictif", "Deux"), "typePiece", "CIN", "numeroPiece", "00000002")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.champsManquants", contains("PRESCRIPTEUR_OU_PATHOLOGIE")));
        secretaire.post(API, avec(corps("Fictif", "Trois"), "typePiece", "CIN", "numeroPiece", "00000003", "pathologie", "lombalgie (exemple)"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.champsManquants", hasSize(0)));
        // un patient hors CNAM sans affiliation n'est PAS « incomplet » pour cette raison (S2-11)
        secretaire.post(API, avec(corps("Fictif", "Quatre"), "typePiece", "CIN", "numeroPiece", "00000004", "medecinPrescripteur", "Dr Imaginaire"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.champsManquants", hasSize(0)));
    }

    // ---- verrou optimiste ----

    @Test
    void une_modification_avec_une_ancienne_version_donne_409_VERSION_CONFLICT_et_ne_change_rien() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID id = creer(secretaire, corps("Fictif", "Amel"));
        secretaire.put(API + "/" + id, avec(corps("Premier", "Amel"), "version", 0)).andExpect(status().isOk());

        secretaire.put(API + "/" + id, avec(corps("Second", "Amel"), "version", 0)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));

        assertThat(proprietaire().queryForObject("select nom from patient where id = ?", String.class, id)).isEqualTo("Premier");
        assertThat(compterAudit(cabinetA.id(), "UPDATE_PATIENT")).isEqualTo(1);
    }

    @Test
    void les_dates_de_naissance_et_l_adresse_sont_enregistrees() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        secretaire.post(API, avec(corps("Fictif", "Amel"), "dateNaissance", "1990-05-17", "adresse", "1 rue Imaginaire, Ville Fictive"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.dateNaissance").value("1990-05-17"))
                .andExpect(jsonPath("$.adresse").value("1 rue Imaginaire, Ville Fictive")).andExpect(jsonPath("$.createdAt").value(startsWith("20")));
    }
}
