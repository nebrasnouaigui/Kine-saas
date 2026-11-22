package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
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
 * S6a T3 : annulation d'une facture par un AVOIR (ADR-028 point 3). Montants opposés, propre numéro dans la MÊME suite, origine ANNULEE avec numéro
 * conservé, motif en liste fermée, un seul avoir par facture, nouvelle facture avec un NOUVEAU numéro, continuité sous concurrence. Données fictives.
 */
class FactureAvoirApiTest extends FacturationTestBase {

    private ClientHttp kine;

    @BeforeEach
    void connecterKine() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kine = connecte(KINE_A);
    }

    private String factureEmise(UUID enc) throws Exception {
        return lire(emettreFacture(kine, enc).andExpect(status().isCreated()), "$.id");
    }

    @Test
    void l_avoir_reprend_les_montants_en_negatif_a_son_propre_numero_dans_la_meme_suite_et_annule_l_origine() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        String facture = factureEmise(enc);
        fixer(Instant.parse("2026-12-08T11:00:00Z"));

        avoir(kine, UUID.fromString(facture), "ERREUR_MONTANT").andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("AVOIR"))
                .andExpect(jsonPath("$.essai").value(true))
                .andExpect(jsonPath("$.numero").value(2))
                .andExpect(jsonPath("$.numeroAffiche").value("E-0002/2026"))
                .andExpect(jsonPath("$.statut").value("EMISE"))
                .andExpect(jsonPath("$.totalTtcMillimes").value(-26_500))
                .andExpect(jsonPath("$.totalHtMillimes").value(-24_766))
                .andExpect(jsonPath("$.totalTvaMillimes").value(-1_734))
                .andExpect(jsonPath("$.tauxTvaBp").value(700))
                .andExpect(jsonPath("$.factureOrigineId").value(facture))
                .andExpect(jsonPath("$.motifAvoir").value("ERREUR_MONTANT"))
                .andExpect(jsonPath("$.dateEmission").value("2026-12-08"))
                .andExpect(jsonPath("$.datePrestation").value("2026-12-07"))
                .andExpect(jsonPath("$.clientNom").value("Sami Fictif"));

        Map<String, Object> origine = proprietaire().queryForMap("select statut, numero, essai, annee, total_ttc_millimes from facture where id = ?", UUID.fromString(facture));
        assertThat(origine.get("statut")).isEqualTo("ANNULEE");
        assertThat(origine.get("numero")).as("le numéro de la facture annulée reste utilisé").isEqualTo(1);
        assertThat(origine.get("total_ttc_millimes")).isEqualTo(26_500L);
        Map<String, Object> avoirLigne = proprietaire().queryForMap("select cree_par, motif_avoir, date_emission::text as date_emission from facture where type = 'AVOIR'");
        assertThat(avoirLigne.get("cree_par")).as("auteur").isEqualTo(kineA.id());
        assertThat(avoirLigne.get("motif_avoir")).isEqualTo("ERREUR_MONTANT");
        assertContinuite(cabinetA.id(), true, 2026);
        kine.get(FACTURES + "/" + facture).andExpect(jsonPath("$.statut").value("ANNULEE"));
    }

    @Test
    void l_avoir_reprend_la_tva_de_la_facture_sans_recalcul_meme_si_le_taux_du_cabinet_a_change_entre_temps() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        String facture = factureEmise(enc); // émise à 7 % : HT 24 766, TVA 1 734
        kine.patch(PARAMETRES, Map.of("tauxTvaBp", 0)).andExpect(status().isOk());

        avoir(kine, UUID.fromString(facture), "ERREUR_MONTANT").andExpect(status().isCreated())
                .andExpect(jsonPath("$.tauxTvaBp").value(700))
                .andExpect(jsonPath("$.totalTtcMillimes").value(-26_500))
                .andExpect(jsonPath("$.totalHtMillimes").value(-24_766))
                .andExpect(jsonPath("$.totalTvaMillimes").value(-1_734));
        assertThat(proprietaire().queryForList("select total_tva_millimes from facture where type = 'AVOIR'", Long.class)).containsExactly(-1_734L);
        assertThat(proprietaire().queryForList("select taux_tva_bp from facture where type = 'AVOIR'", Integer.class)).containsExactly(700);
    }

    @Test
    void chaque_ecriture_sous_le_verrou_de_l_encaissement_incremente_sa_version_double_soumission_detectable() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        kine.get(ENC + "/" + enc).andExpect(jsonPath("$.version").value(0));
        String facture = factureEmise(enc);
        kine.get(ENC + "/" + enc).andExpect(jsonPath("$.version").value(1));
        emettreFacture(kine, enc).andExpect(status().isOk()); // simple relecture : aucune écriture, pas d'incrément
        kine.get(ENC + "/" + enc).andExpect(jsonPath("$.version").value(1));
        avoir(kine, UUID.fromString(facture), "AUTRE").andExpect(status().isCreated());
        kine.get(ENC + "/" + enc).andExpect(jsonPath("$.version").value(2));
    }

    @Test
    void l_avoir_n_annule_pas_les_paiements_et_la_facture_annulee_reste_visible_sur_l_encaissement() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        String facture = factureEmise(enc);
        avoir(kine, UUID.fromString(facture), "ERREUR_PATIENT").andExpect(status().isCreated());
        kine.get(ENC + "/" + enc).andExpect(status().isOk()).andExpect(jsonPath("$.facture.id").value(facture)).andExpect(jsonPath("$.facture.statut").value("ANNULEE"))
                .andExpect(jsonPath("$.statut").value("OUVERTE")).andExpect(jsonPath("$.soldeMillimes").value(26_500));
    }

    @Test
    void avoir_en_suite_reelle_quand_la_facture_est_reelle() throws Exception {
        leverModeEssai(cabinetA.id());
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        String facture = factureEmise(enc);
        avoir(kine, UUID.fromString(facture), "AUTRE").andExpect(status().isCreated()).andExpect(jsonPath("$.essai").value(false))
                .andExpect(jsonPath("$.numeroAffiche").value("0002/2026"));
        assertThat(compter("select count(*) from compteur_numerotation where type = 'FACTURE_ESSAI'")).isZero();
        assertContinuite(cabinetA.id(), false, 2026);
    }

    @Test
    void l_avoir_d_une_facture_d_essai_reste_dans_la_suite_d_essai_meme_si_le_mode_est_leve_entre_temps() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        String facture = factureEmise(enc);
        leverModeEssai(cabinetA.id());
        avoir(kine, UUID.fromString(facture), "AUTRE").andExpect(status().isCreated()).andExpect(jsonPath("$.essai").value(true))
                .andExpect(jsonPath("$.numeroAffiche").value("E-0002/2026"));
        assertThat(compter("select count(*) from compteur_numerotation where type = 'FACTURE'")).as("aucune suite réelle ouverte").isZero();
    }

    @Test
    void un_deuxieme_avoir_ou_l_avoir_d_un_avoir_409_facture_deja_annulee_et_aucun_numero_consomme() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        String facture = factureEmise(enc);
        String avoir = lire(avoir(kine, UUID.fromString(facture), "ERREUR_MONTANT").andExpect(status().isCreated()), "$.id");

        avoir(kine, UUID.fromString(facture), "AUTRE").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("FACTURE_DEJA_ANNULEE"));
        avoir(kine, UUID.fromString(avoir), "AUTRE").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("FACTURE_DEJA_ANNULEE"));
        assertThat(compter("select count(*) from facture where type = 'AVOIR'")).isEqualTo(1);
        assertThat(proprietaire().queryForObject("select dernier_numero from compteur_numerotation where type = 'FACTURE_ESSAI'", Integer.class)).isEqualTo(2);
    }

    @Test
    void une_nouvelle_facture_apres_l_avoir_recoit_un_nouveau_numero_suite_avoir_a_confirmer() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        String premiere = factureEmise(enc);
        avoir(kine, UUID.fromString(premiere), "ERREUR_MONTANT").andExpect(status().isCreated());
        // QO-29 point 2 : l'avoir partage la suite des factures (hypothèse à confirmer par écrit) : la nouvelle facture est le numéro 3
        emettreFacture(kine, enc).andExpect(status().isCreated()).andExpect(jsonPath("$.numeroAffiche").value("E-0003/2026"))
                .andExpect(jsonPath("$.statut").value("EMISE")).andExpect(jsonPath("$.id").value(org.hamcrest.Matchers.not(premiere)));
        kine.get(ENC + "/" + enc).andExpect(jsonPath("$.facture.numeroAffiche").value("E-0003/2026"));
        assertContinuite(cabinetA.id(), true, 2026);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ERREUR_MONTANT", "ERREUR_PATIENT", "SEANCE_NON_REALISEE", "REGULARISATION_CNAM", "AUTRE"})
    void les_cinq_motifs_de_la_liste_fermee_sont_acceptes(String motif) throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        avoir(kine, UUID.fromString(factureEmise(enc)), motif).andExpect(status().isCreated()).andExpect(jsonPath("$.motifAvoir").value(motif));
    }

    @Test
    void un_motif_libre_rejete_n_est_jamais_journalise() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        UUID facture = UUID.fromString(factureEmise(enc));
        String rejete = "Motif-Libre-Rejete-Zq9";
        List<String> logs = capturerLogs(() -> avoir(kine, facture, rejete).andExpect(status().isBadRequest()));
        assertThat(logs).isNotEmpty();
        for (String ligne : logs) assertThat(ligne).doesNotContain(rejete);
    }

    @Test
    void un_motif_hors_liste_ou_absent_ou_un_texte_libre_400_et_rien_n_est_ecrit() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        String facture = factureEmise(enc);
        avoir(kine, UUID.fromString(facture), "Le patient est mécontent").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("motif")).andExpect(jsonPath("$.errors[0].code").value("INVALID_FORMAT"));
        kine.post(FACTURES + "/" + facture + "/avoir", Map.of()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("motif")).andExpect(jsonPath("$.errors[0].code").value("REQUIRED"));
        assertThat(compter("select count(*) from facture where type = 'AVOIR'")).isZero();
        assertThat(sql("select statut from facture where id = ?", UUID.fromString(facture))).isEqualTo("EMISE");
    }

    @Test
    void avoir_sur_une_facture_inconnue_404() throws Exception {
        avoir(kine, UUID.randomUUID(), "AUTRE").andExpect(status().isNotFound());
    }

    @Test
    void l_avoir_est_audite_avec_le_patient_le_motif_et_sans_nom() throws Exception {
        UUID patient = patient(kine, "Sami");
        UUID enc = encaissementOuvert(kine, seanceEffectuee(kine, patient, "2026-12-07", "09:00"), 26_500L);
        String facture = factureEmise(enc);
        String avoir = lire(avoir(kine, UUID.fromString(facture), "ERREUR_MONTANT").andExpect(status().isCreated()), "$.id");
        Map<String, Object> ligne = proprietaire().queryForMap("select ressource_type, ressource_id, patient_id, details::text as details from audit_log"
                + " where cabinet_id = ? and action = 'CREATE_AVOIR'", cabinetA.id());
        assertThat(ligne.get("ressource_type")).isEqualTo("FACTURE");
        assertThat(ligne.get("ressource_id")).isEqualTo(UUID.fromString(avoir));
        assertThat(ligne.get("patient_id")).isEqualTo(patient);
        assertThat((String) ligne.get("details")).contains("ERREUR_MONTANT").contains(facture).doesNotContain("Sami").doesNotContain("Fictif");
    }

    // concurrence

    private static <T> CompletableFuture<T> asynchrone(java.util.concurrent.Callable<T> tache) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return tache.call();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private List<Integer> codes(List<CompletableFuture<ResultActions>> envois) throws Exception {
        List<Integer> codes = new ArrayList<>();
        for (CompletableFuture<ResultActions> f : envois) codes.add(f.get(120, TimeUnit.SECONDS).andReturn().getResponse().getStatus());
        return codes;
    }

    @Test
    void vingt_threads_melant_factures_et_avoirs_donnent_une_suite_continue_1_a_20() throws Exception {
        List<UUID> encaissements = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            encaissements.add(encaissementHorsCnam(kine, "Patient" + i, "2026-12-" + String.format("%02d", 7 + (i / 5) * 2), String.format("%02d:00", 8 + (i % 5)), 11_500));
        }
        List<ClientHttp> clients = new ArrayList<>();
        for (int i = 0; i < 10; i++) clients.add(connecte(KINE_A));

        // phase 1 : 10 émissions simultanées (numéros 1 à 10)
        CountDownLatch depart1 = new CountDownLatch(1);
        List<CompletableFuture<ResultActions>> phase1 = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            ClientHttp c = clients.get(i);
            UUID enc = encaissements.get(i);
            phase1.add(asynchrone(() -> {
                depart1.await();
                return emettreFacture(c, enc);
            }));
        }
        depart1.countDown();
        assertThat(codes(phase1)).containsOnly(201);
        List<String> factures = proprietaire().queryForList("select id::text from facture where type = 'FACTURE' order by numero", String.class);
        assertThat(factures).hasSize(10);

        // phase 2 : 5 avoirs ET 5 nouvelles factures simultanés (numéros 11 à 20)
        CountDownLatch depart2 = new CountDownLatch(1);
        List<CompletableFuture<ResultActions>> phase2 = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            ClientHttp c = clients.get(i);
            UUID facture = UUID.fromString(factures.get(i));
            phase2.add(asynchrone(() -> {
                depart2.await();
                return avoir(c, facture, "ERREUR_MONTANT");
            }));
        }
        for (int i = 0; i < 5; i++) {
            ClientHttp c = clients.get(5 + i);
            UUID enc = encaissements.get(10 + i);
            phase2.add(asynchrone(() -> {
                depart2.await();
                return emettreFacture(c, enc);
            }));
        }
        depart2.countDown();
        assertThat(codes(phase2)).containsOnly(201);

        assertThat(compter("select count(*) from facture")).isEqualTo(20);
        assertContinuite(cabinetA.id(), true, 2026);
        assertThat(proprietaire().queryForObject("select dernier_numero from compteur_numerotation where type = 'FACTURE_ESSAI'", Integer.class)).isEqualTo(20);
        assertThat(compter("select count(*) from facture where type = 'FACTURE' and statut = 'ANNULEE'")).isEqualTo(5);
    }

    @Test
    void deux_emissions_simultanees_sur_le_meme_encaissement_une_facture_un_201_un_200_un_seul_numero() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        ClientHttp autre = connecte(KINE_A);
        CountDownLatch depart = new CountDownLatch(1);
        List<CompletableFuture<ResultActions>> envois = new ArrayList<>();
        for (ClientHttp c : List.of(kine, autre)) {
            envois.add(asynchrone(() -> {
                depart.await();
                return emettreFacture(c, enc);
            }));
        }
        depart.countDown();
        assertThat(codes(envois)).containsExactlyInAnyOrder(200, 201);
        assertThat(compter("select count(*) from facture")).isEqualTo(1);
        assertContinuite(cabinetA.id(), true, 2026);
    }

    @Test
    void deux_avoirs_simultanes_sur_la_meme_facture_un_201_un_409_un_seul_avoir() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        UUID facture = UUID.fromString(factureEmise(enc));
        ClientHttp autre = connecte(KINE_A);
        CountDownLatch depart = new CountDownLatch(1);
        List<CompletableFuture<ResultActions>> envois = new ArrayList<>();
        for (ClientHttp c : List.of(kine, autre)) {
            envois.add(asynchrone(() -> {
                depart.await();
                return avoir(c, facture, "AUTRE");
            }));
        }
        depart.countDown();
        assertThat(codes(envois)).containsExactlyInAnyOrder(201, 409);
        assertThat(compter("select count(*) from facture where type = 'AVOIR'")).isEqualTo(1);
        assertContinuite(cabinetA.id(), true, 2026);
    }

    @Test
    void les_corps_non_prevus_ne_changent_rien_un_champ_statut_envoye_est_ignore() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        String facture = factureEmise(enc);
        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("motif", "AUTRE");
        corps.put("totalTtcMillimes", 1);
        corps.put("statut", "EMISE");
        kine.post(FACTURES + "/" + facture + "/avoir", corps).andExpect(status().isCreated()).andExpect(jsonPath("$.totalTtcMillimes").value(-26_500));
    }
}
