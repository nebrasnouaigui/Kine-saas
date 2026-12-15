package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManagerFactory;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import tn.kine.support.ClientHttp;

/**
 * S6a T7 (critères S6a-3, S6a-9) : liste des impayés, paginée, SANS requête par ligne ; permissions ; audit LIST_IMPAYES ; minimisation. Données fictives ;
 * l'horloge est fixée (2026-12-07 à Tunis).
 */
class ImpayesApiTest extends FacturationTestBase {

    @Autowired EntityManagerFactory emf;

    private ClientHttp kine;

    @BeforeEach
    void connecterKine() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kine = connecte(KINE_A);
    }

    private long requetes(String url) throws Exception {
        var stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        kine.get(url).andExpect(status().isOk()); // échauffement
        stats.clear();
        kine.get(url).andExpect(status().isOk());
        return stats.getPrepareStatementCount();
    }

    @Test
    void un_paiement_partiel_de_10000_sur_15000_laisse_la_seance_dans_les_impayes_avec_un_solde_de_5000_puis_elle_disparait_au_solde_nul() throws Exception {
        UUID enc = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        payer(kine, enc, 10_000, "ESPECES").andExpect(status().isCreated());
        kine.get(ENC + "?soldeRestant=true").andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.content[0].id").value(enc.toString()))
                .andExpect(jsonPath("$.content[0].soldeMillimes").value(5_000))
                .andExpect(jsonPath("$.content[0].totalPayeMillimes").value(10_000))
                .andExpect(jsonPath("$.content[0].patient.nom").value("Fictif"))
                .andExpect(jsonPath("$.content[0].paiements.length()").value(1));
        payer(kine, enc, 5_000, "CHEQUE").andExpect(status().isCreated());
        kine.get(ENC + "?soldeRestant=true").andExpect(jsonPath("$.totalElements").value(0)).andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    void sans_le_filtre_soldeRestant_toutes_les_creances_sont_listees_payees_ou_non_la_plus_recente_d_abord() throws Exception {
        UUID e1 = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        UUID e2 = encaissementHorsCnam(kine, "Sami", "2026-12-07", "10:00", 11_500);
        payer(kine, e2, 11_500, "ESPECES").andExpect(status().isCreated());
        kine.get(ENC).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(e2.toString())).andExpect(jsonPath("$.content[1].id").value(e1.toString()))
                .andExpect(jsonPath("$.content[0].soldeMillimes").value(0)).andExpect(jsonPath("$.content[1].soldeMillimes").value(15_000));
        kine.get(ENC + "?soldeRestant=false").andExpect(jsonPath("$.totalElements").value(2));
        kine.get(ENC + "?soldeRestant=true").andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].id").value(e1.toString()));
    }

    @Test
    void une_creance_sans_paiement_est_un_impaye_et_la_facture_emise_sur_demande_ne_change_pas_le_solde() throws Exception {
        UUID e = encaissementHorsCnam(kine, "Sami", "2026-12-07", "09:00", 11_500);
        emettreFacture(kine, e).andExpect(status().isCreated());
        kine.get(ENC + "?soldeRestant=true").andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].soldeMillimes").value(11_500))
                .andExpect(jsonPath("$.content[0].facture.numeroAffiche").value("E-0001/2026"));
    }

    @Test
    void un_paiement_annule_remet_la_creance_dans_les_impayes() throws Exception {
        UUID e = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        UUID p = idDuPaiement(payer(kine, e, 15_000, "ESPECES").andExpect(status().isCreated()));
        kine.get(ENC + "?soldeRestant=true").andExpect(jsonPath("$.totalElements").value(0));
        annulerPaiement(kine, p).andExpect(status().isOk());
        kine.get(ENC + "?soldeRestant=true").andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].soldeMillimes").value(15_000));
    }

    @Test
    void les_creances_abandonnees_ne_sont_pas_des_impayes() throws Exception {
        UUID e = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        proprietaire().update("update encaissement set statut = 'ABANDONNEE' where id = ?", e);
        kine.get(ENC + "?soldeRestant=true").andExpect(jsonPath("$.totalElements").value(0));
        kine.get(ENC).andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].statut").value("ABANDONNEE"));
    }

    @Test
    void le_filtre_patientId_ne_garde_que_ce_patient_et_l_audit_list_impayes_le_porte() throws Exception {
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecCreee(kine, pec(patient));
        UUID rdv = seanceEffectueeAvecPec(kine, patient, pec, "2026-12-07", "09:00");
        UUID e1 = encaissementOuvert(kine, rdv, 26_500L);
        encaissementHorsCnam(kine, "Sami", "2026-12-07", "10:00", 11_500);

        kine.get(ENC + "?soldeRestant=true&patientId=" + patient).andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].id").value(e1.toString()));
        Map<String, Object> ligne = proprietaire().queryForMap("select * from audit_log where action = 'LIST_IMPAYES' and cabinet_id = ?", cabinetA.id());
        assertThat(ligne.get("ressource_type")).isEqualTo("ENCAISSEMENT");
        assertThat(ligne.get("patient_id")).isEqualTo(patient);
        assertThat(String.valueOf(ligne.get("details"))).doesNotContain("Fictif").doesNotContain("Amel");
    }

    @Test
    void le_filtre_par_un_patient_d_un_autre_cabinet_donne_une_liste_vide_sans_distinction() throws Exception {
        UUID patientB = patient(connecte(KINE_B), "Hela");
        encaissementHorsCnam(kine, "Sami", "2026-12-07", "10:00", 11_500);
        kine.get(ENC + "?patientId=" + patientB).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0)).andExpect(jsonPath("$.content.length()").value(0));
        kine.get(ENC + "?patientId=" + UUID.randomUUID()).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void la_pagination_decoupe_la_liste_et_totalElements_compte_tout() throws Exception {
        for (int i = 0; i < 3; i++) encaissementHorsCnam(kine, "Patient" + i, String.format("2026-12-%02d", 7 + 2 * i), "09:00", 11_500);
        kine.get(ENC + "?soldeRestant=true&size=2&page=0").andExpect(jsonPath("$.content.length()").value(2)).andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.page").value(0)).andExpect(jsonPath("$.size").value(2));
        kine.get(ENC + "?soldeRestant=true&size=2&page=1").andExpect(jsonPath("$.content.length()").value(1)).andExpect(jsonPath("$.page").value(1));
        kine.get(ENC + "?soldeRestant=true&size=2&page=2").andExpect(jsonPath("$.content.length()").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {"size=0", "size=101", "page=-1", "size=abc"})
    void une_pagination_invalide_est_refusee_400(String parametre) throws Exception {
        kine.get(ENC + "?" + parametre).andExpect(status().isBadRequest());
    }

    @Test
    void le_nombre_de_requetes_ne_depend_pas_du_nombre_de_lignes_pas_de_n_plus_1() throws Exception {
        UUID e0 = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        payer(kine, e0, 5_000, "ESPECES").andExpect(status().isCreated());
        long avecUne = requetes(ENC + "?soldeRestant=true");
        for (int i = 1; i <= 5; i++) {
            UUID e = encaissementAvecPec(kine, "Patient" + i, String.format("2026-12-%02d", 7 + i), "09:00", 26_500);
            payer(kine, e, 5_000, "ESPECES").andExpect(status().isCreated());
        }
        long avecSix = requetes(ENC + "?soldeRestant=true");
        assertThat(avecSix).as("requêtes avec 6 lignes = avec 1 ligne").isEqualTo(avecUne);
    }

    @Test
    void la_secretaire_liste_les_impayes_la_reponse_ne_porte_ni_telephone_ni_date_de_naissance_et_sans_session_401() throws Exception {
        encaissementHorsCnam(kine, "Sami", "2026-12-07", "10:00", 11_500);
        String corps = texte(connecte(SECRETAIRE_A).get(ENC + "?soldeRestant=true").andExpect(status().isOk()));
        assertThat(corps).contains("Fictif").doesNotContain("telephone").doesNotContain("dateNaissance").doesNotContain("00 000 101");
        client().get(ENC + "?soldeRestant=true").andExpect(status().isUnauthorized());
    }

    @Test
    void les_impayes_d_un_cabinet_ne_contiennent_aucune_creance_d_un_autre_cabinet() throws Exception {
        encaissementHorsCnam(kine, "Sami", "2026-12-07", "10:00", 11_500);
        connecte(KINE_B).get(ENC).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void un_patient_archive_garde_sa_ligne_d_impaye_avec_un_nom_vide_le_solde_du_cabinet_reste_complet() throws Exception {
        UUID patient = patient(kine, "Sami");
        encaissementOuvert(kine, seanceEffectuee(kine, patient, "2026-12-07", "09:00"), 11_500L);
        proprietaire().update("update patient set archive_le = now() where id = ?", patient);
        kine.get(ENC + "?soldeRestant=true").andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].soldeMillimes").value(11_500))
                .andExpect(jsonPath("$.content[0].patient.nom").value("")).andExpect(jsonPath("$.content[0].patient.prenom").value(""));
    }
}
