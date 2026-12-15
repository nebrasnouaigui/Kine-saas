package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManagerFactory;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tn.kine.support.ClientHttp;
import tn.kine.utilisateur.domain.Permission;
import tn.kine.utilisateur.domain.Role;

/**
 * S6b T2 (critères S6b-1, S6b-5, S6b-9 ; ADR-029 points 1 à 3) : état et aperçu de la facturation CNAM d'une PEC. Lecture seule : aucun numéro consommé,
 * aucune ligne créée. Montants et noms FICTIFS ; l'horloge est fixée (2026-12-07, Tunis UTC+1).
 */
class FacturationPecApiTest extends FacturePecTestBase {

    @Autowired EntityManagerFactory emf;

    private ClientHttp kine;

    @BeforeEach
    void connecterKine() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kine = connecte(KINE_A);
    }

    @Test
    void s6b1_total_ttc_ht_tva_de_10_seances() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 10, 10);
        facturation(kine, d.pec()).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.pecId").value(d.pec().toString()))
                .andExpect(jsonPath("$.patient.nom").value("Fictif"))
                .andExpect(jsonPath("$.patient.prenom").value("Amel"))
                .andExpect(jsonPath("$.pecCode").value("13/2026/0001"))
                .andExpect(jsonPath("$.praticienNom").value("A Kine"))
                .andExpect(jsonPath("$.base").value("PART_CNAM"))
                .andExpect(jsonPath("$.tarifCnamMillimes").value(11_500))
                .andExpect(jsonPath("$.generable").value(true))
                .andExpect(jsonPath("$.refus").isEmpty())
                .andExpect(jsonPath("$.factureActive").isEmpty())
                .andExpect(jsonPath("$.seancesFacturables.length()").value(10))
                .andExpect(jsonPath("$.seancesFacturables[0].rendezVousId").value(d.rdvs().get(0).toString()))
                .andExpect(jsonPath("$.seancesFacturables[0].dateSeance").value("2026-12-07"))
                .andExpect(jsonPath("$.seancesFacturables[0].montantTtcMillimes").value(11_500))
                .andExpect(jsonPath("$.seancesFacturables[9].dateSeance").value("2026-12-28"))
                .andExpect(jsonPath("$.seancesNonFacturables.length()").value(0))
                .andExpect(jsonPath("$.totalTtcMillimes").value(115_000))
                .andExpect(jsonPath("$.totalHtMillimes").value(107_477))
                .andExpect(jsonPath("$.totalTvaMillimes").value(7_523))
                .andExpect(jsonPath("$.tauxTvaBp").value(700))
                .andExpect(jsonPath("$.faites").value(10))
                .andExpect(jsonPath("$.planifiees").value(0))
                .andExpect(jsonPath("$.restantes").value(0))
                .andExpect(jsonPath("$.signaux.length()").value(0));
    }

    @Test
    void le_31_decembre_23h30_utc_est_le_1er_janvier_a_tunis_dans_l_apercu() throws Exception {
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecCreee(kine, pec(patient, "13", 1));
        accord(kine, pec, "ACCORDEE", 10).andExpect(status().isOk());
        confirmer(kine, pec).andExpect(status().isOk());
        seanceEffectueeAvecPec(kine, patient, pec, "2027-01-01", "00:30"); // 00:30 locale = 31 décembre 23:30Z
        assertThat(proprietaire().queryForObject("select to_char(debut at time zone 'UTC', 'YYYY-MM-DD\"T\"HH24:MI') from rendez_vous where pec_id = ?", String.class, pec))
                .isEqualTo("2026-12-31T23:30");
        facturation(kine, pec).andExpect(status().isOk()).andExpect(jsonPath("$.seancesFacturables[0].dateSeance").value("2027-01-01"));
    }

    @Test
    void s6b5_hors_accord_exclues_et_listees() throws Exception {
        Dossier d = dossier(kine, "Amel", 8, true, 10, 8);
        statut(kine, d.rdvs().get(8), "EFFECTUE", true).andExpect(status().isOk());
        statut(kine, d.rdvs().get(9), "EFFECTUE", true).andExpect(status().isOk());
        facturation(kine, d.pec()).andExpect(status().isOk())
                .andExpect(jsonPath("$.generable").value(true))
                .andExpect(jsonPath("$.seancesFacturables.length()").value(8))
                .andExpect(jsonPath("$.totalTtcMillimes").value(92_000))
                .andExpect(jsonPath("$.totalHtMillimes").value(85_981))
                .andExpect(jsonPath("$.totalTvaMillimes").value(6_019))
                .andExpect(jsonPath("$.seancesNonFacturables.length()").value(2))
                .andExpect(jsonPath("$.seancesNonFacturables[0].rendezVousId").value(d.rdvs().get(8).toString()))
                .andExpect(jsonPath("$.seancesNonFacturables[0].raison").value("HORS_ACCORD"))
                .andExpect(jsonPath("$.seancesNonFacturables[0].dateSeance").value("2026-12-25"))
                .andExpect(jsonPath("$.seancesNonFacturables[1].raison").value("HORS_ACCORD"))
                .andExpect(jsonPath("$.faites").value(8));
    }

    @Test
    void les_seances_au_dela_d_un_accord_reduit_apres_coup_sont_non_facturables_les_plus_recentes_d_abord_exclues() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 10, 10);
        accord(kine, d.pec(), "ACCORDEE", 8).andExpect(status().isOk());
        facturation(kine, d.pec()).andExpect(status().isOk())
                .andExpect(jsonPath("$.generable").value(true))
                .andExpect(jsonPath("$.seancesFacturables.length()").value(8))
                .andExpect(jsonPath("$.seancesFacturables[7].rendezVousId").value(d.rdvs().get(7).toString()))
                .andExpect(jsonPath("$.totalTtcMillimes").value(92_000))
                .andExpect(jsonPath("$.seancesNonFacturables.length()").value(2))
                .andExpect(jsonPath("$.seancesNonFacturables[0].rendezVousId").value(d.rdvs().get(8).toString()))
                .andExpect(jsonPath("$.seancesNonFacturables[0].raison").value("AU_DELA_ACCORD"))
                .andExpect(jsonPath("$.seancesNonFacturables[1].raison").value("AU_DELA_ACCORD"));
    }

    @Test
    void une_seance_encaissee_hors_cnam_puis_rattachee_est_non_facturable_encaissee_hors_cnam() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID ailleurs = seanceEffectuee(kine, d.patient(), "2026-12-30", "09:00");
        encaissementOuvert(kine, ailleurs, 26_500L);
        rattacherRdv(kine, ailleurs, d.pec(), false).andExpect(status().isOk());
        facturation(kine, d.pec()).andExpect(status().isOk())
                .andExpect(jsonPath("$.seancesFacturables.length()").value(3))
                .andExpect(jsonPath("$.totalTtcMillimes").value(34_500))
                .andExpect(jsonPath("$.totalHtMillimes").value(32_243))
                .andExpect(jsonPath("$.totalTvaMillimes").value(2_257))
                .andExpect(jsonPath("$.seancesNonFacturables.length()").value(1))
                .andExpect(jsonPath("$.seancesNonFacturables[0].rendezVousId").value(ailleurs.toString()))
                .andExpect(jsonPath("$.seancesNonFacturables[0].raison").value("ENCAISSEE_HORS_CNAM"));
    }

    @Test
    void s6b9_taux_zero_ht_egal_ttc_et_le_taux_est_celui_du_cabinet() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 10, 10);
        kine.patch(PARAMETRES, Map.of("tauxTvaBp", 0)).andExpect(status().isOk());
        facturation(kine, d.pec()).andExpect(status().isOk())
                .andExpect(jsonPath("$.tauxTvaBp").value(0))
                .andExpect(jsonPath("$.totalTtcMillimes").value(115_000))
                .andExpect(jsonPath("$.totalHtMillimes").value(115_000))
                .andExpect(jsonPath("$.totalTvaMillimes").value(0));
        kine.patch(PARAMETRES, Map.of("tauxTvaBp", 1900)).andExpect(status().isOk());
        facturation(kine, d.pec()).andExpect(status().isOk())
                .andExpect(jsonPath("$.tauxTvaBp").value(1900))
                .andExpect(jsonPath("$.totalHtMillimes").value(96_639)) // 115 000 / 1,19
                .andExpect(jsonPath("$.totalTvaMillimes").value(18_361));
    }

    @Test
    void l_apercu_ne_consomme_aucun_numero_et_ne_cree_aucune_ligne() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 10, 10);
        int rdv = compter("select count(*) from rendez_vous");
        long versions = compter("select coalesce(sum(version), 0) from rendez_vous") + compter("select coalesce(sum(version), 0) from prise_en_charge");
        facturation(kine, d.pec()).andExpect(status().isOk());
        facturation(kine, d.pec()).andExpect(status().isOk());
        assertThat(compter("select count(*) from compteur_numerotation")).isZero();
        assertThat(compter("select count(*) from facture")).isZero();
        assertThat(compter("select count(*) from encaissement")).isZero();
        assertThat(compter("select count(*) from rendez_vous")).isEqualTo(rdv);
        assertThat(compter("select coalesce(sum(version), 0) from rendez_vous") + compter("select coalesce(sum(version), 0) from prise_en_charge")).isEqualTo(versions);
    }

    @Test
    void brouillon_pec_non_confirmee() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, false, 3, 3);
        facturation(kine, d.pec()).andExpect(status().isOk()).andExpect(jsonPath("$.generable").value(false)).andExpect(jsonPath("$.refus").value("PEC_NON_CONFIRMEE"))
                .andExpect(jsonPath("$.seancesFacturables.length()").value(3));
    }

    @Test
    void accord_en_attente_ou_refuse_accord_requis() throws Exception {
        Dossier attente = dossier(kine, "Amel", null, true, 3, 3);
        facturation(kine, attente.pec()).andExpect(status().isOk()).andExpect(jsonPath("$.generable").value(false)).andExpect(jsonPath("$.refus").value("ACCORD_REQUIS"));
        Dossier refusee = dossier(kine, "Hela", null, true, 0, 0);
        accord(kine, refusee.pec(), "REFUSEE", null).andExpect(status().isOk());
        facturation(kine, refusee.pec()).andExpect(status().isOk()).andExpect(jsonPath("$.generable").value(false)).andExpect(jsonPath("$.refus").value("ACCORD_REQUIS"));
    }

    @Test
    void sans_tarif_cnam_tarif_pec_manquant() throws Exception {
        UUID patient = patientCnam(kine, "Amel");
        Map<String, Object> corps = new LinkedHashMap<>(pec(patient, "13", 1));
        corps.put("tarifCnamMillimes", 11_500);
        UUID pec = pecCreee(kine, corps);
        accord(kine, pec, "ACCORDEE", 10).andExpect(status().isOk());
        confirmer(kine, pec).andExpect(status().isOk()); // la confirmation exige un tarif : il est retiré ensuite en SQL (règle défensive)
        effectuer(kine, serieAvecPec(kine, patient, pec, 2), 2);
        proprietaire().update("update prise_en_charge set tarif_cnam_millimes = null where id = ?", pec);
        facturation(kine, pec).andExpect(status().isOk()).andExpect(jsonPath("$.generable").value(false)).andExpect(jsonPath("$.refus").value("TARIF_PEC_MANQUANT"))
                .andExpect(jsonPath("$.tarifCnamMillimes").isEmpty());
    }

    @Test
    void zero_seance_facturable_aucune_seance_facturable() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 2, 0);
        facturation(kine, d.pec()).andExpect(status().isOk()).andExpect(jsonPath("$.generable").value(false)).andExpect(jsonPath("$.refus").value("AUCUNE_SEANCE_FACTURABLE"))
                .andExpect(jsonPath("$.planifiees").value(2)).andExpect(jsonPath("$.restantes").value(10));
    }

    @Test
    void une_pec_deposee_ou_remboursee_est_verrouillee() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        proprietaire().update("update prise_en_charge set statut_cycle = 'DEPOSEE' where id = ?", d.pec());
        facturation(kine, d.pec()).andExpect(status().isOk()).andExpect(jsonPath("$.generable").value(false)).andExpect(jsonPath("$.refus").value("PEC_VERROUILLEE"));
        proprietaire().update("update prise_en_charge set statut_cycle = 'REMBOURSEE' where id = ?", d.pec());
        facturation(kine, d.pec()).andExpect(status().isOk()).andExpect(jsonPath("$.refus").value("PEC_VERROUILLEE"));
    }

    @Test
    void la_lecture_est_auditee_avec_le_patient_sans_nom_ni_montant() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        facturation(kine, d.pec()).andExpect(status().isOk());
        Map<String, Object> ligne = proprietaire().queryForMap("select ressource_type, ressource_id, patient_id, details::text as details from audit_log"
                + " where action = 'READ_FACTURATION_PEC' and cabinet_id = ?", cabinetA.id());
        assertThat(ligne.get("ressource_type")).isEqualTo("PEC");
        assertThat(ligne.get("ressource_id")).isEqualTo(d.pec());
        assertThat(ligne.get("patient_id")).isEqualTo(d.patient());
        assertThat(String.valueOf(ligne.get("details"))).doesNotContain("Fictif").doesNotContain("Amel");
        assertSansMontant(String.valueOf(ligne.get("details")), 34_500);
    }

    @Test
    void la_reponse_n_a_ni_telephone_ni_date_de_naissance_ni_affiliation_ni_nom_d_assure() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 2, 2);
        String corps = texte(facturation(kine, d.pec()).andExpect(status().isOk()));
        assertThat(corps).doesNotContain("telephone").doesNotContain("00 000 101").doesNotContain("dateNaissance").doesNotContain("affiliation")
                .doesNotContain("99000001").doesNotContain("nomAssure").doesNotContain("adresse");
    }

    @Test
    void la_secretaire_est_refusee_403_et_sans_session_401() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 2, 2);
        facturation(connecte(SECRETAIRE_A), d.pec()).andExpect(status().isForbidden());
        facturation(client(), d.pec()).andExpect(status().isUnauthorized());
        assertThat(compterAudit(cabinetA.id(), "READ_FACTURATION_PEC")).isZero();
    }

    @Test
    void principe_de_la_matrice_ajouter_la_permission_a_la_secretaire_dans_permissions_ouvre_la_route() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 2, 2);
        avecPermissionAjoutee(Role.SECRETAIRE, Permission.FACTURE_PEC_GERER, () ->
                facturation(connecte(SECRETAIRE_A), d.pec()).andExpect(status().isOk()));
        facturation(connecte(SECRETAIRE_A), d.pec()).andExpect(status().isForbidden());
    }

    @Test
    void une_pec_de_l_autre_cabinet_est_un_404_identique_a_un_inconnu_dans_les_deux_sens_sans_audit() throws Exception {
        Dossier a = dossier(kine, "Amel", 10, true, 2, 2);
        ClientHttp kineB = connecte(KINE_B);
        UUID patientB = patientCnam(kineB, "Hela");
        UUID pecB = pecCreee(kineB, pec(patientB, "13", 1));
        String modele = sansIdentifiants(texte(facturation(kineB, UUID.randomUUID()).andExpect(status().isNotFound())));
        assertThat(sansIdentifiants(texte(facturation(kineB, a.pec()).andExpect(status().isNotFound())))).isEqualTo(modele);
        assertThat(sansIdentifiants(texte(facturation(kine, pecB).andExpect(status().isNotFound())))).isEqualTo(modele);
        assertThat(compterAudit(cabinetA.id(), "READ_FACTURATION_PEC")).isZero();
        assertThat(compterAudit(cabinetB.id(), "READ_FACTURATION_PEC")).isZero();
        assertThat(compter("select count(*) from compteur_numerotation")).isZero();
        facturation(kineB, pecB).andExpect(status().isOk());
    }

    @Test
    void un_patient_archive_donne_404_sans_donnee_ni_audit() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 2, 2);
        archiver(d.patient());
        String corps = texte(facturation(kine, d.pec()).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE")));
        assertThat(corps).doesNotContain("Amel").doesNotContain("Fictif");
        assertThat(compterAudit(cabinetA.id(), "READ_FACTURATION_PEC")).isZero();
    }

    private long requetes(UUID pec) throws Exception {
        var stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        facturation(kine, pec).andExpect(status().isOk()); // échauffement
        stats.clear();
        facturation(kine, pec).andExpect(status().isOk());
        return stats.getPrepareStatementCount();
    }

    @Test
    void le_nombre_de_requetes_ne_depend_pas_du_nombre_de_seances() throws Exception {
        Dossier petit = dossier(kine, "Amel", 10, true, 2, 2);
        Dossier grand = dossier(kine, "Hela", 10, true, 10, 10, "2027-03-01");
        assertThat(requetes(grand.pec())).isEqualTo(requetes(petit.pec()));
    }

    @Test
    void les_pec_de_deux_cabinets_ont_des_apercus_independants() throws Exception {
        Dossier a = dossier(kine, "Amel", 10, true, 3, 3);
        ClientHttp kineB = connecte(KINE_B);
        UUID patientB = patientCnam(kineB, "Hela");
        UUID pecB = pecCreee(kineB, pec(patientB, "13", 1));
        accord(kineB, pecB, "ACCORDEE", 10).andExpect(status().isOk());
        confirmer(kineB, pecB).andExpect(status().isOk());
        facturation(kine, a.pec()).andExpect(jsonPath("$.seancesFacturables.length()").value(3));
        facturation(kineB, pecB).andExpect(jsonPath("$.seancesFacturables.length()").value(0)).andExpect(jsonPath("$.refus").value("AUCUNE_SEANCE_FACTURABLE"));
    }
}
