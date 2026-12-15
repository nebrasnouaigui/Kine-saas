package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.ClientHttp;

/**
 * S6a T4 (critères S6a-2, S6a-3, S6a-11) : paiement, reçu R- (patient AVEC PEC), facture automatique au solde nul (patient hors CNAM), bornes du montant,
 * modes, date du cabinet, double soumission, concurrence, audit. Montants et noms FICTIFS ; l'horloge est fixée (2026-12-07, Tunis UTC+1).
 */
class PaiementApiTest extends FacturationTestBase {

    private ClientHttp kine;

    @BeforeEach
    void connecterKine() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kine = connecte(KINE_A);
    }

    private List<Integer> codes(List<CompletableFuture<ResultActions>> envois) throws Exception {
        List<Integer> codes = new ArrayList<>();
        for (CompletableFuture<ResultActions> f : envois) codes.add(f.get(120, TimeUnit.SECONDS).andReturn().getResponse().getStatus());
        return codes;
    }

    // reçu (patient avec PEC)

    @Test
    void pec_15000_especes_donne_un_paiement_un_recu_R_0001_avec_le_nom_la_date_de_la_seance_le_montant_le_mode_et_un_solde_nul() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        ResultActions r = payer(kine, enc, 15_000, "ESPECES").andExpect(status().isCreated())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.paiement.type").value("PAIEMENT"))
                .andExpect(jsonPath("$.paiement.montantMillimes").value(15_000))
                .andExpect(jsonPath("$.paiement.mode").value("ESPECES"))
                .andExpect(jsonPath("$.paiement.datePaiement").value("2026-12-07"))
                .andExpect(jsonPath("$.paiement.annulePaiementId").isEmpty())
                .andExpect(jsonPath("$.recu.numeroAffiche").value("R-0001/2026"))
                .andExpect(jsonPath("$.recu.numero").value(1))
                .andExpect(jsonPath("$.recu.annee").value(2026))
                .andExpect(jsonPath("$.recu.statut").value("EMIS"))
                .andExpect(jsonPath("$.recu.patient.nom").value("Fictif"))
                .andExpect(jsonPath("$.recu.patient.prenom").value("Amel"))
                .andExpect(jsonPath("$.recu.debutSeance").value("2026-12-07T08:00:00Z"))
                .andExpect(jsonPath("$.recu.montantMillimes").value(15_000))
                .andExpect(jsonPath("$.recu.mode").value("ESPECES"))
                .andExpect(jsonPath("$.recu.datePaiement").value("2026-12-07"))
                .andExpect(jsonPath("$.recu.mentionCle").value("recu.mention"))
                .andExpect(jsonPath("$.facture").isEmpty())
                .andExpect(jsonPath("$.encaissement.soldeMillimes").value(0))
                .andExpect(jsonPath("$.encaissement.totalPayeMillimes").value(15_000))
                .andExpect(jsonPath("$.encaissement.paiements.length()").value(1));
        String recuId = lire(r, "$.recu.id");
        assertThat(lire(r, "$.paiement.recuId").toString()).isEqualTo(recuId);
        assertThat(lire(kine.get(ENC + "/" + enc), "$.paiements[0].recuId").toString()).isEqualTo(recuId);
        assertThat(compter("select count(*) from facture")).as("aucune facture pour un patient avec PEC").isZero();
    }

    @Test
    void le_recu_se_relit_avec_ses_donnees_et_la_lecture_est_auditee_avec_le_patient() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        String recu = lire(payer(kine, enc, 15_000, "CHEQUE").andExpect(status().isCreated()), "$.recu.id");
        kine.get(RECUS + "/" + recu).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.numeroAffiche").value("R-0001/2026"))
                .andExpect(jsonPath("$.mode").value("CHEQUE"))
                .andExpect(jsonPath("$.montantMillimes").value(15_000))
                .andExpect(jsonPath("$.patient.nom").value("Fictif"));
        Map<String, Object> ligne = proprietaire().queryForMap("select * from audit_log where action = 'READ_RECU' and cabinet_id = ?", cabinetA.id());
        assertThat(ligne.get("ressource_type")).isEqualTo("RECU");
        assertThat(ligne.get("ressource_id")).isEqualTo(UUID.fromString(recu));
        assertThat(ligne.get("patient_id")).isNotNull();
        assertThat(String.valueOf(ligne.get("details"))).doesNotContain("Fictif").doesNotContain("Amel");
    }

    @Test
    void partiel_10000_puis_5000_pec_deux_recus_R_0001_et_R_0002_solde_nul() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        payer(kine, enc, 10_000, "ESPECES").andExpect(status().isCreated()).andExpect(jsonPath("$.recu.numeroAffiche").value("R-0001/2026"))
                .andExpect(jsonPath("$.encaissement.soldeMillimes").value(5_000));
        payer(kine, enc, 5_000, "VIREMENT").andExpect(status().isCreated()).andExpect(jsonPath("$.recu.numeroAffiche").value("R-0002/2026"))
                .andExpect(jsonPath("$.encaissement.soldeMillimes").value(0)).andExpect(jsonPath("$.encaissement.paiements.length()").value(2));
        assertThat(compter("select count(*) from recu where cabinet_id = ?", cabinetA.id())).isEqualTo(2);
        assertThat(compter("select dernier_numero from compteur_numerotation where cabinet_id = ? and type = 'RECU' and cle = '2026'", cabinetA.id())).isEqualTo(2);
    }

    // facture automatique (patient hors CNAM)

    @Test
    void hors_cnam_11500_solde_nul_facture_emise_dans_la_meme_transaction_aucun_recu() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 11_500);
        payer(kine, enc, 11_500, "ESPECES").andExpect(status().isCreated())
                .andExpect(jsonPath("$.recu").isEmpty())
                .andExpect(jsonPath("$.facture.type").value("FACTURE"))
                .andExpect(jsonPath("$.facture.essai").value(true))
                .andExpect(jsonPath("$.facture.numeroAffiche").value("E-0001/2026"))
                .andExpect(jsonPath("$.facture.totalTtcMillimes").value(11_500))
                .andExpect(jsonPath("$.facture.totalHtMillimes").value(10_748))
                .andExpect(jsonPath("$.facture.clientNom").value("Sami Fictif"))
                .andExpect(jsonPath("$.encaissement.soldeMillimes").value(0))
                .andExpect(jsonPath("$.encaissement.facture.numeroAffiche").value("E-0001/2026"))
                .andExpect(jsonPath("$.paiement.recuId").isEmpty());
        assertThat(compter("select count(*) from recu")).isZero();
        assertThat(compter("select count(*) from compteur_numerotation where type = 'RECU'")).as("aucun compteur de reçu touché").isZero();
        assertThat(compterAudit(cabinetA.id(), "CREATE_FACTURE")).isEqualTo(1);
    }

    @Test
    void paiement_partiel_hors_cnam_aucun_document_puis_le_solde_nul_emet_la_facture() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 11_500);
        payer(kine, enc, 6_000, "ESPECES").andExpect(status().isCreated()).andExpect(jsonPath("$.recu").isEmpty()).andExpect(jsonPath("$.facture").isEmpty())
                .andExpect(jsonPath("$.encaissement.soldeMillimes").value(5_500)).andExpect(jsonPath("$.encaissement.facture").isEmpty());
        assertThat(compter("select count(*) from facture")).isZero();
        payer(kine, enc, 5_500, "CHEQUE").andExpect(status().isCreated()).andExpect(jsonPath("$.facture.numeroAffiche").value("E-0001/2026"));
    }

    @Test
    void une_facture_emise_avant_le_paiement_est_renvoyee_au_solde_nul_sans_nouveau_numero() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 11_500);
        String facture = lire(emettreFacture(kine, enc).andExpect(status().isCreated()), "$.id");
        payer(kine, enc, 11_500, "VIREMENT").andExpect(status().isCreated()).andExpect(jsonPath("$.facture.id").value(facture));
        assertThat(compter("select count(*) from facture")).isEqualTo(1);
        assertThat(compter("select dernier_numero from compteur_numerotation where type = 'FACTURE_ESSAI'")).isEqualTo(1);
    }

    // bornes et modes

    @Test
    void cinq_mille_un_sur_un_solde_de_5000_est_refuse_400_out_of_range_sur_montantMillimes_et_rien_n_est_ecrit() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 16_500); // part 11 500, reste 5 000
        payer(kine, enc, 5_001, "ESPECES").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("montantMillimes")).andExpect(jsonPath("$.errors[0].code").value("OUT_OF_RANGE"));
        assertThat(compter("select count(*) from paiement_patient")).isZero();
        assertThat(compter("select count(*) from compteur_numerotation where type = 'RECU'")).isZero();
        payer(kine, enc, 5_000, "ESPECES").andExpect(status().isCreated()); // le solde exact passe
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void un_montant_nul_ou_negatif_est_refuse_400(long montant) throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        payer(kine, enc, montant, "ESPECES").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("montantMillimes"));
        assertThat(compter("select count(*) from paiement_patient")).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ESPECES", "CHEQUE", "VIREMENT"})
    void les_trois_modes_sont_acceptes_et_le_mode_est_enregistre(String mode) throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        payer(kine, enc, 1_000, mode).andExpect(status().isCreated()).andExpect(jsonPath("$.paiement.mode").value(mode)).andExpect(jsonPath("$.recu.mode").value(mode));
        assertThat(sql("select mode from paiement_patient")).isEqualTo(mode);
    }

    @ParameterizedTest
    @ValueSource(strings = {"CARTE", "espece", ""})
    void un_mode_inconnu_est_refuse_400(String mode) throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        payer(kine, enc, 1_000, mode).andExpect(status().isBadRequest());
        assertThat(compter("select count(*) from paiement_patient")).isZero();
    }

    @Test
    void sans_mode_ou_sans_version_ou_sans_montant_400() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        kine.post(ENC + "/" + enc + "/paiements", Map.of("montantMillimes", 1_000, "version", 0)).andExpect(status().isBadRequest());
        kine.post(ENC + "/" + enc + "/paiements", Map.of("montantMillimes", 1_000, "mode", "ESPECES")).andExpect(status().isBadRequest());
        kine.post(ENC + "/" + enc + "/paiements", Map.of("mode", "ESPECES", "version", 0)).andExpect(status().isBadRequest());
        assertThat(compter("select count(*) from paiement_patient")).isZero();
    }

    // date, versions, concurrence

    @Test
    void la_date_du_paiement_est_le_jour_du_cabinet_31_decembre_23h30_utc_donne_le_1er_janvier_a_tunis() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        fixer(Instant.parse("2026-12-31T23:30:00Z"));
        payer(kine, enc, 1_000, "ESPECES").andExpect(status().isCreated()).andExpect(jsonPath("$.paiement.datePaiement").value("2027-01-01"))
                .andExpect(jsonPath("$.recu.annee").value(2027)).andExpect(jsonPath("$.recu.numeroAffiche").value("R-0001/2027"));
        assertThat(sql("select date_paiement::text from paiement_patient")).isEqualTo("2027-01-01");
    }

    @Test
    void double_soumission_avec_la_meme_version_409_version_conflict_un_seul_paiement() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        long version = versionEncaissement(enc);
        payer(kine, enc, 5_000, "ESPECES", version).andExpect(status().isCreated());
        payer(kine, enc, 5_000, "ESPECES", version).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));
        assertThat(compter("select count(*) from paiement_patient")).isEqualTo(1);
        assertThat(compter("select count(*) from recu")).isEqualTo(1);
    }

    @Test
    void la_version_de_l_encaissement_s_incremente_a_chaque_paiement() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        long v0 = versionEncaissement(enc);
        payer(kine, enc, 5_000, "ESPECES").andExpect(status().isCreated());
        assertThat(versionEncaissement(enc)).isGreaterThan(v0);
    }

    @Test
    void deux_paiements_simultanes_de_15000_sur_un_reste_de_15000_un_succes_et_un_400_aucun_surpaiement() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        ClientHttp a = connecte(KINE_A);
        ClientHttp b = connecte(KINE_A);
        long version = versionEncaissement(enc);
        CountDownLatch depart = new CountDownLatch(1);
        List<CompletableFuture<ResultActions>> envois = new ArrayList<>();
        for (ClientHttp c : List.of(a, b)) {
            envois.add(CompletableFuture.supplyAsync(() -> {
                try {
                    depart.await();
                    return payer(c, enc, 15_000, "ESPECES", version);
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }));
        }
        depart.countDown();
        assertThat(codes(envois)).containsExactlyInAnyOrder(201, 400);
        assertThat(compter("select count(*) from paiement_patient")).isEqualTo(1);
        assertThat(compter("select count(*) from recu")).isEqualTo(1);
        assertThat(compter("select dernier_numero from compteur_numerotation where type = 'RECU'")).isEqualTo(1);
        kine.get(ENC + "/" + enc).andExpect(jsonPath("$.soldeMillimes").value(0));
    }

    @Test
    void des_paiements_simultanes_relisant_la_version_sont_tous_pris_en_compte_dans_la_limite_du_solde_numeros_continus() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500); // reste 15 000
        List<ClientHttp> clients = new ArrayList<>();
        for (int i = 0; i < 6; i++) clients.add(connecte(KINE_A));
        CountDownLatch depart = new CountDownLatch(1);
        List<CompletableFuture<ResultActions>> envois = new ArrayList<>();
        for (ClientHttp c : clients) {
            envois.add(CompletableFuture.supplyAsync(() -> {
                try {
                    depart.await();
                    for (int tentative = 0; tentative < 20; tentative++) { // relit la version comme le ferait l'écran, puis réessaie sur un conflit
                        ResultActions r = payer(c, enc, 3_000, "ESPECES");
                        if (r.andReturn().getResponse().getStatus() != 409) return r;
                    }
                    throw new IllegalStateException("conflits persistants");
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }));
        }
        depart.countDown();
        List<Integer> codes = codes(envois);
        assertThat(codes.stream().filter(c -> c == 201).count()).isEqualTo(5);
        assertThat(codes.stream().filter(c -> c == 400).count()).isEqualTo(1);
        assertThat(compter("select coalesce(sum(montant_millimes), 0) from paiement_patient")).isEqualTo(15_000);
        assertThat(proprietaire().queryForList("select numero from recu order by numero", Integer.class)).containsExactly(1, 2, 3, 4, 5);
    }

    // états refusés

    @Test
    void une_creance_abandonnee_refuse_le_paiement_409_encaissement_abandonne() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        proprietaire().update("update encaissement set statut = 'ABANDONNEE' where id = ?", enc);
        payer(kine, enc, 1_000, "ESPECES", versionEncaissement(enc)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ENCAISSEMENT_ABANDONNE"));
        assertThat(compter("select count(*) from paiement_patient")).isZero();
    }

    @Test
    void une_seance_relue_non_effectuee_refuse_le_paiement_409_seance_non_effectuee() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        proprietaire().update("update rendez_vous set statut = 'PLANIFIE' where id = (select rendez_vous_id from encaissement where id = ?)", enc);
        payer(kine, enc, 1_000, "ESPECES").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SEANCE_NON_EFFECTUEE"));
        assertThat(compter("select count(*) from paiement_patient")).isZero();
    }

    @Test
    void encaissement_inconnu_404() throws Exception {
        payer(kine, UUID.randomUUID(), 1_000, "ESPECES", 0).andExpect(status().isNotFound());
    }

    // audit, permissions, minimisation

    @Test
    void l_audit_create_paiement_porte_le_patient_et_aucun_nom_ni_montant_nominatif() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        String id = lire(payer(kine, enc, 15_000, "ESPECES").andExpect(status().isCreated()), "$.paiement.id");
        Map<String, Object> ligne = proprietaire().queryForMap("select * from audit_log where action = 'CREATE_PAIEMENT' and cabinet_id = ?", cabinetA.id());
        assertThat(ligne.get("ressource_type")).isEqualTo("PAIEMENT");
        assertThat(ligne.get("ressource_id")).isEqualTo(UUID.fromString(id));
        assertThat(ligne.get("patient_id")).isEqualTo(proprietaire().queryForObject("select patient_id from encaissement where id = ?", UUID.class, enc));
        assertThat(String.valueOf(ligne.get("details"))).contains("ESPECES").contains(enc.toString()).doesNotContain("Fictif").doesNotContain("Amel");
    }

    @Test
    void la_secretaire_encaisse_et_lit_le_recu_la_reponse_ne_porte_ni_telephone_ni_date_de_naissance() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        ClientHttp secretaire = connecte(SECRETAIRE_A);
        ResultActions r = payer(secretaire, enc, 15_000, "ESPECES").andExpect(status().isCreated());
        assertThat(texte(r)).doesNotContain("telephone").doesNotContain("dateNaissance").doesNotContain("00 000 101");
        String recu = texte(secretaire.get(RECUS + "/" + lire(r, "$.recu.id")).andExpect(status().isOk()));
        assertThat(recu).doesNotContain("telephone").doesNotContain("dateNaissance").doesNotContain("00 000 101");
    }

    @Test
    void sans_session_401() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        ClientHttp anonyme = client();
        anonyme.get(RECUS + "/" + UUID.randomUUID()).andExpect(status().isUnauthorized()); // le premier GET pose le jeton CSRF
        anonyme.post(ENC + "/" + enc + "/paiements", Map.of("montantMillimes", 1_000, "mode", "ESPECES", "version", 0)).andExpect(status().isUnauthorized());
        anonyme.post(PAIEMENTS + "/" + UUID.randomUUID() + "/annulation", Map.of()).andExpect(status().isUnauthorized());
    }
}
