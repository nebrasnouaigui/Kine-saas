package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;
import tn.kine.utilisateur.domain.Permission;
import tn.kine.utilisateur.domain.Role;

/**
 * S6b T1 (critères S6b-6 et S6b-7, partie mémoire ; ADR-029 point 10) : mémoire de séances d'une PEC, calculé à la demande, sans rien écrire. Montants et noms
 * FICTIFS ; l'horloge est fixée (2026-12-07, Tunis UTC+1).
 */
class MemoireSeancesApiTest extends FacturePecTestBase {

    private static final List<String> DIX_DATES = List.of("2026-12-07", "2026-12-09", "2026-12-11", "2026-12-14", "2026-12-16", "2026-12-18", "2026-12-21",
            "2026-12-23", "2026-12-25", "2026-12-28");

    private ClientHttp kine;

    @BeforeEach
    void connecterKine() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kine = connecte(KINE_A);
    }

    @Test
    void s6b6_liste_datee_nombre_premiere_derniere_frequence_patient() throws Exception {
        UUID patient = patientCnam(kine, "Amel");
        Map<String, Object> corps = new LinkedHashMap<>(pec(patient, "13", 1));
        corps.put("frequenceParSemaine", 3);
        UUID pec = pecCreee(kine, corps);
        accord(kine, pec, "ACCORDEE", 10).andExpect(status().isOk());
        List<UUID> rdvs = serieAvecPec(kine, patient, pec, 10);
        effectuer(kine, rdvs, 10);

        memoire(kine, pec).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.patient.id").value(patient.toString()))
                .andExpect(jsonPath("$.patient.nom").value("Fictif"))
                .andExpect(jsonPath("$.patient.prenom").value("Amel"))
                .andExpect(jsonPath("$.pecCode").value("13/2026/0001"))
                .andExpect(jsonPath("$.praticienNom").value("A Kine"))
                .andExpect(jsonPath("$.cabinetNom").value("Cabinet A (fictif)"))
                .andExpect(jsonPath("$.dateEdition").value("2026-12-07"))
                .andExpect(jsonPath("$.seances.length()").value(10))
                .andExpect(jsonPath("$.seances[0]").value(DIX_DATES.get(0)))
                .andExpect(jsonPath("$.seances[9]").value(DIX_DATES.get(9)))
                .andExpect(jsonPath("$.nbSeances").value(10))
                .andExpect(jsonPath("$.premiereSeance").value("2026-12-07"))
                .andExpect(jsonPath("$.derniereSeance").value("2026-12-28"))
                .andExpect(jsonPath("$.frequenceParSemaine").value(3))
                .andExpect(jsonPath("$.nbHorsAccordNonInclues").value(0));
        List<String> dates = lire(memoire(kine, pec), "$.seances");
        assertThat(dates).isEqualTo(DIX_DATES);
    }

    @Test
    void une_seance_planifiee_une_absente_et_une_hors_accord_n_y_figurent_pas_et_la_hors_accord_est_comptee() throws Exception {
        Dossier d = dossier(kine, "Amel", 3, false, 6, 3);
        statut(kine, d.rdvs().get(3), "EFFECTUE", true).andExpect(status().isOk()); // 4e séance : au-delà de l'accord de 3, confirmée hors accord
        statut(kine, d.rdvs().get(4), "ABSENT", false).andExpect(status().isOk());
        // d.rdvs().get(5) reste PLANIFIE
        memoire(kine, d.pec()).andExpect(status().isOk())
                .andExpect(jsonPath("$.nbSeances").value(3))
                .andExpect(jsonPath("$.seances.length()").value(3))
                .andExpect(jsonPath("$.derniereSeance").value("2026-12-11"))
                .andExpect(jsonPath("$.nbHorsAccordNonInclues").value(1));
    }

    @Test
    void sans_frequence_prescrite_la_frequence_est_nulle_et_sans_seance_le_document_est_vide() throws Exception {
        Dossier d = dossier(kine, "Amel", null, false, 0, 0);
        memoire(kine, d.pec()).andExpect(status().isOk())
                .andExpect(jsonPath("$.frequenceParSemaine").isEmpty())
                .andExpect(jsonPath("$.seances.length()").value(0))
                .andExpect(jsonPath("$.nbSeances").value(0))
                .andExpect(jsonPath("$.premiereSeance").isEmpty())
                .andExpect(jsonPath("$.derniereSeance").isEmpty());
    }

    @Test
    void le_31_decembre_23h30_utc_est_le_1er_janvier_a_tunis() throws Exception {
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecCreee(kine, pec(patient, "13", 1));
        seanceEffectueeAvecPec(kine, patient, pec, "2027-01-01", "00:30"); // 00:30 locale = 31 décembre 23:30Z
        assertThat(proprietaire().queryForObject("select to_char(debut at time zone 'UTC', 'YYYY-MM-DD\"T\"HH24:MI') from rendez_vous where pec_id = ?", String.class, pec))
                .isEqualTo("2026-12-31T23:30");
        memoire(kine, pec).andExpect(status().isOk()).andExpect(jsonPath("$.seances[0]").value("2027-01-01")).andExpect(jsonPath("$.premiereSeance").value("2027-01-01"));
    }

    @Test
    void la_pec_est_lisible_quel_que_soit_son_cycle() throws Exception {
        Dossier brouillon = dossier(kine, "Amel", null, false, 2, 2);
        memoire(kine, brouillon.pec()).andExpect(status().isOk()).andExpect(jsonPath("$.nbSeances").value(2));
    }

    @Test
    void la_lecture_est_auditee_avec_le_patient_sans_nom_et_n_ecrit_rien_d_autre() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        int numeros = compter("select count(*) from compteur_numerotation");
        int factures = compter("select count(*) from facture");
        int versions = compter("select coalesce(sum(version), 0) from rendez_vous");
        memoire(kine, d.pec()).andExpect(status().isOk());
        Map<String, Object> ligne = proprietaire().queryForMap("select ressource_type, ressource_id, patient_id, details::text as details from audit_log"
                + " where action = 'READ_MEMOIRE_SEANCES' and cabinet_id = ?", cabinetA.id());
        assertThat(ligne.get("ressource_type")).isEqualTo("PEC");
        assertThat(ligne.get("ressource_id")).isEqualTo(d.pec());
        assertThat(ligne.get("patient_id")).isEqualTo(d.patient());
        assertThat(String.valueOf(ligne.get("details"))).doesNotContain("Fictif").doesNotContain("Amel");
        assertThat(compter("select count(*) from compteur_numerotation")).isEqualTo(numeros);
        assertThat(compter("select count(*) from facture")).isEqualTo(factures);
        assertThat(compter("select coalesce(sum(version), 0) from rendez_vous")).isEqualTo(versions);
    }

    @Test
    void la_reponse_n_a_ni_telephone_ni_date_de_naissance_ni_affiliation_ni_nom_d_assure() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 2, 2);
        String corps = texte(memoire(kine, d.pec()).andExpect(status().isOk()));
        assertThat(corps).doesNotContain("telephone").doesNotContain("00 000 101").doesNotContain("dateNaissance").doesNotContain("affiliation")
                .doesNotContain("99000001").doesNotContain("nomAssure").doesNotContain("adresse");
    }

    @Test
    void la_secretaire_est_refusee_403_et_sans_session_401_et_rien_n_est_audite() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 2, 2);
        connecte(SECRETAIRE_A).get(PEC_API + "/" + d.pec() + "/memoire-seances").andExpect(status().isForbidden());
        client().get(PEC_API + "/" + d.pec() + "/memoire-seances").andExpect(status().isUnauthorized());
        assertThat(compterAudit(cabinetA.id(), "READ_MEMOIRE_SEANCES")).isZero();
    }

    @Test
    void principe_de_la_matrice_ajouter_la_permission_a_la_secretaire_dans_permissions_ouvre_la_route() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 2, 2);
        avecPermissionAjoutee(Role.SECRETAIRE, Permission.MEMOIRE_SEANCES_LIRE, () -> {
            connecte(SECRETAIRE_A).get(PEC_API + "/" + d.pec() + "/memoire-seances").andExpect(status().isOk());
        });
        connecte(SECRETAIRE_A).get(PEC_API + "/" + d.pec() + "/memoire-seances").andExpect(status().isForbidden());
    }

    @Test
    void une_pec_de_l_autre_cabinet_est_un_404_identique_a_un_inconnu_dans_les_deux_sens_sans_audit() throws Exception {
        Dossier a = dossier(kine, "Amel", 10, true, 2, 2);
        ClientHttp kineB = connecte(KINE_B);
        UUID patientB = patientCnam(kineB, "Hela");
        UUID pecB = pecCreee(kineB, pec(patientB, "13", 1));
        String modele = sansIdentifiants(texte(memoire(kineB, UUID.randomUUID()).andExpect(status().isNotFound())));
        assertThat(sansIdentifiants(texte(memoire(kineB, a.pec()).andExpect(status().isNotFound())))).isEqualTo(modele);
        assertThat(sansIdentifiants(texte(memoire(kine, pecB).andExpect(status().isNotFound())))).isEqualTo(modele);
        assertThat(compterAudit(cabinetA.id(), "READ_MEMOIRE_SEANCES")).isZero();
        assertThat(compterAudit(cabinetB.id(), "READ_MEMOIRE_SEANCES")).isZero();
        memoire(kine, a.pec()).andExpect(status().isOk());
        memoire(kineB, pecB).andExpect(status().isOk());
    }

    @Test
    void un_patient_archive_donne_404_sans_donnee_ni_audit() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 2, 2);
        archiver(d.patient());
        String corps = texte(memoire(kine, d.pec()).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE")));
        assertThat(corps).doesNotContain("Amel").doesNotContain("Fictif");
        assertThat(compterAudit(cabinetA.id(), "READ_MEMOIRE_SEANCES")).isZero();
    }
}
