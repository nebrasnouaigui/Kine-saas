package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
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
import tn.kine.utilisateur.domain.Permission;
import tn.kine.utilisateur.domain.Role;

/**
 * S6b T5 (critère S6b-4, ADR-029 points 6 et 7) : annuler une facture CNAM par un AVOIR (montants opposés, propre numéro dans la suite de l'origine, origine
 * ANNULEE), libérer ses séances et régénérer avec un NOUVEAU numéro. Données fictives ; horloge fixée (2026-12-07 à Tunis).
 */
class FacturePecAvoirApiTest extends FacturePecTestBase {

    private ClientHttp kine;

    @BeforeEach
    void connecterKine() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kine = connecte(KINE_A);
    }

    @Test
    void s6b4_avoir_montants_opposes_propre_numero_origine_annulee_motif_auteur_et_date() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 10, 10);
        UUID facture = facturePecGeneree(kine, d.pec());
        fixer(Instant.parse("2026-12-08T10:00:00Z"));
        avoirPec(kine, facture, "ERREUR_MONTANT").andExpect(status().isCreated())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.type").value("AVOIR"))
                .andExpect(jsonPath("$.statut").value("EMISE"))
                .andExpect(jsonPath("$.essai").value(true))
                .andExpect(jsonPath("$.numero").value(2))
                .andExpect(jsonPath("$.numeroAffiche").value("E-0002/2026"))
                .andExpect(jsonPath("$.dateEmission").value("2026-12-08"))
                .andExpect(jsonPath("$.totalTtcMillimes").value(-115_000))
                .andExpect(jsonPath("$.totalHtMillimes").value(-107_477))
                .andExpect(jsonPath("$.totalTvaMillimes").value(-7_523))
                .andExpect(jsonPath("$.tauxTvaBp").value(700))
                .andExpect(jsonPath("$.motifAvoir").value("ERREUR_MONTANT"))
                .andExpect(jsonPath("$.factureOrigineId").value(facture.toString()))
                .andExpect(jsonPath("$.factureOrigineNumeroAffiche").value("E-0001/2026"))
                .andExpect(jsonPath("$.pecId").value(d.pec().toString()))
                .andExpect(jsonPath("$.pecCode").value("13/2026/0001"))
                .andExpect(jsonPath("$.nbSeances").value(10))
                .andExpect(jsonPath("$.clientNom").value("Amel Fictif"))
                .andExpect(jsonPath("$.lignes.length()").value(0));
        assertThat(sql("select statut from facture where id = ?", facture)).isEqualTo("ANNULEE");
        assertThat(compter("select numero from facture where id = ?", facture)).as("le numéro de l'origine est conservé").isEqualTo(1);
        assertThat(proprietaire().queryForObject("select cree_par from facture where type = 'AVOIR'", UUID.class)).isEqualTo(kineA.id());
        assertThat(sql("select to_char(date_emission, 'YYYY-MM-DD') from facture where type = 'AVOIR'")).isEqualTo("2026-12-08");
        assertThat(compter("select dernier_numero from compteur_numerotation")).isEqualTo(2);
        assertThat(sql("select pec_id::text from facture where type = 'AVOIR'")).isEqualTo(d.pec().toString());
        assertThat(sql("select coalesce(encaissement_id::text, 'null') from facture where type = 'AVOIR'")).isEqualTo("null");
        assertContinuite(cabinetA.id(), true, 2026);
    }

    @Test
    void suite_avoir_a_confirmer_l_avoir_partage_la_suite_de_sa_facture_essai_ou_reelle() throws Exception {
        leverModeEssai(cabinetA.id());
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID facture = facturePecGeneree(kine, d.pec());
        avoirPec(kine, facture, "AUTRE").andExpect(status().isCreated()).andExpect(jsonPath("$.essai").value(false)).andExpect(jsonPath("$.numeroAffiche").value("0002/2026"));
        assertThat(compter("select count(*) from compteur_numerotation where type = 'FACTURE' and dernier_numero = 2")).isEqualTo(1);
        assertThat(compter("select count(*) from compteur_numerotation where type = 'FACTURE_ESSAI'")).isZero();
    }

    @Test
    void les_lignes_sont_liberees_la_pec_et_les_seances_redeviennent_libres_et_la_nouvelle_facture_a_un_nouveau_numero() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 5, 3);
        UUID premiere = facturePecGeneree(kine, d.pec());
        avoirPec(kine, premiere, "ERREUR_MONTANT").andExpect(status().isCreated());
        assertThat(compter("select count(*) from facture_seance where liberee")).isEqualTo(3);
        assertThat(compter("select count(*) from facture_seance where not liberee")).isZero();
        // la séance faite entre-temps entre dans la nouvelle facture, avec un NOUVEAU numéro
        statut(kine, d.rdvs().get(3), "EFFECTUE", false).andExpect(status().isOk());
        genererDepuisApercu(kine, d.pec()).andExpect(status().isCreated()).andExpect(jsonPath("$.numero").value(3)).andExpect(jsonPath("$.numeroAffiche").value("E-0003/2026"))
                .andExpect(jsonPath("$.nbSeances").value(4)).andExpect(jsonPath("$.totalTtcMillimes").value(46_000)).andExpect(jsonPath("$.type").value("FACTURE"));
        assertThat(compter("select count(*) from facture_seance where not liberee")).isEqualTo(4);
        assertThat(compter("select count(*) from facture_seance")).isEqualTo(7);
        assertThat(compter("select count(*) from facture where type = 'FACTURE' and statut = 'EMISE'")).isEqualTo(1);
        assertContinuite(cabinetA.id(), true, 2026);
        assertThat(ecartsDeCoherence()).isEmpty();
    }

    @Test
    void apres_l_avoir_les_gardes_sont_levees_sortie_d_effectue_detachement_et_reouverture() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID facture = facturePecGeneree(kine, d.pec());
        rouvrir(kine, d.pec()).andExpect(status().isConflict());
        avoirPec(kine, facture, "AUTRE").andExpect(status().isCreated());
        statut(kine, d.rdvs().get(0), "ABSENT", false).andExpect(status().isOk());
        rattacherRdv(kine, d.rdvs().get(1), null, false).andExpect(status().isOk());
        rouvrir(kine, d.pec()).andExpect(status().isOk());
    }

    @Test
    void deuxieme_avoir_ou_avoir_d_un_avoir_409_facture_deja_annulee_rien_n_est_ecrit() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID facture = facturePecGeneree(kine, d.pec());
        UUID avoir = UUID.fromString(lire(avoirPec(kine, facture, "AUTRE").andExpect(status().isCreated()), "$.id"));
        avoirPec(kine, facture, "AUTRE").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("FACTURE_DEJA_ANNULEE"));
        avoirPec(kine, avoir, "AUTRE").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("FACTURE_DEJA_ANNULEE"));
        assertThat(compter("select count(*) from facture where type = 'AVOIR'")).isEqualTo(1);
        assertThat(compter("select dernier_numero from compteur_numerotation")).isEqualTo(2);
    }

    @Test
    void une_pec_deposee_ou_remboursee_409_pec_verrouillee_rien_n_est_ecrit() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID facture = facturePecGeneree(kine, d.pec());
        proprietaire().update("update prise_en_charge set statut_cycle = 'DEPOSEE' where id = ?", d.pec());
        avoirPec(kine, facture, "AUTRE").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PEC_VERROUILLEE"));
        proprietaire().update("update prise_en_charge set statut_cycle = 'REMBOURSEE' where id = ?", d.pec());
        avoirPec(kine, facture, "AUTRE").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PEC_VERROUILLEE"));
        assertThat(compter("select count(*) from facture where type = 'AVOIR'")).isZero();
        assertThat(sql("select statut from facture where id = ?", facture)).isEqualTo("EMISE");
        assertThat(compter("select count(*) from facture_seance where liberee")).isZero();
        assertThat(compter("select dernier_numero from compteur_numerotation")).isEqualTo(1);
    }

    @Test
    void le_motif_est_une_liste_fermee_400_sinon_et_rien_n_est_ecrit() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID facture = facturePecGeneree(kine, d.pec());
        kine.post(FACTURES_PEC + "/" + facture + "/avoir", Map.of("motif", "TEXTE LIBRE")).andExpect(status().isBadRequest());
        kine.post(FACTURES_PEC + "/" + facture + "/avoir", Map.of()).andExpect(status().isBadRequest());
        assertThat(compter("select count(*) from facture where type = 'AVOIR'")).isZero();
    }

    @Test
    void les_corps_non_prevus_ne_changent_rien_un_champ_statut_ou_total_envoye_est_ignore() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID facture = facturePecGeneree(kine, d.pec());
        Map<String, Object> corps = new java.util.LinkedHashMap<>();
        corps.put("motif", "AUTRE");
        corps.put("totalTtcMillimes", 1);
        corps.put("statut", "EMISE");
        kine.post(FACTURES_PEC + "/" + facture + "/avoir", corps).andExpect(status().isCreated()).andExpect(jsonPath("$.totalTtcMillimes").value(-34_500));
    }

    @Test
    void la_secretaire_est_refusee_403_et_sans_session_403_csrf_et_un_kine_sans_facture_pec_gerer_ou_sans_annuler_aussi() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID facture = facturePecGeneree(kine, d.pec());
        avoirPec(connecte(SECRETAIRE_A), facture, "AUTRE").andExpect(status().isForbidden());
        avoirPec(client(), facture, "AUTRE").andExpect(status().isForbidden()); // écriture anonyme sans jeton CSRF (D-67)
        avecPermissionRetiree(Role.KINE, Permission.FACTURE_PEC_GERER, () -> avoirPec(connecte(KINE_A), facture, "AUTRE").andExpect(status().isForbidden()));
        avecPermissionRetiree(Role.KINE, Permission.ENCAISSEMENT_ANNULER, () -> avoirPec(connecte(KINE_A), facture, "AUTRE").andExpect(status().isForbidden()));
        // la secrétaire avec FACTURE_PEC_GERER seule n'a pas ENCAISSEMENT_ANNULER : il faut les DEUX permissions
        avecPermissionAjoutee(Role.SECRETAIRE, Permission.FACTURE_PEC_GERER, () -> avoirPec(connecte(SECRETAIRE_A), facture, "AUTRE").andExpect(status().isForbidden()));
        assertThat(compter("select count(*) from facture where type = 'AVOIR'")).isZero();
        assertThat(compterAudit(cabinetA.id(), "CREATE_AVOIR")).isZero();
        avoirPec(kine, facture, "AUTRE").andExpect(status().isCreated());
    }

    @Test
    void l_audit_porte_le_patient_et_aucun_nom() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID facture = facturePecGeneree(kine, d.pec());
        UUID avoir = UUID.fromString(lire(avoirPec(kine, facture, "ERREUR_PATIENT").andExpect(status().isCreated()), "$.id"));
        Map<String, Object> ligne = proprietaire().queryForMap("select ressource_type, ressource_id, patient_id, details::text as details from audit_log"
                + " where action = 'CREATE_AVOIR' and cabinet_id = ?", cabinetA.id());
        assertThat(ligne.get("ressource_type")).isEqualTo("FACTURE");
        assertThat(ligne.get("ressource_id")).isEqualTo(avoir);
        assertThat(ligne.get("patient_id")).isEqualTo(d.patient());
        String details = String.valueOf(ligne.get("details"));
        assertThat(details).contains("ERREUR_PATIENT").contains(facture.toString()).contains("E-0002/2026").doesNotContain("Fictif").doesNotContain("Amel");
    }

    @Test
    void la_lecture_d_un_avoir_donne_les_montants_negatifs_aucune_ligne_et_le_numero_de_l_origine() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID facture = facturePecGeneree(kine, d.pec());
        UUID avoir = UUID.fromString(lire(avoirPec(kine, facture, "AUTRE").andExpect(status().isCreated()), "$.id"));
        lireFacturePec(kine, avoir).andExpect(status().isOk()).andExpect(jsonPath("$.type").value("AVOIR")).andExpect(jsonPath("$.lignes.length()").value(0))
                .andExpect(jsonPath("$.totalTtcMillimes").value(-34_500)).andExpect(jsonPath("$.factureOrigineNumeroAffiche").value("E-0001/2026"));
        lireFacturePec(kine, facture).andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("ANNULEE")).andExpect(jsonPath("$.lignes.length()").value(3))
                .andExpect(jsonPath("$.numeroAffiche").value("E-0001/2026"));
    }

    @Test
    void la_facture_ou_l_avoir_de_l_autre_cabinet_donne_404_identique_a_un_inconnu_sans_ecriture() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID facture = facturePecGeneree(kine, d.pec());
        ClientHttp kineB = connecte(KINE_B);
        String modele = sansIdentifiants(texte(avoirPec(kineB, UUID.randomUUID(), "AUTRE").andExpect(status().isNotFound())));
        assertThat(sansIdentifiants(texte(avoirPec(kineB, facture, "AUTRE").andExpect(status().isNotFound())))).isEqualTo(modele);
        assertThat(compter("select count(*) from facture where type = 'AVOIR'")).isZero();
        assertThat(sql("select statut from facture where id = ?", facture)).isEqualTo("EMISE");
        assertThat(compterAudit(cabinetB.id(), "CREATE_AVOIR")).isZero();
    }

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
    void deux_avoirs_simultanes_sur_la_meme_facture_un_201_un_409_un_seul_avoir() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID facture = facturePecGeneree(kine, d.pec());
        ClientHttp autre = connecte(KINE_A);
        CountDownLatch depart = new CountDownLatch(1);
        List<CompletableFuture<ResultActions>> envois = new ArrayList<>();
        for (ClientHttp c : List.of(kine, autre)) {
            envois.add(asynchrone(() -> {
                depart.await();
                return avoirPec(c, facture, "AUTRE");
            }));
        }
        depart.countDown();
        assertThat(codes(envois)).containsExactlyInAnyOrder(201, 409);
        assertThat(compter("select count(*) from facture where type = 'AVOIR'")).isEqualTo(1);
        assertContinuite(cabinetA.id(), true, 2026);
    }

    @Test
    void vingt_threads_melant_generations_avoirs_et_factures_de_seance_donnent_une_suite_continue_1_a_20() throws Exception {
        List<Dossier> dossiers = new ArrayList<>();
        for (int i = 0; i < 13; i++) {
            dossiers.add(dossier(kine, "Patient" + i, 10, true, 3, 3, LocalDate.parse("2027-01-04").plusWeeks(i).toString()));
        }
        List<UUID> encaissements = new ArrayList<>();
        for (int i = 0; i < 2; i++) encaissements.add(encaissementHorsCnam(kine, "Seance" + i, "2027-09-0" + (1 + i), "09:00", 11_500));
        List<ClientHttp> clients = new ArrayList<>();
        for (int i = 0; i < 10; i++) clients.add(connecte(KINE_A));

        // phase 1 : 10 générations simultanées (numéros 1 à 10)
        CountDownLatch depart1 = new CountDownLatch(1);
        List<CompletableFuture<ResultActions>> phase1 = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            ClientHttp c = clients.get(i);
            UUID pec = dossiers.get(i).pec();
            phase1.add(asynchrone(() -> {
                depart1.await();
                return generer(c, pec, 3, 34_500L);
            }));
        }
        depart1.countDown();
        assertThat(codes(phase1)).containsOnly(201);
        List<String> factures = proprietaire().queryForList("select id::text from facture where type = 'FACTURE' order by numero", String.class);
        assertThat(factures).hasSize(10);

        // phase 2 : 5 avoirs, 3 nouvelles générations (autres PEC) et 2 factures de séance simultanés (numéros 11 à 20)
        CountDownLatch depart2 = new CountDownLatch(1);
        List<CompletableFuture<ResultActions>> phase2 = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            ClientHttp c = clients.get(i);
            UUID facture = UUID.fromString(factures.get(i));
            phase2.add(asynchrone(() -> {
                depart2.await();
                return avoirPec(c, facture, "ERREUR_MONTANT");
            }));
        }
        for (int i = 0; i < 3; i++) {
            ClientHttp c = clients.get(5 + i);
            UUID pec = dossiers.get(10 + i).pec();
            phase2.add(asynchrone(() -> {
                depart2.await();
                return generer(c, pec, 3, 34_500L);
            }));
        }
        for (int i = 0; i < 2; i++) {
            ClientHttp c = clients.get(8 + i);
            UUID enc = encaissements.get(i);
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
        assertThat(compter("select count(*) from facture_seance where liberee")).isEqualTo(15);
        assertThat(compter("select count(*) from facture_seance where not liberee")).isEqualTo(24); // (5 factures restantes + 3 nouvelles) x 3 lignes
        assertThat(ecartsDeCoherence()).isEmpty();
    }

    @Test
    void un_avoir_et_une_regeneration_simultanes_sur_la_meme_pec_aboutissent_a_un_etat_coherent_sans_trou() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID facture = facturePecGeneree(kine, d.pec());
        ClientHttp autre = connecte(KINE_A);
        CountDownLatch depart = new CountDownLatch(1);
        List<CompletableFuture<ResultActions>> envois = new ArrayList<>();
        envois.add(asynchrone(() -> {
            depart.await();
            return avoirPec(kine, facture, "AUTRE");
        }));
        envois.add(asynchrone(() -> {
            depart.await();
            return generer(autre, d.pec(), 3, 34_500L);
        }));
        depart.countDown();
        List<Integer> codes = codes(envois);
        assertThat(codes.get(0)).isEqualTo(201);
        assertThat(codes.get(1)).isIn(200, 201); // 200 : la génération a lu la facture avant l'avoir ; 201 : la régénération après l'avoir
        assertThat(compter("select count(*) from facture where type = 'FACTURE' and statut = 'EMISE'")).isLessThanOrEqualTo(1);
        assertThat(compter("select count(*) from facture_seance where not liberee")).isIn(0, 3);
        assertContinuite(cabinetA.id(), true, 2026);
        assertThat(ecartsDeCoherence()).isEmpty();
    }
}
