package tn.kine.premierspas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.facturation.FacturationTestBase;
import tn.kine.support.ClientHttp;

/**
 * S-UI-4a B2 : API des premiers pas (plan S-UI section 7), Testcontainers PostgreSQL. L'identité vient de la session ; la checklist est calculée à la lecture ;
 * seule la préférence de masquage est stockée. Données fictives uniquement.
 */
class PremiersPasControllerTest extends FacturationTestBase {

    private static final String GET = "/api/v1/moi/premiers-pas";
    private static final String PUT = "/api/v1/moi/premiers-pas/masquage";
    private static final String KINE_A = "kine.a@a.example.test";
    private static final String SECRETAIRE_A = "secretaire.a@a.example.test";

    @BeforeEach
    void horlogeFixe() {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
    }

    private int lignes() {
        return compter("select count(*) from onboarding_utilisateur");
    }

    private static List<String> codes(String corps) {
        return JsonPath.read(corps, "$.etapes[*].code");
    }

    private static boolean fait(String corps, String code) {
        List<Boolean> v = JsonPath.read(corps, "$.etapes[?(@.code=='" + code + "')].fait");
        return v.get(0);
    }

    // --- sécurité ---

    @Test
    void get_sans_session_donne_401() throws Exception {
        client().get(GET).andExpect(status().isUnauthorized());
    }

    @Test
    void put_sans_session_donne_401() throws Exception {
        ClientHttp anonyme = client();
        anonyme.get(GET).andExpect(status().isUnauthorized()); // pose le cookie XSRF-TOKEN : sans lui, le CSRF (403) précéderait l'authentification
        anonyme.put(PUT, Map.of("masquee", true)).andExpect(status().isUnauthorized());
    }

    @Test
    void put_sans_jeton_csrf_donne_403_et_n_ecrit_rien() throws Exception {
        ClientHttp c = connecte(KINE_A);
        c.sansCsrf().put(PUT, Map.of("masquee", true)).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CSRF_INVALIDE"));
        assertThat(lignes()).isZero();
    }

    @Test
    void put_sans_champ_masquee_donne_400_problem_detail() throws Exception {
        connecte(KINE_A).put(PUT, Map.of()).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        assertThat(lignes()).isZero();
    }

    // --- lecture ---

    @Test
    void un_cabinet_vide_donne_0_sur_5_avec_le_contrat_exact() throws Exception {
        String corps = texte(connecte(KINE_A).get(GET).andExpect(status().isOk())
                .andExpect(jsonPath("$.faites").value(0)).andExpect(jsonPath("$.total").value(5)).andExpect(jsonPath("$.masquee").value(false)));
        assertThat(codes(corps)).containsExactly("TARIF_DUREE", "PREMIER_PATIENT", "PREMIERE_PLANIFICATION", "PREMIERE_PEC", "PREMIER_ENCAISSEMENT");
        Map<String, Object> etape = JsonPath.read(corps, "$.etapes[0]");
        assertThat(etape.keySet()).containsExactlyInAnyOrder("code", "fait", "droitRequis", "lienFront");
        Map<String, Object> racine = JsonPath.read(corps, "$");
        assertThat(racine.keySet()).containsExactlyInAnyOrder("etapes", "faites", "total", "masquee");
        assertThat(JsonPath.<String>read(corps, "$.etapes[0].droitRequis")).isEqualTo("CABINET_PARAMETRER");
        assertThat(JsonPath.<String>read(corps, "$.etapes[0].lienFront")).isEqualTo("/parametres");
    }

    @Test
    void lire_une_checklist_incomplete_n_ecrit_ni_ligne_ni_audit() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        int audit = compter("select count(*) from audit_log where cabinet_id = ?", cabinetA.id());
        kine.get(GET).andExpect(status().isOk());
        assertThat(lignes()).isZero();
        assertThat(compter("select count(*) from audit_log where cabinet_id = ?", cabinetA.id())).isEqualTo(audit);
    }

    @Test
    void un_patient_fait_passer_a_1_sur_5_sans_renvoyer_de_donnee_de_sante() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        patient(kine, "Amel");
        String corps = texte(kine.get(GET).andExpect(status().isOk()).andExpect(jsonPath("$.faites").value(1)));
        assertThat(fait(corps, "PREMIER_PATIENT")).isTrue();
        assertThat(fait(corps, "PREMIERE_PLANIFICATION")).isFalse();
        assertThat(corps).doesNotContain("Amel").doesNotContain("Fictif");
    }

    @Test
    void le_tarif_par_defaut_fait_l_etape_tarif() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        definirTarifParDefaut(kine, 25_000);
        assertThat(fait(texte(kine.get(GET)), "TARIF_DUREE")).isTrue();
    }

    @Test
    void une_serie_fait_l_etape_planification() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        creerSerie(kine, serie(patient(kine, "Amel"), 3, LUN_MER_VEN, "09:00", "2026-12-08")).andExpect(status().isCreated());
        assertThat(fait(texte(kine.get(GET)), "PREMIERE_PLANIFICATION")).isTrue();
    }

    @Test
    void un_patient_archive_ne_compte_pas() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        patient(kine, "Amel");
        proprietaire().update("update patient set archive_le = now() where cabinet_id = ?", cabinetA.id());
        assertThat(fait(texte(kine.get(GET)), "PREMIER_PATIENT")).isFalse();
    }

    @Test
    void parcours_complet_5_sur_5_puis_la_fin_est_montree_une_fois_puis_masquee_par_le_serveur() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        definirTarifParDefaut(kine, 26_500);
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        String avant = texte(kine.get(GET));
        assertThat(fait(avant, "PREMIERE_PEC")).isTrue();
        assertThat(fait(avant, "PREMIERE_PLANIFICATION")).isTrue();
        assertThat(fait(avant, "PREMIER_ENCAISSEMENT")).as("aucun paiement encore").isFalse();
        payer(kine, enc, 10_000, "ESPECES").andExpect(status().isCreated());

        kine.get(GET).andExpect(jsonPath("$.faites").value(5)).andExpect(jsonPath("$.total").value(5)).andExpect(jsonPath("$.masquee").value(false));
        assertThat(lignes()).as("la visite de fin est mémorisée").isEqualTo(1);
        kine.get(GET).andExpect(jsonPath("$.faites").value(5)).andExpect(jsonPath("$.masquee").value(true));
    }

    @Test
    void secretaire_pas_d_etape_pec_et_tarif_manquant_bloque_sans_lien() throws Exception {
        String corps = texte(connecte(SECRETAIRE_A).get(GET).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(4)));
        assertThat(codes(corps)).containsExactly("TARIF_DUREE", "PREMIER_PATIENT", "PREMIERE_PLANIFICATION", "PREMIER_ENCAISSEMENT");
        assertThat(JsonPath.<Object>read(corps, "$.etapes[0].lienFront")).isNull();
        assertThat(JsonPath.<String>read(corps, "$.etapes[0].droitRequis")).isEqualTo("CABINET_PARAMETRER");
        assertThat(JsonPath.<String>read(corps, "$.etapes[1].lienFront")).isEqualTo("/patients/nouveau");
    }

    // --- masquage ---

    @Test
    void masquer_est_enregistre_pour_cet_utilisateur_et_survit_a_une_seconde_session() throws Exception {
        ClientHttp premiere = connecte(KINE_A);
        premiere.put(PUT, Map.of("masquee", true)).andExpect(status().isOk()).andExpect(jsonPath("$.masquee").value(true));
        premiere.get(GET).andExpect(jsonPath("$.masquee").value(true));

        ClientHttp seconde = connecte(KINE_A);
        seconde.get(GET).andExpect(jsonPath("$.masquee").value(true));
        assertThat(lignes()).isEqualTo(1);
        assertThat(compter("select count(*) from onboarding_utilisateur where utilisateur_id = ? and cabinet_id = ? and checklist_masquee_le is not null",
                kineA.id(), cabinetA.id())).isEqualTo(1);
    }

    @Test
    void la_preference_est_par_utilisateur_la_secretaire_du_meme_cabinet_ne_la_voit_pas() throws Exception {
        connecte(KINE_A).put(PUT, Map.of("masquee", true)).andExpect(status().isOk());
        connecte(SECRETAIRE_A).get(GET).andExpect(jsonPath("$.masquee").value(false));
    }

    @Test
    void masquer_deux_fois_est_idempotent() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        kine.put(PUT, Map.of("masquee", true)).andExpect(status().isOk());
        Instant premier = proprietaire().queryForObject("select checklist_masquee_le from onboarding_utilisateur", java.sql.Timestamp.class).toInstant();
        horloge.avancer(Duration.ofMinutes(5));
        kine.put(PUT, Map.of("masquee", true)).andExpect(status().isOk()).andExpect(jsonPath("$.masquee").value(true));
        assertThat(lignes()).isEqualTo(1);
        assertThat(proprietaire().queryForObject("select checklist_masquee_le from onboarding_utilisateur", java.sql.Timestamp.class).toInstant()).isEqualTo(premier);
    }

    @Test
    void reafficher_remet_a_nul_et_la_lecture_renvoie_non_masquee() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        kine.put(PUT, Map.of("masquee", true)).andExpect(status().isOk());
        kine.put(PUT, Map.of("masquee", false)).andExpect(status().isOk()).andExpect(jsonPath("$.masquee").value(false));
        kine.get(GET).andExpect(jsonPath("$.masquee").value(false));
        assertThat(compter("select count(*) from onboarding_utilisateur where checklist_masquee_le is not null")).isZero();
    }

    @Test
    void reafficher_sans_avoir_jamais_masque_n_ecrit_rien_et_repond_200() throws Exception {
        connecte(KINE_A).put(PUT, Map.of("masquee", false)).andExpect(status().isOk()).andExpect(jsonPath("$.masquee").value(false));
        assertThat(lignes()).isZero();
    }

    @Test
    void le_masquage_n_ecrit_rien_au_journal_d_audit() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        int avant = compter("select count(*) from audit_log where cabinet_id = ?", cabinetA.id());
        kine.put(PUT, Map.of("masquee", true)).andExpect(status().isOk());
        kine.get(GET).andExpect(status().isOk());
        assertThat(compter("select count(*) from audit_log where cabinet_id = ?", cabinetA.id())).isEqualTo(avant);
    }

    @Test
    void l_identite_vient_de_la_session_un_identifiant_dans_le_corps_est_ignore() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        kine.put(PUT, Map.of("masquee", true, "utilisateurId", kineB.id().toString(), "cabinetId", cabinetB.id().toString())).andExpect(status().isOk());
        assertThat(compter("select count(*) from onboarding_utilisateur where utilisateur_id = ? and cabinet_id = ?", kineA.id(), cabinetA.id())).isEqualTo(1);
        assertThat(compter("select count(*) from onboarding_utilisateur where cabinet_id = ?", cabinetB.id())).isZero();
    }
}
