package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.ClientHttp;

/**
 * S6a T8 (critère S6a-12, H24, D-36 pour la part paiement) : la part CNAM est FIGÉE ; un rattachement ultérieur à une PEC ne modifie rien (signal calculé « part
 * CNAM à régulariser ») ; la correction re-fige l'instantané SEULEMENT sans paiement non annulé ni facture active. Données fictives ; horloge fixée (2026-12-07).
 */
class RegularisationCorrectionApiTest extends FacturationTestBase {

    private ClientHttp kine;

    @BeforeEach
    void connecterKine() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kine = connecte(KINE_A);
    }

    private ResultActions corriger(ClientHttp c, UUID enc, Long tarif, long version) throws Exception {
        Map<String, Object> corps = new LinkedHashMap<>();
        if (tarif != null) corps.put("tarifTotalMillimes", tarif);
        corps.put("version", version);
        return c.post(ENC + "/" + enc + "/corriger", corps);
    }

    private ResultActions corriger(ClientHttp c, UUID enc, Long tarif) throws Exception {
        return corriger(c, enc, tarif, versionEncaissement(enc));
    }

    private Map<String, Object> ligneEncaissement(UUID enc) {
        return proprietaire().queryForMap("select * from encaissement where id = ?", enc);
    }

    /** Un patient CNAM, une séance EFFECTUE hors CNAM (aucune PEC rattachée) encaissée au tarif 26 500 et PAYÉE (facture émise) ; la PEC (11 500) existe ensuite. */
    private record Scenario(UUID patient, UUID rdv, UUID enc, UUID pec, UUID paiement) {}

    private Scenario seancePayeeHorsCnamPuisPecCreee() throws Exception {
        UUID patient = patientCnam(kine, "Amel");
        UUID rdv = seanceEffectuee(kine, patient, "2026-12-07", "09:00");
        UUID enc = encaissementOuvert(kine, rdv, 26_500L);
        UUID paiement = idDuPaiement(payer(kine, enc, 26_500, "ESPECES").andExpect(status().isCreated()));
        UUID pec = pecCreee(kine, pec(patient));
        return new Scenario(patient, rdv, enc, pec, paiement);
    }

    @Test
    void une_seance_payee_hors_cnam_puis_rattachee_a_une_pec_leve_le_signal_sans_rien_modifier_comparaison_sql() throws Exception {
        Scenario s = seancePayeeHorsCnamPuisPecCreee();
        kine.get(ENC + "/" + s.enc()).andExpect(jsonPath("$.regularisation.requise").value(false));
        Map<String, Object> encAvant = ligneEncaissement(s.enc());
        Map<String, Object> paiementsAvant = proprietaire().queryForMap("select count(*) as n, sum(montant_millimes) as m from paiement_patient");
        Map<String, Object> factureAvant = proprietaire().queryForMap("select * from facture");

        rattacherRdv(kine, s.rdv(), s.pec(), false).andExpect(status().isOk());

        assertThat(ligneEncaissement(s.enc())).as("la créance est INCHANGÉE (SQL)").isEqualTo(encAvant);
        assertThat(proprietaire().queryForMap("select count(*) as n, sum(montant_millimes) as m from paiement_patient")).isEqualTo(paiementsAvant);
        assertThat(proprietaire().queryForMap("select * from facture")).isEqualTo(factureAvant);
        kine.get(ENC + "/" + s.enc()).andExpect(status().isOk()).andExpect(jsonPath("$.regularisation.requise").value(true))
                .andExpect(jsonPath("$.regularisation.motif").value("PEC_AJOUTEE")).andExpect(jsonPath("$.partCnamMillimes").value(0))
                .andExpect(jsonPath("$.resteAChargeMillimes").value(26_500)).andExpect(jsonPath("$.soldeMillimes").value(0))
                .andExpect(jsonPath("$.avertissements[0]").value("PART_CNAM_A_REGULARISER"));
    }

    @Test
    void le_solde_du_patient_et_la_liste_des_creances_affichent_le_signal() throws Exception {
        Scenario s = seancePayeeHorsCnamPuisPecCreee();
        String solde = "/api/v1/patients/" + s.patient() + "/solde";
        kine.get(solde).andExpect(jsonPath("$.encaissementsARegulariser").value(0));
        rattacherRdv(kine, s.rdv(), s.pec(), false).andExpect(status().isOk());
        kine.get(solde).andExpect(jsonPath("$.encaissementsARegulariser").value(1)).andExpect(jsonPath("$.totalNonPayeMillimes").value(0));
        kine.get(ENC + "?patientId=" + s.patient()).andExpect(jsonPath("$.content[0].regularisation.requise").value(true));
    }

    @Test
    void le_signal_disparait_si_la_pec_est_detachee_et_une_pec_changee_donne_pec_changee() throws Exception {
        Scenario s = seancePayeeHorsCnamPuisPecCreee();
        rattacherRdv(kine, s.rdv(), s.pec(), false).andExpect(status().isOk());
        rattacherRdv(kine, s.rdv(), null, false).andExpect(status().isOk());
        kine.get(ENC + "/" + s.enc()).andExpect(jsonPath("$.regularisation.requise").value(false));
    }

    @Test
    void corriger_est_refuse_tant_qu_un_paiement_non_annule_existe_409_non_corrigeable_raison_paiement_actif() throws Exception {
        Scenario s = seancePayeeHorsCnamPuisPecCreee();
        rattacherRdv(kine, s.rdv(), s.pec(), false).andExpect(status().isOk());
        Map<String, Object> avant = ligneEncaissement(s.enc());
        corriger(kine, s.enc(), null).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ENCAISSEMENT_NON_CORRIGEABLE"))
                .andExpect(jsonPath("$.raison").value("PAIEMENT_ACTIF"));
        assertThat(ligneEncaissement(s.enc())).isEqualTo(avant);
    }

    @Test
    void corriger_est_refuse_tant_qu_une_facture_active_existe_raison_facture_active() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 11_500);
        emettreFacture(kine, enc).andExpect(status().isCreated());
        corriger(kine, enc, 12_000L).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ENCAISSEMENT_NON_CORRIGEABLE"))
                .andExpect(jsonPath("$.raison").value("FACTURE_ACTIVE"));
    }

    @Test
    void corriger_une_creance_abandonnee_est_refuse_raison_encaissement_abandonne() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 11_500);
        proprietaire().update("update encaissement set statut = 'ABANDONNEE' where id = ?", enc);
        corriger(kine, enc, null, versionEncaissement(enc)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ENCAISSEMENT_NON_CORRIGEABLE"))
                .andExpect(jsonPath("$.raison").value("ENCAISSEMENT_ABANDONNE"));
    }

    @Test
    void parcours_complet_annuler_le_paiement_emettre_l_avoir_puis_corriger_part_11500_reste_15000_signal_leve_et_audit_ancien_nouveau() throws Exception {
        Scenario s = seancePayeeHorsCnamPuisPecCreee();
        rattacherRdv(kine, s.rdv(), s.pec(), false).andExpect(status().isOk());
        String facture = sql("select id::text from facture");

        annulerPaiement(kine, s.paiement()).andExpect(status().isOk());
        corriger(kine, s.enc(), null).andExpect(status().isConflict()).andExpect(jsonPath("$.raison").value("FACTURE_ACTIVE"));
        avoir(kine, UUID.fromString(facture), "REGULARISATION_CNAM").andExpect(status().isCreated());

        ResultActions r = corriger(kine, s.enc(), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.partCnamMillimes").value(11_500))
                .andExpect(jsonPath("$.resteAChargeMillimes").value(15_000))
                .andExpect(jsonPath("$.tarifTotalMillimes").value(26_500))
                .andExpect(jsonPath("$.soldeMillimes").value(15_000))
                .andExpect(jsonPath("$.pecId").value(s.pec().toString()))
                .andExpect(jsonPath("$.typeDocument").value("RECU"))
                .andExpect(jsonPath("$.regularisation.requise").value(false))
                .andExpect(jsonPath("$.avertissements.length()").value(0));
        assertThat((Integer) JsonPath.read(texte(r), "$.version")).isGreaterThan(0);

        Map<String, Object> ligne = proprietaire().queryForMap("select * from audit_log where action = 'UPDATE_ENCAISSEMENT' and cabinet_id = ?", cabinetA.id());
        assertThat(ligne.get("ressource_id")).isEqualTo(s.enc());
        assertThat(ligne.get("patient_id")).isEqualTo(s.patient());
        String details = String.valueOf(ligne.get("details"));
        assertThat(details).contains("CORRECTION").contains("ancien").contains("nouveau").doesNotContain("Fictif").doesNotContain("Amel");
        assertThat((Integer) JsonPath.read(details, "$.ancien.partCnamMillimes")).isZero();
        assertThat((Integer) JsonPath.read(details, "$.nouveau.partCnamMillimes")).isEqualTo(11_500);
        assertThat((Boolean) JsonPath.read(details, "$.ancien.avecPec")).isFalse();
        assertThat((Boolean) JsonPath.read(details, "$.nouveau.avecPec")).isTrue();

        // le patient paie désormais SA part avec un reçu
        payer(kine, s.enc(), 15_000, "ESPECES").andExpect(status().isCreated()).andExpect(jsonPath("$.recu.numeroAffiche").value("R-0001/2026"))
                .andExpect(jsonPath("$.facture").isEmpty());
    }

    @Test
    void corriger_une_faute_de_frappe_du_tarif_sans_paiement_ni_facture() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 11_500);
        long version = versionEncaissement(enc);
        corriger(kine, enc, 20_000L).andExpect(status().isOk()).andExpect(jsonPath("$.tarifTotalMillimes").value(20_000))
                .andExpect(jsonPath("$.resteAChargeMillimes").value(20_000)).andExpect(jsonPath("$.partCnamMillimes").value(0))
                .andExpect(jsonPath("$.version").value(version + 1));
        assertThat(compter("select tarif_total_millimes from encaissement where id = ?", enc)).isEqualTo(20_000);
    }

    @Test
    void un_tarif_inferieur_ou_egal_a_la_part_cnam_donne_un_reste_nul() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        corriger(kine, enc, 8_000L).andExpect(status().isOk()).andExpect(jsonPath("$.partCnamMillimes").value(11_500)).andExpect(jsonPath("$.resteAChargeMillimes").value(0))
                .andExpect(jsonPath("$.soldeMillimes").value(0));
    }

    @Test
    void un_tarif_hors_bornes_400_une_version_perimee_409_et_rien_n_est_ecrit() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 11_500);
        Map<String, Object> avant = ligneEncaissement(enc);
        corriger(kine, enc, 0L).andExpect(status().isBadRequest());
        corriger(kine, enc, 100_000_001L).andExpect(status().isBadRequest());
        corriger(kine, enc, 12_000L, versionEncaissement(enc) + 7).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));
        kine.post(ENC + "/" + enc + "/corriger", Map.of("tarifTotalMillimes", 12_000)).andExpect(status().isBadRequest()); // version obligatoire
        assertThat(ligneEncaissement(enc)).isEqualTo(avant);
    }

    @Test
    void la_correction_relit_l_etat_courant_de_la_seance_hors_accord_et_pec() throws Exception {
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecCreee(kine, pec(patient));
        UUID rdv = seanceEffectueeAvecPec(kine, patient, pec, "2026-12-07", "09:00");
        UUID enc = encaissementOuvert(kine, rdv, 26_500L); // part 11 500
        rattacherRdv(kine, rdv, null, false).andExpect(status().isOk()); // détachée : la part CNAM devrait disparaître
        kine.get(ENC + "/" + enc).andExpect(jsonPath("$.regularisation.requise").value(true)).andExpect(jsonPath("$.regularisation.motif").value("PEC_RETIREE"))
                .andExpect(jsonPath("$.partCnamMillimes").value(11_500));
        corriger(kine, enc, null).andExpect(status().isOk()).andExpect(jsonPath("$.partCnamMillimes").value(0)).andExpect(jsonPath("$.resteAChargeMillimes").value(26_500))
                .andExpect(jsonPath("$.pecId").isEmpty()).andExpect(jsonPath("$.typeDocument").value("FACTURE")).andExpect(jsonPath("$.regularisation.requise").value(false));
    }

    @Test
    void corriger_exige_encaissement_annuler_la_secretaire_403_et_un_autre_cabinet_404_sans_ecriture() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 11_500);
        Map<String, Object> avant = ligneEncaissement(enc);
        corriger(connecte(SECRETAIRE_A), enc, 12_000L).andExpect(status().isForbidden());
        corriger(connecte(KINE_B), enc, 12_000L, 0).andExpect(status().isNotFound());
        assertThat(ligneEncaissement(enc)).isEqualTo(avant);
        client().get(ENC + "/" + enc).andExpect(status().isUnauthorized());
    }

    @Test
    void la_correction_d_un_patient_archive_404_sans_ecriture() throws Exception {
        UUID patient = patient(kine, "Sami");
        UUID enc = encaissementOuvert(kine, seanceEffectuee(kine, patient, "2026-12-07", "09:00"), 11_500L);
        proprietaire().update("update patient set archive_le = now() where id = ?", patient);
        Map<String, Object> avant = ligneEncaissement(enc);
        corriger(kine, enc, 12_000L).andExpect(status().isNotFound());
        assertThat(ligneEncaissement(enc)).isEqualTo(avant);
        assertThat(compterAudit(cabinetA.id(), "UPDATE_ENCAISSEMENT")).isZero();
    }
}
