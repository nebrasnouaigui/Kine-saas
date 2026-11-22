package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/**
 * S6a T7 (critères S6a-3, S6a-9) : solde d'un patient (total non payé, nombre d'impayés, séances à encaisser, créances à régulariser). 404 uniforme pour un
 * patient inconnu, d'un autre cabinet ou archivé ; audit READ_ENCAISSEMENT avec patient_id ; minimisation. Données fictives ; horloge fixée (2026-12-07).
 */
class SoldePatientApiTest extends FacturationTestBase {

    private ClientHttp kine;

    @BeforeEach
    void connecterKine() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kine = connecte(KINE_A);
    }

    private static String solde(UUID patient) {
        return "/api/v1/patients/" + patient + "/solde";
    }

    @Test
    void un_patient_sans_rien_a_payer_donne_zero_partout() throws Exception {
        UUID patient = patient(kine, "Amel");
        kine.get(solde(patient)).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.totalNonPayeMillimes").value(0))
                .andExpect(jsonPath("$.encaissementsImpayes").value(0))
                .andExpect(jsonPath("$.seancesAEncaisser").value(0))
                .andExpect(jsonPath("$.encaissementsARegulariser").value(0));
    }

    @Test
    void une_seance_effectuee_sans_creance_ouverte_est_une_seance_a_encaisser_et_ne_l_est_plus_une_fois_la_creance_ouverte() throws Exception {
        UUID patient = patient(kine, "Amel");
        UUID rdv = seanceEffectuee(kine, patient, "2026-12-07", "09:00");
        kine.get(solde(patient)).andExpect(jsonPath("$.seancesAEncaisser").value(1)).andExpect(jsonPath("$.totalNonPayeMillimes").value(0));
        encaissementOuvert(kine, rdv, 11_500L);
        kine.get(solde(patient)).andExpect(jsonPath("$.seancesAEncaisser").value(0)).andExpect(jsonPath("$.totalNonPayeMillimes").value(11_500))
                .andExpect(jsonPath("$.encaissementsImpayes").value(1));
    }

    @Test
    void seules_les_seances_effectuees_comptent_pas_les_planifiees_ni_les_annulees() throws Exception {
        UUID patient = patient(kine, "Amel");
        rendezVousUnique(kine, patient, "2026-12-07", "09:00", null); // PLANIFIE
        UUID annulee = rendezVousUnique(kine, patient, "2026-12-08", "09:00", null);
        statut(kine, annulee, "ANNULE", false).andExpect(status().isOk());
        seanceEffectuee(kine, patient, "2026-12-09", "09:00");
        kine.get(solde(patient)).andExpect(jsonPath("$.seancesAEncaisser").value(1));
    }

    @Test
    void un_paiement_partiel_de_10000_sur_15000_donne_un_non_paye_de_5000_et_un_impaye_puis_zero_au_solde_nul() throws Exception {
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecCreee(kine, pec(patient));
        UUID enc = encaissementOuvert(kine, seanceEffectueeAvecPec(kine, patient, pec, "2026-12-07", "09:00"), 26_500L);
        payer(kine, enc, 10_000, "ESPECES").andExpect(status().isCreated());
        kine.get(solde(patient)).andExpect(jsonPath("$.totalNonPayeMillimes").value(5_000)).andExpect(jsonPath("$.encaissementsImpayes").value(1))
                .andExpect(jsonPath("$.seancesAEncaisser").value(0));
        payer(kine, enc, 5_000, "ESPECES").andExpect(status().isCreated());
        kine.get(solde(patient)).andExpect(jsonPath("$.totalNonPayeMillimes").value(0)).andExpect(jsonPath("$.encaissementsImpayes").value(0));
    }

    @Test
    void le_total_non_paye_somme_les_soldes_des_creances_ouvertes_du_patient_et_pas_ceux_des_autres_patients() throws Exception {
        UUID patient = patient(kine, "Amel");
        encaissementOuvert(kine, seanceEffectuee(kine, patient, "2026-12-07", "09:00"), 11_500L);
        encaissementOuvert(kine, seanceEffectuee(kine, patient, "2026-12-09", "09:00"), 26_500L);
        encaissementHorsCnam(kine, "Sami", "2026-12-07", "10:00", 11_500);
        kine.get(solde(patient)).andExpect(jsonPath("$.totalNonPayeMillimes").value(38_000)).andExpect(jsonPath("$.encaissementsImpayes").value(2));
    }

    @Test
    void une_creance_abandonnee_ne_compte_pas_comme_impaye_et_sa_seance_effectuee_redevient_a_encaisser() throws Exception {
        UUID patient = patient(kine, "Amel");
        UUID enc = encaissementOuvert(kine, seanceEffectuee(kine, patient, "2026-12-07", "09:00"), 11_500L);
        proprietaire().update("update encaissement set statut = 'ABANDONNEE' where id = ?", enc);
        kine.get(solde(patient)).andExpect(jsonPath("$.totalNonPayeMillimes").value(0)).andExpect(jsonPath("$.encaissementsImpayes").value(0))
                .andExpect(jsonPath("$.seancesAEncaisser").value(1));
    }

    @Test
    void patient_inconnu_d_un_autre_cabinet_ou_archive_404_au_corps_identique_et_rien_d_audite() throws Exception {
        UUID patientB = patient(connecte(KINE_B), "Hela");
        UUID archive = patient(kine, "Sami");
        proprietaire().update("update patient set archive_le = now() where id = ?", archive);
        UUID inconnu = UUID.randomUUID();
        String corpsInconnu = sansIdentifiants(texte(kine.get(solde(inconnu)).andExpect(status().isNotFound())));
        assertThat(sansIdentifiants(texte(kine.get(solde(patientB)).andExpect(status().isNotFound())))).isEqualTo(corpsInconnu);
        assertThat(sansIdentifiants(texte(kine.get(solde(archive)).andExpect(status().isNotFound())))).isEqualTo(corpsInconnu);
        assertThat(compterAudit(cabinetA.id(), "READ_ENCAISSEMENT")).isZero();
    }

    @Test
    void la_lecture_est_auditee_read_encaissement_avec_le_patient_sans_nom_ni_montant() throws Exception {
        UUID patient = patient(kine, "Amel");
        encaissementOuvert(kine, seanceEffectuee(kine, patient, "2026-12-07", "09:00"), 11_500L);
        long avant = compterAudit(cabinetA.id(), "READ_ENCAISSEMENT");
        kine.get(solde(patient)).andExpect(status().isOk());
        assertThat(compterAudit(cabinetA.id(), "READ_ENCAISSEMENT")).isEqualTo(avant + 1);
        Map<String, Object> ligne = proprietaire().queryForMap("select * from audit_log where action = 'READ_ENCAISSEMENT' and cabinet_id = ? order by occurred_at desc, id limit 1",
                cabinetA.id());
        assertThat(ligne.get("patient_id")).isEqualTo(patient);
        assertThat(String.valueOf(ligne.get("details"))).doesNotContain("Fictif").doesNotContain("Amel");
        assertSansMontant(String.valueOf(ligne.get("details")), 11_500);
    }

    @Test
    void la_secretaire_lit_le_solde_sans_telephone_ni_date_de_naissance_et_sans_session_401() throws Exception {
        UUID patient = patient(kine, "Amel");
        String corps = texte(connecte(SECRETAIRE_A).get(solde(patient)).andExpect(status().isOk()));
        assertThat(corps).doesNotContain("telephone").doesNotContain("dateNaissance").doesNotContain("00 000 101").doesNotContain("Fictif");
        client().get(solde(patient)).andExpect(status().isUnauthorized());
    }
}
