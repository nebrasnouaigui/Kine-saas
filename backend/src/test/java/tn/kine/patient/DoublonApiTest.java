package tn.kine.patient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.ClientHttp;

/** Story S2, critères 5, 8, 9 et 11 : détection de doublon (pièce, affiliation, ayants droit), isolation entre cabinets. Données FICTIVES. */
class DoublonApiTest extends PatientTestBase {

    private static Map<String, Object> cin(String nom, String prenom, String numero) {
        return avec(corps(nom, prenom), "typePiece", "CIN", "numeroPiece", numero);
    }

    private static Map<String, Object> assure(String nom, String prenom, String affiliation, String type) {
        Map<String, Object> m = avec(corps(nom, prenom), "numeroAffiliation", affiliation);
        if (type != null) m.put("typeAssure", type);
        return m;
    }

    private ClientHttp secretaire() throws Exception {
        return connecte("secretaire.a@a.example.test");
    }

    // ---- S2-5 : pièce ----

    @Test
    void s2_5_une_piece_deja_presente_donne_409_avec_la_fiche_existante_et_le_champ_en_doublon() throws Exception {
        ClientHttp secretaire = secretaire();
        UUID existant = creer(secretaire, cin("Fictif", "Amel", "00000001"));

        secretaire.post(API, cin("Imaginaire", "Sami", "0000 0001")).andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.code").value("DOUBLON_PATIENT"))
                .andExpect(jsonPath("$.champsEnDoublon", contains("PIECE")))
                .andExpect(jsonPath("$.patientsExistants", hasSize(1)))
                .andExpect(jsonPath("$.patientsExistants[0].id").value(existant.toString()))
                .andExpect(jsonPath("$.patientsExistants[0].nom").value("Fictif"))
                .andExpect(jsonPath("$.patientsExistants[0].consentementRecueilli").value(false))
                .andExpect(jsonPath("$.patientsExistants[0].numeroPiece").doesNotExist())
                .andExpect(jsonPath("$.patientsExistants[0].numeroAffiliation").doesNotExist());

        assertThat(compter("select count(*) from patient")).isEqualTo(1);
        assertThat(compterAudit(cabinetA.id(), "CREATE_PATIENT")).isEqualTo(1);
    }

    @Test
    void s2_5_confirmer_le_doublon_cree_la_fiche() throws Exception {
        ClientHttp secretaire = secretaire();
        creer(secretaire, cin("Fictif", "Amel", "00000001"));

        secretaire.post(API + "?confirmerDoublon=true", cin("Imaginaire", "Sami", "00000001")).andExpect(status().isCreated());

        assertThat(compter("select count(*) from patient where cabinet_id = ?", cabinetA.id())).isEqualTo(2);
    }

    @Test
    void s2_5_un_cin_et_un_passeport_de_meme_valeur_ne_sont_pas_des_doublons() throws Exception {
        ClientHttp secretaire = secretaire();
        creer(secretaire, cin("Fictif", "Amel", "00000001"));

        secretaire.post(API, avec(corps("Imaginaire", "Sami"), "typePiece", "PASSEPORT", "numeroPiece", "00000001")).andExpect(status().isCreated());
        secretaire.post(API, avec(corps("Inventé", "Walid"), "typePiece", "PASSEPORT", "numeroPiece", "00000001")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.champsEnDoublon", contains("PIECE")));
    }

    @Test
    void s2_5_deux_principaux_de_meme_affiliation_donnent_409_AFFILIATION() throws Exception {
        ClientHttp secretaire = secretaire();
        UUID existant = creer(secretaire, assure("Fictif", "Amel", "99000001", "ASSURE_PRINCIPAL"));

        secretaire.post(API, assure("Imaginaire", "Sami", "99 000 001", "ASSURE_PRINCIPAL")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DOUBLON_PATIENT")).andExpect(jsonPath("$.champsEnDoublon", contains("AFFILIATION")))
                .andExpect(jsonPath("$.patientsExistants[0].id").value(existant.toString()));
        // type inconnu : traité comme assuré principal
        secretaire.post(API, assure("Inventé", "Walid", "99000001", null)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.champsEnDoublon", contains("AFFILIATION")));
        assertThat(compter("select count(*) from patient")).isEqualTo(1);
    }

    @Test
    void s2_5_piece_et_affiliation_en_doublon_sont_signalees_ensemble() throws Exception {
        ClientHttp secretaire = secretaire();
        creer(secretaire, avec(assure("Fictif", "Amel", "99000001", "ASSURE_PRINCIPAL"), "typePiece", "CIN", "numeroPiece", "00000001"));

        secretaire.post(API, avec(assure("Imaginaire", "Sami", "99000001", "ASSURE_PRINCIPAL"), "typePiece", "CIN", "numeroPiece", "00000001"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.champsEnDoublon", contains("PIECE", "AFFILIATION")))
                .andExpect(jsonPath("$.patientsExistants", hasSize(1)));
    }

    @Test
    void s2_5_aucun_doublon_n_est_detecte_d_un_cabinet_a_l_autre_et_rien_ne_fuite() throws Exception {
        creer(connecte("secretaire.a@a.example.test"), avec(assure("Fictif", "Amel", "99000001", "ASSURE_PRINCIPAL"), "typePiece", "CIN", "numeroPiece", "00000001"));
        ClientHttp secretaireB = connecte("secretaire.b@b.example.test");

        ResultActions r = secretaireB.post(API, avec(assure("Fictif", "Amel", "99000001", "ASSURE_PRINCIPAL"), "typePiece", "CIN", "numeroPiece", "00000001"))
                .andExpect(status().isCreated());
        assertThat(texte(r)).doesNotContain("patientsExistants").doesNotContain("champsEnDoublon");
    }

    @Test
    void s2_5_un_patient_archive_n_est_pas_un_doublon() throws Exception {
        ClientHttp secretaire = secretaire();
        UUID id = creer(secretaire, cin("Fictif", "Rafik", "00000019"));
        proprietaire().update("update patient set archive_le = now() where id = ?", id);

        secretaire.post(API, cin("Imaginaire", "Sami", "00000019")).andExpect(status().isCreated());
    }

    // ---- S2-8 et S2-9 : ayants droit ----

    @Test
    void s2_9_deux_ayants_droit_de_meme_affiliation_sont_acceptes_sans_avertissement() throws Exception {
        ClientHttp secretaire = secretaire();
        creer(secretaire, assure("Fictif", "Amel", "99000001", "ASSURE_PRINCIPAL"));

        secretaire.post(API, assure("Fictif", "Karim", "99000001", "AYANT_DROIT")).andExpect(status().isCreated());
        secretaire.post(API, assure("Fictif", "Nour", "99000001", "AYANT_DROIT")).andExpect(status().isCreated());
        assertThat(compter("select count(*) from patient where affiliation_bidx is not null")).isEqualTo(3);
    }

    @Test
    void s2_9_l_ayant_droit_reste_signale_pour_la_piece_d_identite() throws Exception {
        ClientHttp secretaire = secretaire();
        creer(secretaire, avec(assure("Fictif", "Amel", "99000001", "ASSURE_PRINCIPAL"), "typePiece", "CIN", "numeroPiece", "00000001"));

        secretaire.post(API, avec(assure("Fictif", "Karim", "99000001", "AYANT_DROIT"), "typePiece", "CIN", "numeroPiece", "00000001"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.champsEnDoublon", contains("PIECE")));
    }

    @Test
    void s2_9_un_principal_n_est_pas_en_doublon_avec_un_ayant_droit_seul() throws Exception {
        ClientHttp secretaire = secretaire();
        creer(secretaire, assure("Fictif", "Karim", "99000001", "AYANT_DROIT"));

        secretaire.post(API, assure("Fictif", "Amel", "99000001", "ASSURE_PRINCIPAL")).andExpect(status().isCreated());
    }

    @Test
    void s2_8_modifier_le_type_d_assure_applique_la_regle_ayant_droit_vers_principal_409_principal_vers_ayant_droit_200() throws Exception {
        ClientHttp secretaire = secretaire();
        creer(secretaire, assure("Fictif", "Amel", "99000001", "ASSURE_PRINCIPAL"));
        UUID enfant = creer(secretaire, assure("Fictif", "Karim", "99000001", "AYANT_DROIT"));

        secretaire.put(API + "/" + enfant, avec(assure("Fictif", "Karim", "99000001", "ASSURE_PRINCIPAL"), "version", 0)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DOUBLON_PATIENT")).andExpect(jsonPath("$.champsEnDoublon", contains("AFFILIATION")));
        assertThat(proprietaire().queryForObject("select type_assure from patient where id = ?", String.class, enfant)).isEqualTo("AYANT_DROIT");
        secretaire.put(API + "/" + enfant + "?confirmerDoublon=true", avec(assure("Fictif", "Karim", "99000001", "ASSURE_PRINCIPAL"), "version", 0))
                .andExpect(status().isOk()).andExpect(jsonPath("$.typeAssure").value("ASSURE_PRINCIPAL"));

        // principal -> ayant droit : plus aucune comparaison d'affiliation, 200
        UUID principal = creer(secretaire, assure("Imaginaire", "Sami", "99000004", "ASSURE_PRINCIPAL"));
        secretaire.put(API + "/" + principal, avec(assure("Imaginaire", "Sami", "99000004", "AYANT_DROIT"), "version", 0)).andExpect(status().isOk());
    }

    @Test
    void s2_8_modifier_ne_signale_pas_la_fiche_elle_meme_ni_un_doublon_deja_connu_quand_on_ne_touche_pas_a_la_piece() throws Exception {
        ClientHttp secretaire = secretaire();
        creer(secretaire, cin("Fictif", "Amel", "00000001"));
        UUID bis = creer(secretaire, cin("Fictif", "Bis", "00000001"), true);

        // même pièce, nom modifié seulement : aucune alerte (la pièce n'a pas changé)
        secretaire.put(API + "/" + bis, avec(cin("Fictif", "Ter", "00000001"), "version", 0)).andExpect(status().isOk()).andExpect(jsonPath("$.prenom").value("Ter"));
        // la fiche ne se compare pas à elle-même
        secretaire.put(API + "/" + bis, avec(cin("Fictif", "Ter", "0000 0001"), "version", 1)).andExpect(status().isOk());
        // changer la pièce vers une pièce déjà prise : 409
        UUID autre = creer(secretaire, cin("Imaginaire", "Sami", "00000002"));
        secretaire.put(API + "/" + autre, avec(cin("Imaginaire", "Sami", "00000001"), "version", 0)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.champsEnDoublon", contains("PIECE")));
    }

    // ---- recherche exacte par index aveugle ----

    @Test
    void s2_8_la_recherche_par_affiliation_renvoie_le_principal_et_les_ayants_droit() throws Exception {
        ClientHttp secretaire = secretaire();
        creer(secretaire, assure("Fictif", "Amel", "99000001", "ASSURE_PRINCIPAL"));
        creer(secretaire, assure("Fictif", "Karim", "99000001", "AYANT_DROIT"));
        creer(secretaire, assure("Fictif", "Nour", "99000001", "AYANT_DROIT"));
        creer(secretaire, assure("Imaginaire", "Sami", "99000004", "ASSURE_PRINCIPAL"));

        secretaire.get(API + "?numeroAffiliation=99000001").andExpect(jsonPath("$.totalElements").value(3));
        secretaire.get(API + "?numeroAffiliation=99 000-001").andExpect(jsonPath("$.totalElements").value(3));
        secretaire.get(API + "?numeroAffiliation=99000099").andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void s2_5_la_recherche_par_piece_distingue_cin_et_passeport_et_sans_type_cherche_dans_les_deux() throws Exception {
        ClientHttp secretaire = secretaire();
        creer(secretaire, cin("Fictif", "Amel", "00000001"));
        creer(secretaire, avec(corps("Inventé", "Walid"), "typePiece", "PASSEPORT", "numeroPiece", "00000001"));
        creer(secretaire, cin("Imaginaire", "Sami", "00000002"));

        secretaire.get(API + "?numeroPiece=00000001&typePiece=CIN").andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].nom").value("Fictif"));
        secretaire.get(API + "?numeroPiece=00000001&typePiece=PASSEPORT").andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].nom").value("Inventé"));
        secretaire.get(API + "?numeroPiece=0000 0001").andExpect(jsonPath("$.totalElements").value(2));
        secretaire.get(API + "?numeroPiece=00000003").andExpect(jsonPath("$.totalElements").value(0));
        secretaire.get(API + "?numeroPiece=---").andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
    }

    // ---- S2-11 ----

    @Test
    void s2_11_deux_patients_hors_cnam_ne_sont_jamais_en_doublon_d_affiliation_meme_avec_le_meme_nom() throws Exception {
        ClientHttp secretaire = secretaire();
        creer(secretaire, corps("Simulé", "Mariem"));
        secretaire.post(API, corps("Simulé", "Mariem")).andExpect(status().isCreated());
        secretaire.post(API, avec(corps("Simulé", "Tarek"), "typeAssure", "ASSURE_PRINCIPAL")).andExpect(status().isCreated());
        secretaire.post(API, avec(corps("Simulé", "Salma"), "typeAssure", "ASSURE_PRINCIPAL")).andExpect(status().isCreated());
    }

    /** Aide : création avec confirmation explicite du doublon (le jeu de test construit volontairement un doublon de pièce). */
    private UUID creer(ClientHttp client, Map<String, Object> corps, boolean confirmer) throws Exception {
        ResultActions r = client.post(API + "?confirmerDoublon=" + confirmer, corps).andExpect(status().isCreated());
        return UUID.fromString(lire(r, "$.id"));
    }

    @Test
    void la_liste_des_codes_de_champ_en_doublon_est_triee_et_sans_repetition() throws Exception {
        ClientHttp secretaire = secretaire();
        creer(secretaire, avec(assure("Fictif", "Amel", "99000001", "ASSURE_PRINCIPAL"), "typePiece", "CIN", "numeroPiece", "00000001"));
        creer(secretaire, avec(assure("Fictif", "Bis", "99000001", "ASSURE_PRINCIPAL"), "typePiece", "CIN", "numeroPiece", "00000001"), true);

        var r = secretaire.post(API, avec(assure("Troisième", "Fictif", "99000001", "ASSURE_PRINCIPAL"), "typePiece", "CIN", "numeroPiece", "00000001"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.patientsExistants", hasSize(2)));
        List<String> champs = lire(r, "$.champsEnDoublon");
        assertThat(champs).containsExactly("PIECE", "AFFILIATION");
    }
}
