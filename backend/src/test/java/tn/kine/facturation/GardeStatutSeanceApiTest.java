package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tn.kine.support.ClientHttp;

/**
 * S6a T8 (critère S6a-12, D-36 pour la part paiement) : garde du statut de séance. Quitter EFFECTUE est refusé tant qu'un paiement non annulé (409
 * SEANCE_ENCAISSEE) ou une facture active (409 SEANCE_FACTUREE) existe, et abandonne la créance sinon (même transaction) ; la rouvrir donne un NOUVEL instantané.
 * Données fictives ; horloge fixée (2026-12-07 à Tunis).
 */
class GardeStatutSeanceApiTest extends FacturationTestBase {

    private ClientHttp kine;

    @BeforeEach
    void connecterKine() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kine = connecte(KINE_A);
    }

    private UUID rdvDe(UUID enc) {
        return proprietaire().queryForObject("select rendez_vous_id from encaissement where id = ?", UUID.class, enc);
    }

    private String statutRdv(UUID rdv) {
        return sql("select statut from rendez_vous where id = ?", rdv);
    }

    @ParameterizedTest
    @ValueSource(strings = {"PLANIFIE", "ABSENT", "ANNULE"})
    void quitter_effectue_avec_un_paiement_non_annule_409_seance_encaissee_et_rien_n_est_ecrit(String cible) throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        payer(kine, enc, 5_000, "ESPECES").andExpect(status().isCreated());
        UUID rdv = rdvDe(enc);
        long versionRdv = versionRdv(rdv);
        int audits = compterAudit(cabinetA.id(), "UPDATE_RDV");

        statut(kine, rdv, cible, false).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SEANCE_ENCAISSEE"));
        assertThat(statutRdv(rdv)).isEqualTo("EFFECTUE");
        assertThat(versionRdv(rdv)).isEqualTo(versionRdv);
        assertThat(compterAudit(cabinetA.id(), "UPDATE_RDV")).isEqualTo(audits);
        assertThat(sql("select statut from encaissement where id = ?", enc)).isEqualTo("OUVERTE");
    }

    @Test
    void quitter_effectue_avec_une_facture_active_et_sans_paiement_409_seance_facturee() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 11_500);
        emettreFacture(kine, enc).andExpect(status().isCreated());
        UUID rdv = rdvDe(enc);
        statut(kine, rdv, "PLANIFIE", false).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SEANCE_FACTUREE"));
        assertThat(statutRdv(rdv)).isEqualTo("EFFECTUE");
        assertThat(sql("select statut from encaissement where id = ?", enc)).isEqualTo("OUVERTE");
    }

    @Test
    void une_seance_hors_cnam_payee_et_facturee_donne_seance_encaissee_d_abord() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 11_500);
        payer(kine, enc, 11_500, "ESPECES").andExpect(status().isCreated());
        statut(kine, rdvDe(enc), "ANNULE", false).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SEANCE_ENCAISSEE"));
    }

    @Test
    void sans_paiement_ni_facture_la_creance_est_abandonnee_dans_la_meme_transaction_et_l_audit_porte_le_patient() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        UUID rdv = rdvDe(enc);
        long versionAvant = versionEncaissement(enc);

        statut(kine, rdv, "ABSENT", false).andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("ABSENT"));
        assertThat(sql("select statut from encaissement where id = ?", enc)).isEqualTo("ABANDONNEE");
        assertThat(versionEncaissement(enc)).isGreaterThan(versionAvant);
        Map<String, Object> ligne = proprietaire().queryForMap("select * from audit_log where action = 'UPDATE_ENCAISSEMENT' and cabinet_id = ?", cabinetA.id());
        assertThat(ligne.get("ressource_type")).isEqualTo("ENCAISSEMENT");
        assertThat(ligne.get("ressource_id")).isEqualTo(enc);
        assertThat(ligne.get("patient_id")).isEqualTo(proprietaire().queryForObject("select patient_id from encaissement where id = ?", UUID.class, enc));
        assertThat(String.valueOf(ligne.get("details"))).contains("ABANDON").doesNotContain("Fictif").doesNotContain("Amel");
        kine.get(ENC + "/" + enc).andExpect(jsonPath("$.statut").value("ABANDONNEE"));
    }

    @Test
    void un_paiement_annule_puis_une_facture_annulee_par_avoir_ne_bloquent_plus_la_sortie() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 11_500);
        UUID p = idDuPaiement(payer(kine, enc, 11_500, "ESPECES").andExpect(status().isCreated()));
        String facture = sql("select id::text from facture");
        statut(kine, rdvDe(enc), "PLANIFIE", false).andExpect(status().isConflict());
        annulerPaiement(kine, p).andExpect(status().isOk());
        statut(kine, rdvDe(enc), "PLANIFIE", false).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SEANCE_FACTUREE")); // la facture reste active
        avoir(kine, UUID.fromString(facture), "ERREUR_PATIENT").andExpect(status().isCreated());
        statut(kine, rdvDe(enc), "PLANIFIE", false).andExpect(status().isOk());
        assertThat(sql("select statut from encaissement where id = ?", enc)).isEqualTo("ABANDONNEE");
    }

    @Test
    void un_recu_annule_puis_la_sortie_est_possible_pour_un_patient_avec_pec() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        UUID p = idDuPaiement(payer(kine, enc, 15_000, "ESPECES").andExpect(status().isCreated()));
        annulerPaiement(kine, p).andExpect(status().isOk());
        statut(kine, rdvDe(enc), "PLANIFIE", false).andExpect(status().isOk());
        assertThat(sql("select statut from encaissement where id = ?", enc)).isEqualTo("ABANDONNEE");
    }

    @Test
    void une_seance_sans_creance_quitte_effectue_normalement() throws Exception {
        UUID patient = patient(kine, "Amel");
        UUID rdv = seanceEffectuee(kine, patient, "2026-12-07", "09:00");
        statut(kine, rdv, "PLANIFIE", false).andExpect(status().isOk());
        assertThat(compter("select count(*) from encaissement")).isZero();
        assertThat(compterAudit(cabinetA.id(), "UPDATE_ENCAISSEMENT")).isZero();
    }

    @Test
    void rouvrir_une_creance_abandonnee_donne_un_nouvel_instantane_201_et_le_paiement_redevient_possible() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 11_500);
        UUID rdv = rdvDe(enc);
        statut(kine, rdv, "PLANIFIE", false).andExpect(status().isOk());
        assertThat(sql("select statut from encaissement where id = ?", enc)).isEqualTo("ABANDONNEE");
        payer(kine, enc, 1_000, "ESPECES").andExpect(status().isConflict()); // abandonnée ou séance non effectuée : jamais payable

        statut(kine, rdv, "EFFECTUE", false).andExpect(status().isOk());
        ouvrir(kine, rdv, 26_500L).andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(enc.toString())).andExpect(jsonPath("$.statut").value("OUVERTE"))
                .andExpect(jsonPath("$.tarifTotalMillimes").value(26_500)).andExpect(jsonPath("$.resteAChargeMillimes").value(26_500));
        assertThat(compter("select count(*) from encaissement")).isEqualTo(1);
        payer(kine, enc, 26_500, "ESPECES").andExpect(status().isCreated()).andExpect(jsonPath("$.facture.totalTtcMillimes").value(26_500));
    }

    @Test
    void une_ouverture_apres_changement_de_pec_fige_la_nouvelle_part_cnam_reouverture() throws Exception {
        UUID patient = patientCnam(kine, "Amel");
        UUID rdv = seanceEffectuee(kine, patient, "2026-12-07", "09:00");
        UUID enc = encaissementOuvert(kine, rdv, 26_500L); // hors CNAM : part 0
        statut(kine, rdv, "PLANIFIE", false).andExpect(status().isOk());
        UUID pec = pecCreee(kine, pec(patient));
        rattacherRdv(kine, rdv, pec, false).andExpect(status().isOk());
        statut(kine, rdv, "EFFECTUE", false).andExpect(status().isOk());
        ouvrir(kine, rdv, 26_500L).andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(enc.toString())).andExpect(jsonPath("$.partCnamMillimes").value(11_500))
                .andExpect(jsonPath("$.resteAChargeMillimes").value(15_000)).andExpect(jsonPath("$.typeDocument").value("RECU"));
    }

    @Test
    void la_garde_n_agit_que_sur_la_sortie_d_effectue_entrer_en_effectue_reste_libre() throws Exception {
        UUID patient = patient(kine, "Amel");
        UUID rdv = rendezVousUnique(kine, patient, "2026-12-07", "09:00", null);
        statut(kine, rdv, "EFFECTUE", false).andExpect(status().isOk());
        assertThat(compter("select count(*) from encaissement")).isZero();
    }

    @Test
    void un_autre_cabinet_ne_peut_pas_declencher_la_garde_404() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        payer(kine, enc, 5_000, "ESPECES").andExpect(status().isCreated());
        statut(connecte(KINE_B), rdvDe(enc), "PLANIFIE", false).andExpect(status().isNotFound());
        assertThat(statutRdv(rdvDe(enc))).isEqualTo("EFFECTUE");
    }
}
