package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tn.kine.commun.montant.Millimes;
import tn.kine.support.ClientHttp;

/**
 * S6a T2 (critères S6a-1, S6a-6, S6a-10, S6a-12) : ouvrir l'encaissement d'une séance EFFECTUE et le relire. Instantané figé (tarif, part CNAM,
 * reste à charge, PEC), document remis (facture ou reçu), avertissements, audit, minimisation. Montants et noms FICTIFS.
 */
class EncaissementOuvertureApiTest extends FacturationTestBase {

    private ClientHttp kine;

    private void connecterKine() throws Exception {
        kine = connecte(KINE_A);
    }

    private UUID pecAvecTarif(UUID patient, Long tarifCnam) throws Exception {
        Map<String, Object> corps = pec(patient);
        corps.put("tarifCnamMillimes", tarifCnam);
        return pecCreee(kine, corps);
    }

    private UUID patientSansPec(String prenom) throws Exception {
        return patient(kine, prenom);
    }

    private Map<String, Object> ligne(UUID encaissement) {
        return proprietaire().queryForMap("select tarif_total_millimes, part_cnam_millimes, reste_a_charge_millimes, statut, pec_id, hors_accord, version"
                + " from encaissement where id = ?", encaissement);
    }

    // montants et document

    @Test
    void pec_au_tarif_cnam_11500_sur_un_total_26500_part_11500_reste_15000_et_recu_s6a_1() throws Exception {
        connecterKine();
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecAvecTarif(patient, 11_500L);
        UUID rdv = seanceEffectueeAvecPec(kine, patient, pec, "2026-12-07", "09:00");

        ouvrir(kine, rdv, 26_500L).andExpect(status().isCreated())
                .andExpect(jsonPath("$.tarifTotalMillimes").value(26_500))
                .andExpect(jsonPath("$.partCnamMillimes").value(11_500))
                .andExpect(jsonPath("$.resteAChargeMillimes").value(15_000))
                .andExpect(jsonPath("$.totalPayeMillimes").value(0))
                .andExpect(jsonPath("$.soldeMillimes").value(15_000))
                .andExpect(jsonPath("$.pecId").value(pec.toString()))
                .andExpect(jsonPath("$.horsAccord").value(false))
                .andExpect(jsonPath("$.typeDocument").value("RECU"))
                .andExpect(jsonPath("$.statut").value("OUVERTE"))
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.rendezVousId").value(rdv.toString()))
                .andExpect(jsonPath("$.paiements.length()").value(0))
                .andExpect(jsonPath("$.avertissements.length()").value(0))
                .andExpect(jsonPath("$.facture").isEmpty())
                .andExpect(jsonPath("$.regularisation.requise").value(false))
                .andExpect(jsonPath("$.regularisation.motif").isEmpty())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));
    }

    @Test
    void sans_pec_26500_part_nulle_pec_nulle_reste_26500_et_facture() throws Exception {
        connecterKine();
        UUID patient = patientSansPec("Sami");
        UUID rdv = seanceEffectuee(kine, patient, "2026-12-07", "09:00");

        ouvrir(kine, rdv, 26_500L).andExpect(status().isCreated())
                .andExpect(jsonPath("$.partCnamMillimes").value(0))
                .andExpect(jsonPath("$.pecId").isEmpty())
                .andExpect(jsonPath("$.resteAChargeMillimes").value(26_500))
                .andExpect(jsonPath("$.typeDocument").value("FACTURE"))
                .andExpect(jsonPath("$.avertissements.length()").value(0));
    }

    @Test
    void le_tarif_observe_11500_sans_pec_donne_le_meme_resultat_s6a_6() throws Exception {
        connecterKine();
        UUID rdv = seanceEffectuee(kine, patientSansPec("Sami"), "2026-12-07", "09:00");
        ouvrir(kine, rdv, 11_500L).andExpect(status().isCreated())
                .andExpect(jsonPath("$.partCnamMillimes").value(0))
                .andExpect(jsonPath("$.resteAChargeMillimes").value(11_500))
                .andExpect(jsonPath("$.typeDocument").value("FACTURE"));
    }

    @Test
    void une_seance_hors_accord_est_au_tarif_complet_part_zero_et_facture() throws Exception {
        connecterKine();
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecAvecTarif(patient, 11_500L);
        List<UUID> rdvs = serieAvecPec(kine, patient, pec, 2);
        accord(kine, pec, "ACCORDEE", 1).andExpect(status().isOk());
        statut(kine, rdvs.get(0), "EFFECTUE", false).andExpect(status().isOk());
        statut(kine, rdvs.get(1), "EFFECTUE", true).andExpect(status().isOk()); // au-delà de l'accord : confirmée hors accord
        assertThat(sql("select hors_accord::text from rendez_vous where id = ?", rdvs.get(1))).isEqualTo("true");

        ouvrir(kine, rdvs.get(1), 26_500L).andExpect(status().isCreated())
                .andExpect(jsonPath("$.horsAccord").value(true))
                .andExpect(jsonPath("$.pecId").value(pec.toString()))
                .andExpect(jsonPath("$.partCnamMillimes").value(0))
                .andExpect(jsonPath("$.resteAChargeMillimes").value(26_500))
                .andExpect(jsonPath("$.typeDocument").value("FACTURE"))
                .andExpect(jsonPath("$.avertissements.length()").value(0));
        // la première séance, dans l'accord, garde sa part CNAM
        ouvrir(kine, rdvs.get(0), 26_500L).andExpect(status().isCreated()).andExpect(jsonPath("$.partCnamMillimes").value(11_500))
                .andExpect(jsonPath("$.typeDocument").value("RECU"));
    }

    @Test
    void pec_sans_tarif_part_zero_avertissement_tarif_pec_manquant_et_recu_pas_facture() throws Exception {
        connecterKine();
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecAvecTarif(patient, null);
        UUID rdv = seanceEffectueeAvecPec(kine, patient, pec, "2026-12-07", "09:00");

        ouvrir(kine, rdv, 26_500L).andExpect(status().isCreated())
                .andExpect(jsonPath("$.partCnamMillimes").value(0))
                .andExpect(jsonPath("$.resteAChargeMillimes").value(26_500))
                .andExpect(jsonPath("$.typeDocument").value("RECU"))
                .andExpect(jsonPath("$.avertissements[0]").value("TARIF_PEC_MANQUANT"))
                .andExpect(jsonPath("$.avertissements.length()").value(1));
    }

    @Test
    void total_inferieur_ou_egal_a_la_part_reste_nul() throws Exception {
        connecterKine();
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecAvecTarif(patient, 11_500L);
        UUID rdv = seanceEffectueeAvecPec(kine, patient, pec, "2026-12-07", "09:00");
        ouvrir(kine, rdv, 8_000L).andExpect(status().isCreated())
                .andExpect(jsonPath("$.partCnamMillimes").value(11_500))
                .andExpect(jsonPath("$.resteAChargeMillimes").value(0))
                .andExpect(jsonPath("$.soldeMillimes").value(0));
    }

    // préconditions et validation

    @ParameterizedTest
    @ValueSource(strings = {"PLANIFIE", "ABSENT", "ANNULE"})
    void une_seance_qui_n_est_pas_effectuee_409_seance_non_effectuee_et_rien_n_est_ecrit(String statutSeance) throws Exception {
        connecterKine();
        UUID rdv = rendezVousUnique(kine, patientSansPec("Sami"), "2026-12-07", "09:00", null);
        if (!statutSeance.equals("PLANIFIE")) statut(kine, rdv, statutSeance, false).andExpect(status().isOk());
        ouvrir(kine, rdv, 26_500L).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SEANCE_NON_EFFECTUEE"));
        assertThat(compter("select count(*) from encaissement")).isZero();
        assertThat(compterAudit(cabinetA.id(), "CREATE_ENCAISSEMENT")).isZero();
    }

    @Test
    void ni_tarif_ni_defaut_400_required_sur_tarif_total_et_rien_n_est_ecrit() throws Exception {
        connecterKine();
        UUID rdv = seanceEffectuee(kine, patientSansPec("Sami"), "2026-12-07", "09:00");
        ouvrir(kine, rdv, null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("tarifTotalMillimes"))
                .andExpect(jsonPath("$.errors[0].code").value("REQUIRED"));
        assertThat(compter("select count(*) from encaissement")).isZero();
    }

    @Test
    void le_tarif_par_defaut_du_cabinet_est_utilise_s6a_10_et_un_tarif_explicite_le_remplace() throws Exception {
        connecterKine();
        definirTarifParDefaut(kine, 26_500);
        UUID patient = patientSansPec("Sami");
        UUID rdv1 = seanceEffectuee(kine, patient, "2026-12-07", "09:00");
        UUID rdv2 = seanceEffectuee(kine, patient, "2026-12-09", "09:00");
        ouvrir(kine, rdv1, null).andExpect(status().isCreated()).andExpect(jsonPath("$.tarifTotalMillimes").value(26_500))
                .andExpect(jsonPath("$.resteAChargeMillimes").value(26_500));
        ouvrir(kine, rdv2, 11_500L).andExpect(status().isCreated()).andExpect(jsonPath("$.tarifTotalMillimes").value(11_500));
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1, -26_500})
    void un_tarif_nul_ou_negatif_400_out_of_range(long tarif) throws Exception {
        connecterKine();
        UUID rdv = seanceEffectuee(kine, patientSansPec("Sami"), "2026-12-07", "09:00");
        ouvrir(kine, rdv, tarif).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("tarifTotalMillimes"))
                .andExpect(jsonPath("$.errors[0].code").value("OUT_OF_RANGE"));
        assertThat(compter("select count(*) from encaissement")).isZero();
    }

    @ParameterizedTest
    @ValueSource(longs = {1_000_000_000_000_000L, Millimes.MAX_TARIF + 1})
    void un_tarif_au_dessus_du_plafond_400_out_of_range_et_rien_n_est_ecrit(long tarif) throws Exception {
        connecterKine();
        UUID rdv = seanceEffectuee(kine, patientSansPec("Sami"), "2026-12-07", "09:00");
        ouvrir(kine, rdv, tarif).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("tarifTotalMillimes"))
                .andExpect(jsonPath("$.errors[0].code").value("OUT_OF_RANGE"));
        assertThat(compter("select count(*) from encaissement")).isZero();
    }

    @Test
    void un_tarif_egal_au_plafond_est_accepte_et_la_facture_est_emise_sans_debordement() throws Exception {
        connecterKine();
        UUID rdv = seanceEffectuee(kine, patientSansPec("Sami"), "2026-12-07", "09:00");
        UUID enc = encaissementOuvert(kine, rdv, Millimes.MAX_TARIF);
        emettreFacture(kine, enc).andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalTtcMillimes").value(Millimes.MAX_TARIF))
                .andExpect(jsonPath("$.totalHtMillimes").value(93_457_944L)) // 100 000 000 / 1,07 arrondi au millime
                .andExpect(jsonPath("$.totalTvaMillimes").value(6_542_056L));
    }

    @Test
    void un_tarif_non_numerique_rejete_n_est_jamais_journalise() throws Exception {
        connecterKine();
        UUID rdv = seanceEffectuee(kine, patientSansPec("Sami"), "2026-12-07", "09:00");
        String rejete = "Tarif-Rejete-Zq9";
        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("rendezVousId", rdv.toString());
        corps.put("tarifTotalMillimes", rejete);
        List<String> logs = capturerLogs(() -> kine.post(ENC, corps).andExpect(status().isBadRequest()));
        assertThat(logs).isNotEmpty();
        for (String ligne : logs) assertThat(ligne).doesNotContain(rejete);
    }

    @Test
    void rendez_vous_absent_400_required_inconnu_404() throws Exception {
        connecterKine();
        kine.post(ENC, Map.of("tarifTotalMillimes", 26_500)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("rendezVousId")).andExpect(jsonPath("$.errors[0].code").value("REQUIRED"));
        ouvrir(kine, UUID.randomUUID(), 26_500L).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE"));
    }

    // idempotence, réouverture, instantané

    @Test
    void ouvrir_deux_fois_200_meme_id_une_seule_ligne_et_le_premier_instantane_est_conserve() throws Exception {
        connecterKine();
        UUID rdv = seanceEffectuee(kine, patientSansPec("Sami"), "2026-12-07", "09:00");
        String id = lire(ouvrir(kine, rdv, 26_500L).andExpect(status().isCreated()), "$.id");
        ouvrir(kine, rdv, 11_500L).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id)).andExpect(jsonPath("$.tarifTotalMillimes").value(26_500));
        assertThat(compter("select count(*) from encaissement")).isEqualTo(1);
        assertThat(compterAudit(cabinetA.id(), "CREATE_ENCAISSEMENT")).as("une seule création").isEqualTo(1);
        assertThat(compterAudit(cabinetA.id(), "READ_ENCAISSEMENT")).as("la relecture d'une créance existante est auditée").isEqualTo(1);
    }

    @Test
    void une_creance_abandonnee_se_rouvre_avec_un_nouvel_instantane_201_meme_id() throws Exception {
        connecterKine();
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecAvecTarif(patient, 11_500L);
        UUID rdv = seanceEffectueeAvecPec(kine, patient, pec, "2026-12-07", "09:00");
        String id = lire(ouvrir(kine, rdv, 26_500L).andExpect(status().isCreated()), "$.id");
        proprietaire().update("update encaissement set statut = 'ABANDONNEE' where id = ?", UUID.fromString(id));

        ouvrir(kine, rdv, 30_000L).andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.statut").value("OUVERTE")).andExpect(jsonPath("$.tarifTotalMillimes").value(30_000))
                .andExpect(jsonPath("$.partCnamMillimes").value(11_500)).andExpect(jsonPath("$.resteAChargeMillimes").value(18_500));
        assertThat(compter("select count(*) from encaissement")).isEqualTo(1);
    }

    @Test
    void changer_le_tarif_du_cabinet_ou_celui_de_la_pec_ensuite_ne_change_pas_la_creance_instantane_verifie_en_sql() throws Exception {
        connecterKine();
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecAvecTarif(patient, 11_500L);
        UUID rdv = seanceEffectueeAvecPec(kine, patient, pec, "2026-12-07", "09:00");
        definirTarifParDefaut(kine, 26_500);
        UUID enc = UUID.fromString(lire(ouvrir(kine, rdv, null).andExpect(status().isCreated()), "$.id"));
        Map<String, Object> avant = ligne(enc);

        definirTarifParDefaut(kine, 99_000);
        kine.patch(PARAMETRES, Map.of("tauxTvaBp", 0)).andExpect(status().isOk());
        kine.put(PEC + "/" + pec, remplacement(kine, pec, "tarifCnamMillimes", 20_000)).andExpect(status().isOk());

        assertThat(ligne(enc)).isEqualTo(avant);
        kine.get(ENC + "/" + enc).andExpect(status().isOk()).andExpect(jsonPath("$.tarifTotalMillimes").value(26_500))
                .andExpect(jsonPath("$.partCnamMillimes").value(11_500)).andExpect(jsonPath("$.resteAChargeMillimes").value(15_000));
    }

    @Test
    void une_seance_encaissee_hors_cnam_puis_rattachee_a_une_pec_signale_la_part_cnam_a_regulariser_sans_rien_modifier() throws Exception {
        connecterKine();
        UUID patient = patientCnam(kine, "Amel");
        UUID rdv = seanceEffectuee(kine, patient, "2026-12-07", "09:00");
        UUID enc = UUID.fromString(lire(ouvrir(kine, rdv, 26_500L).andExpect(status().isCreated()), "$.id"));
        Map<String, Object> avant = ligne(enc);
        kine.get(ENC + "/" + enc).andExpect(jsonPath("$.regularisation.requise").value(false));

        UUID pec = pecAvecTarif(patient, 11_500L);
        rattacherRdv(kine, rdv, pec, false).andExpect(status().isOk());

        assertThat(ligne(enc)).as("rien n'est recalculé : instantané inchangé").isEqualTo(avant);
        kine.get(ENC + "/" + enc).andExpect(status().isOk())
                .andExpect(jsonPath("$.regularisation.requise").value(true))
                .andExpect(jsonPath("$.regularisation.motif").value("PEC_AJOUTEE"))
                .andExpect(jsonPath("$.avertissements[0]").value("PART_CNAM_A_REGULARISER"))
                .andExpect(jsonPath("$.partCnamMillimes").value(0)).andExpect(jsonPath("$.pecId").isEmpty())
                .andExpect(jsonPath("$.resteAChargeMillimes").value(26_500)).andExpect(jsonPath("$.typeDocument").value("FACTURE"));
    }

    // lecture, audit, permissions, minimisation

    @Test
    void le_detail_est_audite_avec_le_patient_et_sans_nom_dans_les_details() throws Exception {
        connecterKine();
        UUID patient = patientSansPec("Sami");
        UUID rdv = seanceEffectuee(kine, patient, "2026-12-07", "09:00");
        UUID enc = encaissementOuvert(kine, rdv, 26_500L);

        kine.get(ENC + "/" + enc).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(enc.toString()))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));

        Map<String, Object> creation = proprietaire().queryForMap("select ressource_type, ressource_id, patient_id, details::text as details from audit_log"
                + " where cabinet_id = ? and action = 'CREATE_ENCAISSEMENT'", cabinetA.id());
        assertThat(creation.get("ressource_type")).isEqualTo("ENCAISSEMENT");
        assertThat(creation.get("ressource_id")).isEqualTo(enc);
        assertThat(creation.get("patient_id")).isEqualTo(patient);
        assertThat((String) creation.get("details")).contains("26500").doesNotContain("Fictif").doesNotContain("Sami");
        Map<String, Object> lecture = proprietaire().queryForMap("select ressource_type, ressource_id, patient_id, details::text as details from audit_log"
                + " where cabinet_id = ? and action = 'READ_ENCAISSEMENT'", cabinetA.id());
        assertThat(lecture.get("patient_id")).isEqualTo(patient);
        assertThat(lecture.get("ressource_id")).isEqualTo(enc);
        assertThat((String) lecture.get("details")).doesNotContain("Fictif").doesNotContain("Sami");
    }

    @Test
    void la_secretaire_ouvre_et_lit_un_encaissement_et_sans_session_401() throws Exception {
        connecterKine();
        UUID rdv = seanceEffectuee(kine, patientSansPec("Sami"), "2026-12-07", "09:00");
        ClientHttp secretaire = connecte(SECRETAIRE_A);
        UUID enc = UUID.fromString(lire(ouvrir(secretaire, rdv, 26_500L).andExpect(status().isCreated()), "$.id"));
        secretaire.get(ENC + "/" + enc).andExpect(status().isOk());
        ClientHttp anonyme = client();
        anonyme.get(ENC + "/" + enc).andExpect(status().isUnauthorized());
        ouvrir(anonyme, rdv, 26_500L).andExpect(status().isUnauthorized());
    }

    @Test
    void la_reponse_ne_porte_ni_telephone_ni_date_de_naissance_ni_adresse_du_patient() throws Exception {
        connecterKine();
        UUID patient = creer(kine, avec(corps("Fictif", "Sami", "55 123 456"), "adresse", "Rue-Imaginaire-42", "dateNaissance", "1980-01-01"));
        UUID rdv = seanceEffectuee(kine, patient, "2026-12-07", "09:00");
        String corps = texte(ouvrir(kine, rdv, 26_500L).andExpect(status().isCreated()));
        assertThat(corps).doesNotContain("55 123 456").doesNotContain("Rue-Imaginaire-42").doesNotContain("1980-01-01")
                .doesNotContain("telephone").doesNotContain("dateNaissance").doesNotContain("adresse");
        Map<String, Object> patientJson = lire(kine.get(ENC + "/" + lire(ouvrir(kine, rdv, null).andExpect(status().isOk()), "$.id")), "$.patient");
        assertThat(patientJson.keySet()).containsExactlyInAnyOrder("id", "nom", "prenom");
        assertThat(patientJson).containsEntry("nom", "Fictif").containsEntry("prenom", "Sami");
    }

    @Test
    void une_ouverture_n_ecrit_aucun_log_avec_le_nom_du_patient_ni_les_montants() throws Exception {
        connecterKine();
        UUID patient = creer(kine, corps("Zorglub", "Quenelle", "00 000 101"));
        UUID rdv = seanceEffectuee(kine, patient, "2026-12-07", "09:00");
        List<String> logs = capturerLogs(() -> {
            ouvrir(kine, rdv, 26_517L).andExpect(status().isCreated());
            kine.get(ENC + "/" + lire(ouvrir(kine, rdv, null).andExpect(status().isOk()), "$.id")).andExpect(status().isOk());
            ouvrir(kine, UUID.randomUUID(), 26_517L).andExpect(status().isNotFound());
            ouvrir(kine, rdv, -26_517L).andExpect(status().isBadRequest());
        });
        assertThat(logs).isNotEmpty();
        for (String ligne : logs) {
            assertThat(ligne).doesNotContain("Zorglub").doesNotContain("Quenelle").doesNotContain("00 000 101");
            assertSansMontant(ligne, 26_517);
        }
    }

    @Test
    void la_reponse_de_l_api_ne_renvoie_jamais_les_champs_d_ecriture_interdits() throws Exception {
        connecterKine();
        UUID rdv = seanceEffectuee(kine, patientSansPec("Sami"), "2026-12-07", "09:00");
        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("rendezVousId", rdv.toString());
        corps.put("tarifTotalMillimes", 26_500);
        corps.put("partCnamMillimes", 20_000); // champ inconnu : ignoré, la part est TOUJOURS calculée par le serveur
        corps.put("resteAChargeMillimes", 1);
        kine.post(ENC, corps).andExpect(status().isCreated()).andExpect(jsonPath("$.partCnamMillimes").value(0))
                .andExpect(jsonPath("$.resteAChargeMillimes").value(26_500));
    }
}
