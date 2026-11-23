package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/**
 * S6a T3 (critères S6a-6 document, S6a-8, S6b-1 à 4, 8 à 12) : facture d'une séance hors CNAM, ventilation HT et TVA, mode essai, suite réelle,
 * idempotence, instantané, permissions, audit. Montants, noms et identifiants fiscaux FICTIFS ; l'horloge est fixée (2026-12-07, Tunis UTC+1).
 */
class FactureEmissionApiTest extends FacturationTestBase {

    private ClientHttp kine;

    @BeforeEach
    void connecterKine() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kine = connecte(KINE_A);
    }

    private Map<String, Object> ligneFacture(String id) {
        return proprietaire().queryForMap("select * from facture where id = ?", UUID.fromString(id));
    }

    // ventilation et instantané

    @Test
    void facture_de_26500_ttc_ht_24766_tva_1734_taux_700_memorise() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        emettreFacture(kine, enc).andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("FACTURE"))
                .andExpect(jsonPath("$.totalTtcMillimes").value(26_500))
                .andExpect(jsonPath("$.totalHtMillimes").value(24_766))
                .andExpect(jsonPath("$.totalTvaMillimes").value(1_734))
                .andExpect(jsonPath("$.tauxTvaBp").value(700))
                .andExpect(jsonPath("$.statut").value("EMISE"))
                .andExpect(jsonPath("$.encaissementId").value(enc.toString()))
                .andExpect(jsonPath("$.factureOrigineId").isEmpty())
                .andExpect(jsonPath("$.motifAvoir").isEmpty())
                .andExpect(jsonPath("$.clientNom").value("Sami Fictif"))
                .andExpect(jsonPath("$.datePrestation").value("2026-12-07"))
                .andExpect(jsonPath("$.dateEmission").value("2026-12-07"))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));
    }

    @Test
    void facture_de_11500_ttc_ht_10748_tva_752() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 11_500);
        emettreFacture(kine, enc).andExpect(status().isCreated()).andExpect(jsonPath("$.totalHtMillimes").value(10_748))
                .andExpect(jsonPath("$.totalTvaMillimes").value(752));
    }

    @Test
    void le_taux_est_celui_du_cabinet_a_l_emission_et_un_changement_ulterieur_ne_touche_pas_la_premiere_facture() throws Exception {
        UUID enc1 = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 11_500);
        String premiere = lire(emettreFacture(kine, enc1).andExpect(status().isCreated()), "$.id");
        Map<String, Object> avant = ligneFacture(premiere);

        kine.patch(PARAMETRES, Map.of("tauxTvaBp", 0)).andExpect(status().isOk());
        UUID enc2 = encaissementHorsCnam(kine, "Amel", "2026-12-09", "09:00", 11_500);
        emettreFacture(kine, enc2).andExpect(status().isCreated()).andExpect(jsonPath("$.tauxTvaBp").value(0))
                .andExpect(jsonPath("$.totalHtMillimes").value(11_500)).andExpect(jsonPath("$.totalTvaMillimes").value(0));

        assertThat(ligneFacture(premiere)).as("la première facture est inchangée (SQL)").isEqualTo(avant);
        kine.get(FACTURES + "/" + premiere).andExpect(jsonPath("$.tauxTvaBp").value(700)).andExpect(jsonPath("$.totalTvaMillimes").value(752));
    }

    @Test
    void renommer_le_patient_ou_changer_l_adresse_du_cabinet_ne_change_pas_la_facture_relue_instantane() throws Exception {
        kine.patch(PARAMETRES, Map.of("identifiantFiscal", "FICTIF-001", "adresse", "Adresse fictive 1")).andExpect(status().isOk());
        UUID patient = patient(kine, "Sami");
        UUID enc = encaissementOuvert(kine, seanceEffectuee(kine, patient, "2026-12-07", "09:00"), 26_500L);
        String id = lire(emettreFacture(kine, enc).andExpect(status().isCreated()), "$.id");
        String avant = texte(kine.get(FACTURES + "/" + id).andExpect(status().isOk()));

        long version = ((Number) lire(kine.get("/api/v1/patients/" + patient), "$.version")).longValue();
        kine.put("/api/v1/patients/" + patient, avec(corps("Imaginaire", "Sami"), "version", version)).andExpect(status().isOk());
        kine.patch(PARAMETRES, Map.of("identifiantFiscal", "FICTIF-002", "adresse", "Autre adresse fictive")).andExpect(status().isOk());

        assertThat(texte(kine.get(FACTURES + "/" + id).andExpect(status().isOk()))).isEqualTo(avant);
        kine.get(FACTURES + "/" + id).andExpect(jsonPath("$.clientNom").value("Sami Fictif")).andExpect(jsonPath("$.emetteurIdentifiantFiscal").value("FICTIF-001"))
                .andExpect(jsonPath("$.emetteurAdresse").value("Adresse fictive 1")).andExpect(jsonPath("$.emetteurNom").value("Cabinet A (fictif)"));
    }

    @Test
    void l_identification_de_l_emetteur_est_nulle_tant_que_le_cabinet_ne_l_a_pas_saisie() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        emettreFacture(kine, enc).andExpect(status().isCreated()).andExpect(jsonPath("$.emetteurIdentifiantFiscal").isEmpty())
                .andExpect(jsonPath("$.emetteurAdresse").isEmpty());
    }

    // mode essai et suite réelle

    @Test
    void mode_essai_essai_vrai_suite_d_essai_numero_E_0001_et_aucune_ligne_facture_dans_les_compteurs() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        emettreFacture(kine, enc).andExpect(status().isCreated()).andExpect(jsonPath("$.essai").value(true)).andExpect(jsonPath("$.annee").value(2026))
                .andExpect(jsonPath("$.numero").value(1)).andExpect(jsonPath("$.numeroAffiche").value("E-0001/2026"));
        assertThat(compter("select count(*) from compteur_numerotation where cabinet_id = ? and type = 'FACTURE_ESSAI' and dernier_numero = 1", cabinetA.id())).isEqualTo(1);
        assertThat(compter("select count(*) from compteur_numerotation where cabinet_id = ? and type = 'FACTURE'", cabinetA.id())).as("la suite réelle n'est pas touchée").isZero();
    }

    @Test
    void avec_la_validation_du_comptable_essai_faux_suite_reelle_et_premier_numero_1() throws Exception {
        leverModeEssai(cabinetA.id());
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        emettreFacture(kine, enc).andExpect(status().isCreated()).andExpect(jsonPath("$.essai").value(false)).andExpect(jsonPath("$.numero").value(1))
                .andExpect(jsonPath("$.numeroAffiche").value("0001/2026"));
        assertThat(compter("select count(*) from compteur_numerotation where cabinet_id = ? and type = 'FACTURE_ESSAI'", cabinetA.id())).isZero();
        assertThat(compter("select count(*) from compteur_numerotation where cabinet_id = ? and type = 'FACTURE' and dernier_numero = 1", cabinetA.id())).isEqualTo(1);
    }

    @Test
    void lever_le_mode_essai_apres_des_factures_d_essai_ouvre_une_suite_reelle_qui_commence_a_1_sans_convertir_les_essais() throws Exception {
        UUID e1 = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        UUID e2 = encaissementHorsCnam(kine, "Amel", "2026-12-09", "09:00", 26_500);
        String essai = lire(emettreFacture(kine, e1).andExpect(status().isCreated()), "$.id");
        leverModeEssai(cabinetA.id());
        emettreFacture(kine, e2).andExpect(status().isCreated()).andExpect(jsonPath("$.essai").value(false)).andExpect(jsonPath("$.numeroAffiche").value("0001/2026"));
        assertThat(ligneFacture(essai).get("essai")).as("un document d'essai n'est jamais converti").isEqualTo(true);
        assertContinuite(cabinetA.id(), true, 2026);
        assertContinuite(cabinetA.id(), false, 2026);
    }

    @Test
    void le_31_decembre_23h30_utc_la_facture_porte_l_annee_suivante_a_tunis() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        fixer(Instant.parse("2026-12-31T23:30:00Z"));
        emettreFacture(kine, enc).andExpect(status().isCreated()).andExpect(jsonPath("$.annee").value(2027)).andExpect(jsonPath("$.numeroAffiche").value("E-0001/2027"))
                .andExpect(jsonPath("$.dateEmission").value("2027-01-01"));
    }

    @Test
    void une_nouvelle_annee_repart_a_1_et_l_ancienne_suite_est_intacte() throws Exception {
        UUID e1 = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        UUID e2 = encaissementHorsCnam(kine, "Amel", "2026-12-09", "09:00", 26_500);
        UUID e3 = encaissementHorsCnam(kine, "Hela", "2026-12-11", "09:00", 26_500);
        emettreFacture(kine, e1).andExpect(jsonPath("$.numeroAffiche").value("E-0001/2026"));
        emettreFacture(kine, e2).andExpect(jsonPath("$.numeroAffiche").value("E-0002/2026"));
        fixer(Instant.parse("2027-01-04T10:00:00Z"));
        emettreFacture(kine, e3).andExpect(jsonPath("$.numeroAffiche").value("E-0001/2027"));
    }

    // idempotence et refus

    @Test
    void deux_emissions_donnent_la_meme_facture_et_aucun_numero_n_est_consomme_par_la_seconde() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        String id = lire(emettreFacture(kine, enc).andExpect(status().isCreated()), "$.id");
        emettreFacture(kine, enc).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id)).andExpect(jsonPath("$.numero").value(1));
        assertThat(compter("select count(*) from facture")).isEqualTo(1);
        assertThat(proprietaire().queryForObject("select dernier_numero from compteur_numerotation where cabinet_id = ? and type = 'FACTURE_ESSAI'", Integer.class,
                cabinetA.id())).isEqualTo(1);
        UUID autre = encaissementHorsCnam(kine, "Amel", "2026-12-09", "09:00", 26_500);
        emettreFacture(kine, autre).andExpect(jsonPath("$.numero").value(2));
        assertContinuite(cabinetA.id(), true, 2026);
    }

    @Test
    void un_document_recu_est_refuse_409_document_non_facturable_sans_numero_consomme() throws Exception {
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecCreee(kine, pec(patient));
        UUID rdv = seanceEffectueeAvecPec(kine, patient, pec, "2026-12-07", "09:00");
        UUID enc = encaissementOuvert(kine, rdv, 26_500L);
        emettreFacture(kine, enc).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DOCUMENT_NON_FACTURABLE"));
        assertThat(compter("select count(*) from facture")).isZero();
        assertThat(compter("select count(*) from compteur_numerotation")).isZero();
        assertThat(compterAudit(cabinetA.id(), "CREATE_FACTURE")).isZero();
    }

    @Test
    void une_seance_hors_accord_se_facture_au_tarif_complet_et_la_facture_n_est_liee_a_aucune_pec() throws Exception {
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecCreee(kine, pec(patient));
        List<UUID> rdvs = serieAvecPec(kine, patient, pec, 2);
        accord(kine, pec, "ACCORDEE", 1).andExpect(status().isOk());
        statut(kine, rdvs.get(0), "EFFECTUE", false).andExpect(status().isOk());
        statut(kine, rdvs.get(1), "EFFECTUE", true).andExpect(status().isOk());
        UUID enc = encaissementOuvert(kine, rdvs.get(1), 26_500L);
        emettreFacture(kine, enc).andExpect(status().isCreated()).andExpect(jsonPath("$.totalTtcMillimes").value(26_500));
        // depuis V6 (S6b) la table porte pec_id : une facture de séance n'est liée à aucune PEC (pec_id nul, aucun bloc PEC)
        assertThat(compter("select count(*) from facture where encaissement_id = ? and pec_id is null and praticien_id is null and nb_seances is null", enc)).isEqualTo(1);
    }

    @Test
    void une_creance_abandonnee_409_encaissement_abandonne() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        proprietaire().update("update encaissement set statut = 'ABANDONNEE' where id = ?", enc);
        emettreFacture(kine, enc).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ENCAISSEMENT_ABANDONNE"));
        assertThat(compter("select count(*) from facture")).isZero();
        assertThat(compter("select count(*) from compteur_numerotation")).isZero();
    }

    @Test
    void la_facture_peut_etre_emise_avant_tout_paiement_et_l_encaissement_la_reference() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        kine.get(ENC + "/" + enc).andExpect(jsonPath("$.facture").isEmpty());
        String id = lire(emettreFacture(kine, enc).andExpect(status().isCreated()), "$.id");
        kine.get(ENC + "/" + enc).andExpect(status().isOk()).andExpect(jsonPath("$.facture.id").value(id))
                .andExpect(jsonPath("$.facture.numeroAffiche").value("E-0001/2026")).andExpect(jsonPath("$.facture.statut").value("EMISE"))
                .andExpect(jsonPath("$.facture.type").value("FACTURE")).andExpect(jsonPath("$.facture.essai").value(true))
                .andExpect(jsonPath("$.soldeMillimes").value(26_500));
    }

    @Test
    void emettre_sur_un_encaissement_inconnu_404() throws Exception {
        emettreFacture(kine, UUID.randomUUID()).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE"));
    }

    // lecture, permissions, audit, minimisation, SQL

    @Test
    void la_secretaire_emet_et_lit_une_facture_mais_ne_peut_pas_emettre_d_avoir() throws Exception {
        ClientHttp secretaire = connecte(SECRETAIRE_A);
        UUID enc = encaissementHorsCnam(secretaire, "Sami", "2026-12-07", "09:00", 26_500);
        String id = lire(emettreFacture(secretaire, enc).andExpect(status().isCreated()), "$.id");
        secretaire.get(FACTURES + "/" + id).andExpect(status().isOk());
        avoir(secretaire, UUID.fromString(id), "ERREUR_MONTANT").andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
        assertThat(compter("select count(*) from facture where type = 'AVOIR'")).isZero();
        assertThat(sql("select statut from facture where id = ?", UUID.fromString(id))).isEqualTo("EMISE");
        avoir(kine, UUID.fromString(id), "ERREUR_MONTANT").andExpect(status().isCreated());
    }

    @Test
    void sans_session_401_partout() throws Exception {
        ClientHttp anonyme = client();
        anonyme.get(FACTURES + "/" + UUID.randomUUID()).andExpect(status().isUnauthorized());
        anonyme.post(ENC + "/" + UUID.randomUUID() + "/facture", Map.of()).andExpect(status().isUnauthorized());
        anonyme.post(FACTURES + "/" + UUID.randomUUID() + "/avoir", Map.of("motif", "AUTRE")).andExpect(status().isUnauthorized());
    }

    @Test
    void emission_et_lecture_sont_auditees_avec_le_patient_et_sans_nom_ni_adresse_dans_les_details() throws Exception {
        UUID patient = patient(kine, "Sami");
        UUID enc = encaissementOuvert(kine, seanceEffectuee(kine, patient, "2026-12-07", "09:00"), 26_500L);
        String id = lire(emettreFacture(kine, enc).andExpect(status().isCreated()), "$.id");
        kine.get(FACTURES + "/" + id).andExpect(status().isOk());

        for (String action : List.of("CREATE_FACTURE", "READ_FACTURE")) {
            Map<String, Object> ligne = proprietaire().queryForMap("select ressource_type, ressource_id, patient_id, details::text as details from audit_log"
                    + " where cabinet_id = ? and action = ?", cabinetA.id(), action);
            assertThat(ligne.get("ressource_type")).as(action).isEqualTo("FACTURE");
            assertThat(ligne.get("ressource_id")).as(action).isEqualTo(UUID.fromString(id));
            assertThat(ligne.get("patient_id")).as(action).isEqualTo(patient);
            assertThat((String) ligne.get("details")).as(action).doesNotContain("Fictif").doesNotContain("Sami");
        }
        assertThat((String) proprietaire().queryForObject("select details::text from audit_log where action = 'CREATE_FACTURE'", String.class))
                .contains("E-0001/2026").contains("26500");
    }

    @Test
    void la_reponse_ne_porte_ni_telephone_ni_date_de_naissance_ni_adresse_du_patient() throws Exception {
        UUID patient = creer(kine, avec(corps("Fictif", "Sami", "55 123 456"), "adresse", "Rue-Imaginaire-42", "dateNaissance", "1980-01-01"));
        UUID enc = encaissementOuvert(kine, seanceEffectuee(kine, patient, "2026-12-07", "09:00"), 26_500L);
        String corps = texte(emettreFacture(kine, enc).andExpect(status().isCreated()));
        assertThat(corps).doesNotContain("55 123 456").doesNotContain("Rue-Imaginaire-42").doesNotContain("1980-01-01").doesNotContain("telephone")
                .doesNotContain("dateNaissance");
        Map<String, Object> facture = lire(emettreFacture(kine, enc).andExpect(status().isOk()), "$");
        assertThat(facture.keySet()).containsExactlyInAnyOrder("id", "type", "essai", "annee", "numero", "numeroAffiche", "statut", "dateEmission",
                "datePrestation", "encaissementId", "patientId", "factureOrigineId", "motifAvoir", "tauxTvaBp", "totalTtcMillimes", "totalHtMillimes",
                "totalTvaMillimes", "clientNom", "emetteurNom", "emetteurIdentifiantFiscal", "emetteurAdresse");
    }

    @Test
    void le_role_applicatif_ne_peut_ni_modifier_un_montant_ni_supprimer_une_facture_rejoue_par_la_connexion_de_l_application() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        emettreFacture(kine, enc).andExpect(status().isCreated());
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> jdbcApplication.update("update facture set total_ttc_millimes = 1")).rootCause()
                .hasMessageContaining("permission denied");
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> jdbcApplication.update("delete from facture")).rootCause().hasMessageContaining("permission denied");
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> jdbcApplication.update("insert into validation_facturation (cabinet_id, confirmee_le, reference)"
                + " values (?, DATE '2026-12-07', 'x')", cabinetA.id())).rootCause().hasMessageContaining("permission denied");
        assertThat(sql("select total_ttc_millimes::text from facture")).isEqualTo("26500");
    }

    @Test
    void ni_nom_du_patient_ni_montant_ni_identifiant_fiscal_dans_les_logs_d_une_emission_d_une_lecture_et_d_un_avoir() throws Exception {
        kine.patch(PARAMETRES, Map.of("identifiantFiscal", "FICTIF-LOG-9", "adresse", "Adresse-Fictive-Log")).andExpect(status().isOk());
        UUID patient = creer(kine, corps("Zorglub", "Quenelle", "00 000 101"));
        UUID enc = encaissementOuvert(kine, seanceEffectuee(kine, patient, "2026-12-07", "09:00"), 26_517L);
        List<String> logs = capturerLogs(() -> {
            String id = lire(emettreFacture(kine, enc).andExpect(status().isCreated()), "$.id");
            emettreFacture(kine, enc).andExpect(status().isOk());
            kine.get(FACTURES + "/" + id).andExpect(status().isOk());
            avoir(kine, UUID.fromString(id), "AUTRE").andExpect(status().isCreated());
            avoir(kine, UUID.fromString(id), "AUTRE").andExpect(status().isConflict());
        });
        assertThat(logs).isNotEmpty();
        for (String ligne : logs) {
            assertThat(ligne).doesNotContain("Zorglub").doesNotContain("Quenelle").doesNotContain("00 000 101").doesNotContain("FICTIF-LOG-9")
                    .doesNotContain("Adresse-Fictive-Log");
            assertSansMontant(ligne, 26_517);
        }
    }
}
