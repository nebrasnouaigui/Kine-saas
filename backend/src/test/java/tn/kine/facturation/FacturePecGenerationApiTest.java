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
import tn.kine.utilisateur.domain.Permission;
import tn.kine.utilisateur.domain.Role;

/**
 * S6b T3 (critères S6b-1, 2, 8, 9, 11, 12 ; ADR-029 points 2, 5, 9) : générer la facture CNAM d'une PEC, idempotente, numérotée dans la suite unique du cabinet,
 * en MODE ESSAI tant que le comptable n'a pas confirmé. Données fictives ; horloge fixée (2026-12-07 à 11:00 à Tunis).
 */
class FacturePecGenerationApiTest extends FacturePecTestBase {

    private ClientHttp kine;

    @BeforeEach
    void connecterKine() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kine = connecte(KINE_A);
    }

    private int numeroDeLaFacture(UUID facture) {
        Integer n = proprietaire().queryForObject("select numero from facture where id = ?", Integer.class, facture);
        return n == null ? 0 : n;
    }

    @Test
    void s6b1_generation_numero_et_montants_en_mode_essai() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 10, 10);
        genererDepuisApercu(kine, d.pec()).andExpect(status().isCreated())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.type").value("FACTURE"))
                .andExpect(jsonPath("$.statut").value("EMISE"))
                .andExpect(jsonPath("$.essai").value(true))
                .andExpect(jsonPath("$.annee").value(2026))
                .andExpect(jsonPath("$.numero").value(1))
                .andExpect(jsonPath("$.numeroAffiche").value("E-0001/2026"))
                .andExpect(jsonPath("$.dateEmission").value("2026-12-07"))
                .andExpect(jsonPath("$.pecId").value(d.pec().toString()))
                .andExpect(jsonPath("$.pecCode").value("13/2026/0001"))
                .andExpect(jsonPath("$.patientId").value(d.patient().toString()))
                .andExpect(jsonPath("$.clientNom").value("Amel Fictif"))
                .andExpect(jsonPath("$.praticienNom").value("A Kine"))
                .andExpect(jsonPath("$.base").value("PART_CNAM"))
                .andExpect(jsonPath("$.nbSeances").value(10))
                .andExpect(jsonPath("$.datePremiereSeance").value("2026-12-07"))
                .andExpect(jsonPath("$.dateDerniereSeance").value("2026-12-28"))
                .andExpect(jsonPath("$.tauxTvaBp").value(700))
                .andExpect(jsonPath("$.totalTtcMillimes").value(115_000))
                .andExpect(jsonPath("$.totalHtMillimes").value(107_477))
                .andExpect(jsonPath("$.totalTvaMillimes").value(7_523))
                .andExpect(jsonPath("$.lignes.length()").value(10))
                .andExpect(jsonPath("$.lignes[0].rendezVousId").value(d.rdvs().get(0).toString()))
                .andExpect(jsonPath("$.lignes[0].dateSeance").value("2026-12-07"))
                .andExpect(jsonPath("$.lignes[0].montantTtcMillimes").value(11_500))
                .andExpect(jsonPath("$.lignes[9].dateSeance").value("2026-12-28"))
                .andExpect(jsonPath("$.emetteurNom").isNotEmpty())
                .andExpect(jsonPath("$.factureOrigineId").isEmpty())
                .andExpect(jsonPath("$.motifAvoir").isEmpty());
        assertThat(compter("select count(*) from facture where pec_id is not null")).isEqualTo(1);
        assertThat(compter("select count(*) from facture_seance where not liberee")).isEqualTo(10);
        assertThat(proprietaire().queryForObject("select sum(montant_ttc_millimes) from facture_seance", Long.class)).isEqualTo(115_000L);
        assertThat(proprietaire().queryForObject("select praticien_id from facture", UUID.class)).isEqualTo(kineA.id());
        assertThat(proprietaire().queryForObject("select base from facture", String.class)).isEqualTo("PART_CNAM");
        assertThat(ecartsDeCoherence()).isEmpty();
        assertContinuite(cabinetA.id(), true, 2026);
    }

    @Test
    void s6b1_avec_la_confirmation_du_comptable_la_facture_est_reelle_sans_prefixe_dans_la_suite_reelle() throws Exception {
        leverModeEssai(cabinetA.id());
        Dossier d = dossier(kine, "Amel", 10, true, 10, 10);
        genererDepuisApercu(kine, d.pec()).andExpect(status().isCreated()).andExpect(jsonPath("$.essai").value(false))
                .andExpect(jsonPath("$.numeroAffiche").value("0001/2026"));
        assertThat(proprietaire().queryForObject("select essai from facture", Boolean.class)).isFalse();
        assertThat(compter("select count(*) from compteur_numerotation where type = 'FACTURE' and dernier_numero = 1")).isEqualTo(1);
        assertThat(compter("select count(*) from compteur_numerotation where type = 'FACTURE_ESSAI'")).isZero();
    }

    @Test
    void s6b2_deuxieme_demande_200_meme_facture_aucun_numero_aucune_ligne_de_plus_corps_ignore() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 10, 10);
        UUID facture = UUID.fromString(lire(genererDepuisApercu(kine, d.pec()).andExpect(status().isCreated()), "$.id"));
        int compteur = compter("select dernier_numero from compteur_numerotation");
        generer(kine, d.pec(), 3, 1L).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(facture.toString()))
                .andExpect(jsonPath("$.numeroAffiche").value("E-0001/2026")).andExpect(jsonPath("$.totalTtcMillimes").value(115_000))
                .andExpect(jsonPath("$.lignes.length()").value(10));
        genererDepuisApercu(kine, d.pec()).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(facture.toString()));
        assertThat(compter("select dernier_numero from compteur_numerotation")).isEqualTo(compteur);
        assertThat(compter("select count(*) from facture")).isEqualTo(1);
        assertThat(compter("select count(*) from facture_seance")).isEqualTo(10);
        assertThat(compterAudit(cabinetA.id(), "CREATE_FACTURE")).isEqualTo(1);
        assertThat(compterAudit(cabinetA.id(), "READ_FACTURE")).isEqualTo(2);
    }

    @Test
    void s6b8_le_31_decembre_23h30_utc_est_le_1er_janvier_a_tunis_la_facture_est_la_numero_1_de_l_annee_suivante() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 10, 10);
        fixer(Instant.parse("2026-12-31T23:30:00Z"));
        genererDepuisApercu(kine, d.pec()).andExpect(status().isCreated()).andExpect(jsonPath("$.annee").value(2027)).andExpect(jsonPath("$.numero").value(1))
                .andExpect(jsonPath("$.numeroAffiche").value("E-0001/2027")).andExpect(jsonPath("$.dateEmission").value("2027-01-01"));
        assertThat(proprietaire().queryForObject("select annee from facture", Integer.class)).isEqualTo(2027);
        assertThat(proprietaire().queryForObject("select cle from compteur_numerotation", String.class)).isEqualTo("2027");
    }

    @Test
    void les_dates_des_lignes_sont_celles_du_cabinet_31_decembre_23h30_utc_est_le_1er_janvier() throws Exception {
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecCreee(kine, pec(patient, "13", 1));
        accord(kine, pec, "ACCORDEE", 10).andExpect(status().isOk());
        confirmer(kine, pec).andExpect(status().isOk());
        seanceEffectueeAvecPec(kine, patient, pec, "2027-01-01", "00:30"); // 00:30 locale = 31 décembre 23:30Z
        generer(kine, pec, 1, 11_500L).andExpect(status().isCreated()).andExpect(jsonPath("$.lignes[0].dateSeance").value("2027-01-01"))
                .andExpect(jsonPath("$.datePremiereSeance").value("2027-01-01")).andExpect(jsonPath("$.dateDerniereSeance").value("2027-01-01"));
        assertThat(proprietaire().queryForObject("select to_char(date_seance, 'YYYY-MM-DD') from facture_seance", String.class)).isEqualTo("2027-01-01");
    }

    @Test
    void s6b9_le_taux_est_memorise_a_la_generation_un_changement_ulterieur_n_a_aucun_effet_et_un_taux_zero_donne_ht_egal_ttc() throws Exception {
        Dossier premiere = dossier(kine, "Amel", 10, true, 10, 10);
        UUID f1 = facturePecGeneree(kine, premiere.pec());
        kine.patch(PARAMETRES, Map.of("tauxTvaBp", 0)).andExpect(status().isOk());
        lireFacturePec(kine, f1).andExpect(status().isOk()).andExpect(jsonPath("$.tauxTvaBp").value(700)).andExpect(jsonPath("$.totalHtMillimes").value(107_477))
                .andExpect(jsonPath("$.totalTvaMillimes").value(7_523));
        Dossier seconde = dossier(kine, "Hela", 10, true, 10, 10, "2027-03-01");
        genererDepuisApercu(kine, seconde.pec()).andExpect(status().isCreated()).andExpect(jsonPath("$.tauxTvaBp").value(0))
                .andExpect(jsonPath("$.totalTtcMillimes").value(115_000)).andExpect(jsonPath("$.totalHtMillimes").value(115_000))
                .andExpect(jsonPath("$.totalTvaMillimes").value(0));
        // la demande répétée de la première ne change pas de taux non plus
        generer(kine, premiere.pec(), 10, 115_000L).andExpect(status().isOk()).andExpect(jsonPath("$.tauxTvaBp").value(700));
    }

    @Test
    void s6b11_une_seule_suite_facture_de_seance_facture_pec_facture_de_seance_donnent_1_2_3() throws Exception {
        UUID enc1 = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 26_500);
        emettreFacture(kine, enc1).andExpect(status().isCreated()).andExpect(jsonPath("$.numero").value(1));
        Dossier d = dossier(kine, "Amel", 10, true, 10, 10, "2027-03-01");
        genererDepuisApercu(kine, d.pec()).andExpect(status().isCreated()).andExpect(jsonPath("$.numero").value(2));
        UUID enc3 = encaissementHorsCnam(kine, "Nour", "2026-12-08", "09:00", 26_500);
        emettreFacture(kine, enc3).andExpect(status().isCreated()).andExpect(jsonPath("$.numero").value(3));
        assertThat(numeros(cabinetA.id(), true, "FACTURE")).containsExactly(1, 2, 3);
        assertThat(compter("select count(*) from facture where pec_id is not null")).isEqualTo(1);
        assertThat(compter("select count(*) from facture where pec_id is null")).isEqualTo(2);
        assertThat(compter("select numero from facture where pec_id is not null")).isEqualTo(2);
        assertContinuite(cabinetA.id(), true, 2026);
    }

    @Test
    void s6b12_aucune_suppression_et_la_coherence_total_egal_somme_des_lignes_ne_montre_aucun_ecart() throws Exception {
        Dossier a = dossier(kine, "Amel", 10, true, 10, 10);
        Dossier b = dossier(kine, "Hela", 8, true, 10, 8, "2027-03-01");
        genererDepuisApercu(kine, a.pec()).andExpect(status().isCreated());
        genererDepuisApercu(kine, b.pec()).andExpect(status().isCreated()).andExpect(jsonPath("$.totalTtcMillimes").value(92_000));
        kine.delete(FACTURES_PEC + "/" + proprietaire().queryForObject("select id from facture limit 1", UUID.class)).andExpect(status().is4xxClientError());
        assertThat(compter("select count(*) from facture")).isEqualTo(2);
        assertThat(ecartsDeCoherence()).isEmpty();
        assertContinuite(cabinetA.id(), true, 2026);
    }

    @Test
    void les_seances_hors_accord_ne_sont_pas_sur_la_facture() throws Exception {
        Dossier d = dossier(kine, "Amel", 8, true, 10, 8);
        statut(kine, d.rdvs().get(8), "EFFECTUE", true).andExpect(status().isOk()); // hors accord
        genererDepuisApercu(kine, d.pec()).andExpect(status().isCreated()).andExpect(jsonPath("$.nbSeances").value(8))
                .andExpect(jsonPath("$.totalTtcMillimes").value(92_000)).andExpect(jsonPath("$.totalHtMillimes").value(85_981))
                .andExpect(jsonPath("$.totalTvaMillimes").value(6_019));
        assertThat(compter("select count(*) from facture_seance where rendez_vous_id = ?", d.rdvs().get(8))).isZero();
    }

    @Test
    void une_seance_encaissee_hors_cnam_puis_rattachee_n_est_pas_sur_la_facture() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID ailleurs = seanceEffectuee(kine, d.patient(), "2026-12-30", "09:00");
        encaissementOuvert(kine, ailleurs, 26_500L);
        rattacherRdv(kine, ailleurs, d.pec(), false).andExpect(status().isOk());
        genererDepuisApercu(kine, d.pec()).andExpect(status().isCreated()).andExpect(jsonPath("$.nbSeances").value(3))
                .andExpect(jsonPath("$.totalTtcMillimes").value(34_500));
        assertThat(compter("select count(*) from facture_seance where rendez_vous_id = ?", ailleurs)).isZero();
    }

    // ---- refus : rien n'est écrit, aucun numéro consommé ----

    private void rienEcrit() {
        assertThat(compter("select count(*) from facture")).isZero();
        assertThat(compter("select count(*) from facture_seance")).isZero();
        assertThat(compter("select count(*) from compteur_numerotation")).isZero();
        assertThat(compterAudit(cabinetA.id(), "CREATE_FACTURE")).isZero();
    }

    @Test
    void une_pec_en_brouillon_409_pec_non_confirmee() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, false, 3, 3);
        generer(kine, d.pec(), 3, 34_500L).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PEC_NON_CONFIRMEE"));
        rienEcrit();
    }

    @Test
    void un_accord_en_attente_ou_refuse_409_accord_requis_avec_la_raison() throws Exception {
        Dossier attente = dossier(kine, "Amel", null, true, 3, 3);
        generer(kine, attente.pec(), 3, 34_500L).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ACCORD_REQUIS"))
                .andExpect(jsonPath("$.raison").value("EN_ATTENTE"));
        Dossier refusee = dossier(kine, "Hela", null, true, 0, 0);
        accord(kine, refusee.pec(), "REFUSEE", null).andExpect(status().isOk());
        generer(kine, refusee.pec(), 1, 11_500L).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ACCORD_REQUIS"))
                .andExpect(jsonPath("$.raison").value("REFUSEE"));
        rienEcrit();
    }

    @Test
    void une_pec_sans_tarif_cnam_409_tarif_pec_manquant() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 2, 2);
        proprietaire().update("update prise_en_charge set tarif_cnam_millimes = null where id = ?", d.pec());
        generer(kine, d.pec(), 2, 23_000L).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TARIF_PEC_MANQUANT"));
        rienEcrit();
    }

    @Test
    void zero_seance_facturable_409_aucune_seance_facturable() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 2, 0);
        generer(kine, d.pec(), 1, 11_500L).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("AUCUNE_SEANCE_FACTURABLE"));
        rienEcrit();
    }

    @Test
    void une_pec_deposee_ou_remboursee_sans_facture_409_pec_verrouillee() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        proprietaire().update("update prise_en_charge set statut_cycle = 'DEPOSEE' where id = ?", d.pec());
        generer(kine, d.pec(), 3, 34_500L).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PEC_VERROUILLEE"));
        proprietaire().update("update prise_en_charge set statut_cycle = 'REMBOURSEE' where id = ?", d.pec());
        generer(kine, d.pec(), 3, 34_500L).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PEC_VERROUILLEE"));
        rienEcrit();
    }

    @Test
    void un_nombre_ou_un_total_perime_409_liste_seances_changee_et_rien_n_est_ecrit() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 10, 9);
        generer(kine, d.pec(), 10, 115_000L).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LISTE_SEANCES_CHANGEE"));
        generer(kine, d.pec(), 9, 115_000L).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LISTE_SEANCES_CHANGEE"));
        generer(kine, d.pec(), 9, 103_500L - 1).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LISTE_SEANCES_CHANGEE"));
        rienEcrit();
        generer(kine, d.pec(), 9, 103_500L).andExpect(status().isCreated());
    }

    @Test
    void la_liste_change_entre_l_apercu_et_la_generation_409_puis_la_nouvelle_liste_est_acceptee() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 10, 9);
        String apercu = texte(facturation(kine, d.pec()).andExpect(status().isOk()));
        assertThat((Integer) com.jayway.jsonpath.JsonPath.read(apercu, "$.seancesFacturables.length()")).isEqualTo(9);
        statut(kine, d.rdvs().get(9), "EFFECTUE", false).andExpect(status().isOk()); // une séance de plus est faite entre-temps
        generer(kine, d.pec(), 9, 103_500L).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LISTE_SEANCES_CHANGEE"));
        rienEcrit();
        genererDepuisApercu(kine, d.pec()).andExpect(status().isCreated()).andExpect(jsonPath("$.nbSeances").value(10));
    }

    @Test
    void une_pec_deposee_avec_une_facture_active_repond_200_a_la_redemande() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID facture = facturePecGeneree(kine, d.pec());
        proprietaire().update("update prise_en_charge set statut_cycle = 'DEPOSEE' where id = ?", d.pec());
        generer(kine, d.pec(), 3, 34_500L).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(facture.toString()));
    }

    @Test
    void le_corps_est_valide_400_sans_nombre_sans_total_ou_hors_bornes() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        generer(kine, d.pec(), null, 34_500L).andExpect(status().isBadRequest());
        generer(kine, d.pec(), 3, null).andExpect(status().isBadRequest());
        generer(kine, d.pec(), 0, 34_500L).andExpect(status().isBadRequest());
        generer(kine, d.pec(), 201, 34_500L).andExpect(status().isBadRequest());
        generer(kine, d.pec(), 3, 0L).andExpect(status().isBadRequest());
        generer(kine, d.pec(), 3, -5L).andExpect(status().isBadRequest());
        kine.post(PEC_API + "/" + d.pec() + "/facture", Map.of()).andExpect(status().isBadRequest());
        rienEcrit();
    }

    @Test
    void un_patient_archive_404_sans_numero_ni_ecriture() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        archiver(d.patient());
        String corps = texte(generer(kine, d.pec(), 3, 34_500L).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE")));
        assertThat(corps).doesNotContain("Amel").doesNotContain("Fictif");
        rienEcrit();
    }

    // ---- instantané ----

    @Test
    void renommer_le_patient_ou_changer_l_adresse_du_cabinet_ne_change_pas_la_facture_relue() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        kine.patch(PARAMETRES, Map.of("adresse", "1 rue Fictive", "identifiantFiscal", "FICTIF-1")).andExpect(status().isOk());
        UUID facture = facturePecGeneree(kine, d.pec());
        String avant = texte(lireFacturePec(kine, facture).andExpect(status().isOk()));
        assertThat(avant).contains("1 rue Fictive").contains("Amel Fictif");

        long version = ((Number) lire(kine.get("/api/v1/patients/" + d.patient()).andExpect(status().isOk()), "$.version")).longValue();
        kine.put("/api/v1/patients/" + d.patient(), avec(corps("Renomme", "Autre"), "version", version)).andExpect(status().isOk());
        kine.patch(PARAMETRES, Map.of("adresse", "2 avenue Imaginaire", "tauxTvaBp", 1900)).andExpect(status().isOk());
        proprietaire().update("update cabinet set nom = 'Cabinet renomme' where id = ?", cabinetA.id());
        proprietaire().update("update utilisateur set nom = 'Autre', prenom = 'Nom' where id = ?", kineA.id());
        assertThat(texte(lireFacturePec(kine, facture).andExpect(status().isOk()))).isEqualTo(avant);
    }

    @Test
    void changer_le_tarif_de_la_pec_ne_change_pas_la_facture_relue() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID facture = facturePecGeneree(kine, d.pec());
        String avant = texte(lireFacturePec(kine, facture).andExpect(status().isOk()));
        proprietaire().update("update prise_en_charge set tarif_cnam_millimes = 20000 where id = ?", d.pec());
        assertThat(texte(lireFacturePec(kine, facture).andExpect(status().isOk()))).isEqualTo(avant);
        generer(kine, d.pec(), 3, 60_000L).andExpect(status().isOk()).andExpect(jsonPath("$.totalTtcMillimes").value(34_500));
    }

    @Test
    void la_lecture_d_une_facture_pec_est_identique_a_la_generation_et_ne_consomme_aucun_numero() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 10, 10);
        String creee = texte(genererDepuisApercu(kine, d.pec()).andExpect(status().isCreated()));
        UUID facture = UUID.fromString(com.jayway.jsonpath.JsonPath.read(creee, "$.id"));
        assertThat(texte(lireFacturePec(kine, facture).andExpect(status().isOk()).andExpect(header().string("Cache-Control",
                org.hamcrest.Matchers.containsString("no-store"))))).isEqualTo(creee);
        assertThat(compter("select dernier_numero from compteur_numerotation")).isEqualTo(1);
    }

    @Test
    void une_facture_de_seance_se_lit_par_factures_et_pas_par_factures_pec_et_inversement_404() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID facturePec = facturePecGeneree(kine, d.pec());
        kine.get(FACTURES + "/" + facturePec).andExpect(status().isNotFound());
        avoir(kine, facturePec, "AUTRE").andExpect(status().isNotFound());
        assertThat(compter("select count(*) from facture where type = 'AVOIR'")).isZero();
        UUID enc = encaissementHorsCnam(kine, "Sami", "2027-03-02", "09:00", 26_500);
        UUID factureSeance = UUID.fromString(lire(emettreFacture(kine, enc).andExpect(status().isCreated()), "$.id"));
        lireFacturePec(kine, factureSeance).andExpect(status().isNotFound());
        avoirPec(kine, factureSeance, "AUTRE").andExpect(status().isNotFound());
        kine.get(FACTURES + "/" + factureSeance).andExpect(status().isOk());
    }

    // ---- permissions, audit, minimisation ----

    @Test
    void la_secretaire_est_refusee_403_sur_les_deux_routes_et_sans_session_401_rien_n_est_ecrit() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        ClientHttp secretaire = connecte(SECRETAIRE_A);
        generer(secretaire, d.pec(), 3, 34_500L).andExpect(status().isForbidden());
        generer(client(), d.pec(), 3, 34_500L).andExpect(status().isForbidden()); // écriture anonyme sans jeton CSRF : 403 (D-67)
        UUID facture = facturePecGeneree(kine, d.pec());
        lireFacturePec(secretaire, facture).andExpect(status().isForbidden());
        lireFacturePec(client(), facture).andExpect(status().isUnauthorized());
        assertThat(compterAudit(cabinetA.id(), "READ_FACTURE")).isZero();
        assertThat(compterAudit(cabinetA.id(), "CREATE_FACTURE")).isEqualTo(1);
    }

    @Test
    void principe_de_la_matrice_la_permission_ajoutee_a_la_secretaire_ouvre_les_routes() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID facture = facturePecGeneree(kine, d.pec());
        avecPermissionAjoutee(Role.SECRETAIRE, Permission.FACTURE_PEC_GERER, () -> {
            ClientHttp secretaire = connecte(SECRETAIRE_A);
            lireFacturePec(secretaire, facture).andExpect(status().isOk());
            generer(secretaire, d.pec(), 3, 34_500L).andExpect(status().isOk());
        });
        lireFacturePec(connecte(SECRETAIRE_A), facture).andExpect(status().isForbidden());
    }

    @Test
    void l_audit_porte_le_patient_et_aucun_nom_ni_montant_nominatif() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID facture = facturePecGeneree(kine, d.pec());
        lireFacturePec(kine, facture).andExpect(status().isOk());
        Map<String, Object> creation = proprietaire().queryForMap("select ressource_type, ressource_id, patient_id, details::text as details from audit_log"
                + " where action = 'CREATE_FACTURE' and cabinet_id = ?", cabinetA.id());
        assertThat(creation.get("ressource_type")).isEqualTo("FACTURE");
        assertThat(creation.get("ressource_id")).isEqualTo(facture);
        assertThat(creation.get("patient_id")).isEqualTo(d.patient());
        String details = String.valueOf(creation.get("details"));
        assertThat(details).contains("E-0001/2026").contains(d.pec().toString()).doesNotContain("Fictif").doesNotContain("Amel").doesNotContain("A Kine");
        Map<String, Object> lecture = proprietaire().queryForMap("select ressource_type, ressource_id, patient_id from audit_log where action = 'READ_FACTURE'"
                + " and cabinet_id = ?", cabinetA.id());
        assertThat(lecture.get("ressource_id")).isEqualTo(facture);
        assertThat(lecture.get("patient_id")).isEqualTo(d.patient());
    }

    @Test
    void la_reponse_n_a_ni_telephone_ni_date_de_naissance_ni_affiliation_ni_nom_d_assure() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 2, 2);
        String corps = texte(genererDepuisApercu(kine, d.pec()).andExpect(status().isCreated()));
        assertThat(corps).doesNotContain("telephone").doesNotContain("00 000 101").doesNotContain("dateNaissance").doesNotContain("affiliation")
                .doesNotContain("99000001").doesNotContain("nomAssure").doesNotContain("\"adresse\"");
    }

    @Test
    void une_pec_ou_une_facture_de_l_autre_cabinet_donne_404_identique_a_un_inconnu_sans_ecriture() throws Exception {
        Dossier a = dossier(kine, "Amel", 10, true, 3, 3);
        UUID factureA = facturePecGeneree(kine, a.pec());
        ClientHttp kineB = connecte(KINE_B);
        String modele = sansIdentifiants(texte(generer(kineB, UUID.randomUUID(), 3, 34_500L).andExpect(status().isNotFound())));
        assertThat(sansIdentifiants(texte(generer(kineB, a.pec(), 3, 34_500L).andExpect(status().isNotFound())))).isEqualTo(modele);
        String modeleFacture = sansIdentifiants(texte(lireFacturePec(kineB, UUID.randomUUID()).andExpect(status().isNotFound())));
        assertThat(sansIdentifiants(texte(lireFacturePec(kineB, factureA).andExpect(status().isNotFound())))).isEqualTo(modeleFacture);
        assertThat(compter("select count(*) from facture")).isEqualTo(1);
        assertThat(compterAudit(cabinetB.id(), "CREATE_FACTURE")).isZero();
        assertThat(compterAudit(cabinetB.id(), "READ_FACTURE")).isZero();
        assertThat(compter("select count(*) from compteur_numerotation where cabinet_id = ?", cabinetB.id())).isZero();
    }

    @Test
    void la_validation_du_comptable_d_un_cabinet_est_sans_effet_sur_l_autre() throws Exception {
        leverModeEssai(cabinetB.id());
        Dossier a = dossier(kine, "Amel", 10, true, 3, 3);
        genererDepuisApercu(kine, a.pec()).andExpect(status().isCreated()).andExpect(jsonPath("$.essai").value(true)).andExpect(jsonPath("$.numeroAffiche").value("E-0001/2026"));
    }

    @Test
    void les_logs_ne_contiennent_ni_nom_ni_montant_nominatif_a_la_generation() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID id = d.pec();
        List<String> logs = capturerLogs(() -> {
            generer(kine, id, 3, 34_500L).andExpect(status().isCreated());
            generer(kine, id, 3, 1L).andExpect(status().isOk());
            generer(kine, id, 3, 1L);
        });
        String tout = String.join("\n", logs);
        assertThat(tout).doesNotContain("Amel").doesNotContain("Fictif").doesNotContain("A Kine");
        assertSansMontant(tout, 34_500);
        assertSansMontant(tout, 32_243);
    }

    @Test
    void les_numeros_de_facture_ne_dependent_pas_de_l_ordre_des_pec_deux_pec_deux_numeros_distincts() throws Exception {
        Dossier a = dossier(kine, "Amel", 10, true, 3, 3);
        Dossier b = dossier(kine, "Hela", 10, true, 3, 3, "2027-03-01");
        UUID fb = facturePecGeneree(kine, b.pec());
        UUID fa = facturePecGeneree(kine, a.pec());
        assertThat(numeroDeLaFacture(fb)).isEqualTo(1);
        assertThat(numeroDeLaFacture(fa)).isEqualTo(2);
        assertThat(compter("select count(*) from facture_seance where facture_id = ?", fa)).isEqualTo(3);
    }
}
