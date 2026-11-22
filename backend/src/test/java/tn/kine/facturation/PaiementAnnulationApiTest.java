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
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.ClientHttp;

/**
 * S6a T5 (critère S6a-5) : annulation d'un paiement par une ÉCRITURE INVERSE (jamais de suppression), reçu ANNULE avec son numéro conservé, solde remonté,
 * facture non touchée, droit ENCAISSEMENT_ANNULER (KINE seulement), audit CANCEL_PAIEMENT. Données fictives ; l'horloge est fixée (2026-12-07, Tunis UTC+1).
 */
class PaiementAnnulationApiTest extends FacturationTestBase {

    private ClientHttp kine;

    @BeforeEach
    void connecterKine() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kine = connecte(KINE_A);
    }

    private UUID paiement(ResultActions r) throws Exception {
        return idDuPaiement(r.andExpect(status().isCreated()));
    }

    @Test
    void l_annulation_ajoute_une_ligne_inverse_de_meme_montant_et_mode_marque_le_recu_annule_conserve_son_numero_et_remonte_le_solde() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        UUID p = paiement(payer(kine, enc, 15_000, "CHEQUE"));
        int lignesAvant = compter("select count(*) from paiement_patient");
        fixer(Instant.parse("2026-12-08T11:00:00Z"));

        annulerPaiement(kine, p).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.paiement.type").value("ANNULATION"))
                .andExpect(jsonPath("$.paiement.montantMillimes").value(15_000))
                .andExpect(jsonPath("$.paiement.mode").value("CHEQUE"))
                .andExpect(jsonPath("$.paiement.annulePaiementId").value(p.toString()))
                .andExpect(jsonPath("$.paiement.datePaiement").value("2026-12-08"))
                .andExpect(jsonPath("$.recu.statut").value("ANNULE"))
                .andExpect(jsonPath("$.recu.numeroAffiche").value("R-0001/2026"))
                .andExpect(jsonPath("$.facture").isEmpty())
                .andExpect(jsonPath("$.encaissement.soldeMillimes").value(15_000))
                .andExpect(jsonPath("$.encaissement.totalPayeMillimes").value(0))
                .andExpect(jsonPath("$.encaissement.paiements.length()").value(2))
                .andExpect(jsonPath("$.encaissement.statut").value("OUVERTE"));

        assertThat(compter("select count(*) from paiement_patient")).as("aucune ligne supprimée, une ligne ajoutée").isEqualTo(lignesAvant + 1);
        assertThat(sql("select statut from recu")).isEqualTo("ANNULE");
        assertThat(compter("select numero from recu")).as("numéro conservé").isEqualTo(1);
        assertThat(compter("select count(*) from recu")).isEqualTo(1);
        // la ligne d'origine est intacte
        assertThat(proprietaire().queryForMap("select type, montant_millimes, mode, date_paiement::text as d from paiement_patient where id = ?", p))
                .containsEntry("type", "PAIEMENT").containsEntry("montant_millimes", 15_000L).containsEntry("mode", "CHEQUE").containsEntry("d", "2026-12-07");
    }

    @Test
    void le_numero_du_recu_annule_n_est_pas_reattribue_le_paiement_suivant_recoit_R_0002() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        UUID p = paiement(payer(kine, enc, 15_000, "ESPECES"));
        annulerPaiement(kine, p).andExpect(status().isOk());
        payer(kine, enc, 15_000, "ESPECES").andExpect(status().isCreated()).andExpect(jsonPath("$.recu.numeroAffiche").value("R-0002/2026"));
        assertThat(proprietaire().queryForList("select numero from recu order by numero", Integer.class)).containsExactly(1, 2);
    }

    @Test
    void un_deuxieme_annulation_409_paiement_deja_annule_et_rien_n_est_ecrit() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        UUID p = paiement(payer(kine, enc, 15_000, "ESPECES"));
        annulerPaiement(kine, p).andExpect(status().isOk());
        int lignes = compter("select count(*) from paiement_patient");
        annulerPaiement(kine, p).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PAIEMENT_DEJA_ANNULE"));
        assertThat(compter("select count(*) from paiement_patient")).isEqualTo(lignes);
    }

    @Test
    void annuler_une_ecriture_d_annulation_409() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        UUID p = paiement(payer(kine, enc, 15_000, "ESPECES"));
        UUID annulation = UUID.fromString(lire(annulerPaiement(kine, p).andExpect(status().isOk()), "$.paiement.id"));
        annulerPaiement(kine, annulation).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PAIEMENT_DEJA_ANNULE"));
    }

    @Test
    void deux_annulations_simultanees_un_succes_et_un_409_une_seule_ligne_inverse() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        UUID p = paiement(payer(kine, enc, 15_000, "ESPECES"));
        ClientHttp a = connecte(KINE_A);
        ClientHttp b = connecte(KINE_A);
        CountDownLatch depart = new CountDownLatch(1);
        List<CompletableFuture<ResultActions>> envois = new ArrayList<>();
        for (ClientHttp c : List.of(a, b)) {
            envois.add(CompletableFuture.supplyAsync(() -> {
                try {
                    depart.await();
                    return annulerPaiement(c, p);
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }));
        }
        depart.countDown();
        List<Integer> codes = new ArrayList<>();
        for (CompletableFuture<ResultActions> f : envois) codes.add(f.get(120, TimeUnit.SECONDS).andReturn().getResponse().getStatus());
        assertThat(codes).containsExactlyInAnyOrder(200, 409);
        assertThat(compter("select count(*) from paiement_patient where type = 'ANNULATION'")).isEqualTo(1);
    }

    @Test
    void la_facture_d_un_patient_hors_cnam_reste_emise_apres_l_annulation_du_paiement() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 11_500);
        UUID p = paiement(payer(kine, enc, 11_500, "ESPECES"));
        String facture = sql("select id::text from facture");
        Map<String, Object> avant = proprietaire().queryForMap("select * from facture where id = ?", UUID.fromString(facture));

        annulerPaiement(kine, p).andExpect(status().isOk()).andExpect(jsonPath("$.recu").isEmpty()).andExpect(jsonPath("$.encaissement.soldeMillimes").value(11_500))
                .andExpect(jsonPath("$.encaissement.facture.statut").value("EMISE"));
        assertThat(proprietaire().queryForMap("select * from facture where id = ?", UUID.fromString(facture))).isEqualTo(avant);
        assertThat(compter("select count(*) from facture")).isEqualTo(1);
        // le nouveau paiement complet retrouve la MÊME facture (aucun nouveau numéro)
        payer(kine, enc, 11_500, "VIREMENT").andExpect(status().isCreated()).andExpect(jsonPath("$.facture.id").value(facture));
        assertThat(compter("select count(*) from facture")).isEqualTo(1);
    }

    @Test
    void la_secretaire_ne_peut_pas_annuler_403_et_rien_n_est_ecrit() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        UUID p = paiement(payer(kine, enc, 15_000, "ESPECES"));
        ClientHttp secretaire = connecte(SECRETAIRE_A);
        annulerPaiement(secretaire, p).andExpect(status().isForbidden());
        assertThat(compter("select count(*) from paiement_patient where type = 'ANNULATION'")).isZero();
        assertThat(sql("select statut from recu")).isEqualTo("EMIS");
    }

    @Test
    void paiement_inconnu_404_et_sans_session_401() throws Exception {
        annulerPaiement(kine, UUID.randomUUID()).andExpect(status().isNotFound());
        ClientHttp anonyme = client();
        anonyme.get(RECUS + "/" + UUID.randomUUID()).andExpect(status().isUnauthorized());
        annulerPaiement(anonyme, UUID.randomUUID()).andExpect(status().isUnauthorized());
    }

    @Test
    void l_audit_cancel_paiement_porte_le_patient_et_l_identifiant_du_paiement_annule_sans_nom() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        UUID p = paiement(payer(kine, enc, 15_000, "ESPECES"));
        String annulation = lire(annulerPaiement(kine, p).andExpect(status().isOk()), "$.paiement.id");
        Map<String, Object> ligne = proprietaire().queryForMap("select * from audit_log where action = 'CANCEL_PAIEMENT' and cabinet_id = ?", cabinetA.id());
        assertThat(ligne.get("ressource_type")).isEqualTo("PAIEMENT");
        assertThat(ligne.get("ressource_id")).isEqualTo(UUID.fromString(annulation));
        assertThat(ligne.get("patient_id")).isEqualTo(proprietaire().queryForObject("select patient_id from encaissement where id = ?", UUID.class, enc));
        assertThat(String.valueOf(ligne.get("details"))).contains(p.toString()).contains("ESPECES").doesNotContain("Fictif").doesNotContain("Amel");
    }

    @Test
    void l_annulation_incremente_la_version_de_la_creance_et_une_soumission_de_paiement_perimee_est_refusee() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        UUID p = paiement(payer(kine, enc, 5_000, "ESPECES"));
        long version = versionEncaissement(enc);
        annulerPaiement(kine, p).andExpect(status().isOk());
        assertThat(versionEncaissement(enc)).isGreaterThan(version);
        payer(kine, enc, 5_000, "ESPECES", version).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));
    }
}
