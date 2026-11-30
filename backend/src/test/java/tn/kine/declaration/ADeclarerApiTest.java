package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/**
 * S7a T2 (L1.2, L1.8 à L1.11) : « À déclarer » = les factures CNAM réelles, émises, non annulées, qui ne figurent dans aucune déclaration active ; regroupées par bureau puis
 * numéro ; alerte quand la dernière séance date de PLUS de N jours du JOUR DU CABINET (30 et 31 jours testés) ; la facture d'essai, l'avoir, la facture annulée et la facture hors
 * CNAM ne sont jamais proposés ; le seuil modifié recalcule sans rien écrire sur les factures. Les factures sont insérées en SQL (dates et montants maîtrisés). Données fictives.
 */
class ADeclarerApiTest extends DeclarationTestBase {

    private ClientHttp kine;
    private UUID patient;
    private FactureSql ancienne;
    private FactureSql recente;
    private FactureSql autreBureau;

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        leverModeEssai(cabinetA.id());
        kine = connecte(KINE_A);
        patient = patientDe(kine, "Amel");
        // dernière séance : 36 jours, 6 jours et 2 jours avant le 2026-12-07
        ancienne = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-11-01"));
        recente = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        autreBureau = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "99", LocalDate.parse("2026-12-05"));
    }

    private List<String> numeros(String json) {
        return com.jayway.jsonpath.JsonPath.read(json, "$.items[*].numeroAffiche");
    }

    @Test
    void les_factures_proposees_sont_triees_par_bureau_puis_numero_et_portent_leur_anciennete_et_l_alerte() throws Exception {
        aDeclarer(kine).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.seuilJours").value(30)).andExpect(jsonPath("$.modeEssai").value(false)).andExpect(jsonPath("$.nbEssaiIgnorees").value(0))
                .andExpect(jsonPath("$.tronque").value(false)).andExpect(jsonPath("$.nbAutreBureau").value(nullValue()))
                .andExpect(jsonPath("$.items", hasSize(3)))
                .andExpect(jsonPath("$.items[0].factureId").value(ancienne.id().toString())).andExpect(jsonPath("$.items[0].numeroAffiche").value("0001/2026"))
                .andExpect(jsonPath("$.items[0].dateEmission").value("2026-12-07")).andExpect(jsonPath("$.items[0].clientNom").value("Fictif Amel"))
                .andExpect(jsonPath("$.items[0].pecId").value(ancienne.pec().toString())).andExpect(jsonPath("$.items[0].pecCode").value("13/2026/0101"))
                .andExpect(jsonPath("$.items[0].bureauCnam").value("13")).andExpect(jsonPath("$.items[0].nbSeances").value(10))
                .andExpect(jsonPath("$.items[0].datePremiereSeance").value("2026-10-12")).andExpect(jsonPath("$.items[0].dateDerniereSeance").value("2026-11-01"))
                .andExpect(jsonPath("$.items[0].frequenceParSemaine").value(3)).andExpect(jsonPath("$.items[0].totalTtcMillimes").value(115_000))
                .andExpect(jsonPath("$.items[0].ancienneteJours").value(36)).andExpect(jsonPath("$.items[0].enAlerte").value(true))
                .andExpect(jsonPath("$.items[0].autreBureau").doesNotExist())
                .andExpect(jsonPath("$.items[1].factureId").value(recente.id().toString())).andExpect(jsonPath("$.items[1].ancienneteJours").value(6))
                .andExpect(jsonPath("$.items[1].enAlerte").value(false))
                .andExpect(jsonPath("$.items[2].factureId").value(autreBureau.id().toString())).andExpect(jsonPath("$.items[2].bureauCnam").value("99"));
    }

    @Test
    void ni_la_facture_d_essai_ni_l_avoir_ni_la_facture_annulee_ni_la_facture_hors_cnam_ne_sont_proposes() throws Exception {
        FactureSql essai = factureCnam(cabinetA.id(), kineA.id(), patient, "Amel", "13", true, LocalDate.parse("2026-11-01"), 115_000, 107_477, 7_523);
        FactureSql origine = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-11-01"));
        UUID avoir = avoirSql(cabinetA.id(), kineA.id(), origine, false); // l'origine passe à ANNULEE
        UUID encaissement = encaissementHorsCnam(kine, "Sami", "2026-12-07", "10:00", 26_500);
        emettreFacture(kine, encaissement).andExpect(status().is2xxSuccessful()); // facture de séance réelle (mode essai levé) : hors CNAM
        UUID horsCnam = proprietaire().queryForObject("select id from facture where cabinet_id = ? and pec_id is null", UUID.class, cabinetA.id());

        String corps = texte(aDeclarer(kine).andExpect(status().isOk()).andExpect(jsonPath("$.nbEssaiIgnorees").value(1)));
        List<String> ids = com.jayway.jsonpath.JsonPath.read(corps, "$.items[*].factureId");
        assertThat(ids).containsExactlyInAnyOrder(ancienne.id().toString(), recente.id().toString(), autreBureau.id().toString())
                .doesNotContain(essai.id().toString(), origine.id().toString(), avoir.toString(), horsCnam.toString());
        resumeADeclarer(kine).andExpect(status().isOk()).andExpect(jsonPath("$.nbADeclarer").value(3));
    }

    @Test
    void le_resume_donne_les_comptes_de_la_pastille_sans_ecrire_au_journal() throws Exception {
        int avant = compter("select count(*) from audit_log where action <> 'LOGIN'");
        resumeADeclarer(kine).andExpect(status().isOk()).andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.seuilJours").value(30)).andExpect(jsonPath("$.nbADeclarer").value(3)).andExpect(jsonPath("$.nbEnAlerte").value(1))
                .andExpect(jsonPath("$.modeEssai").value(false));
        assertThat(compter("select count(*) from audit_log where action <> 'LOGIN'")).as("la pastille n'est pas auditée (des nombres seuls)").isEqualTo(avant);
    }

    @Test
    void la_liste_ecrit_une_ligne_list_a_declarer_sans_nom_ni_patient() throws Exception {
        aDeclarer(kine).andExpect(status().isOk());
        assertThat(compterAudit(cabinetA.id(), "LIST_A_DECLARER")).isEqualTo(1);
        assertThat(proprietaire().queryForObject("select details->>'nbItems' from audit_log where action = 'LIST_A_DECLARER'", String.class)).isEqualTo("3");
        assertThat(proprietaire().queryForObject("select count(*) from audit_log where action = 'LIST_A_DECLARER' and (patient_id is not null or details::text ilike '%Amel%'"
                + " or details::text ilike '%Fictif%')", Integer.class)).isZero();
    }

    // ------------------------------------------------------------------------------------------------------------------------------- alerte (H7a-9)

    @Test
    void a_30_jours_pas_d_alerte_a_31_jours_alerte_au_jour_du_cabinet_hypothese_a_confirmer() throws Exception {
        // dernière séance de « recente » : 2026-12-01. 30 jours après : 2026-12-31 ; 31 jours après : 2027-01-01 (jour du cabinet)
        fixer(Instant.parse("2026-12-31T10:00:00Z"));
        aDeclarer(kine).andExpect(status().isOk()).andExpect(jsonPath("$.items[1].factureId").value(recente.id().toString()))
                .andExpect(jsonPath("$.items[1].ancienneteJours").value(30)).andExpect(jsonPath("$.items[1].enAlerte").value(false));
        fixer(Instant.parse("2027-01-01T10:00:00Z"));
        aDeclarer(kine).andExpect(status().isOk()).andExpect(jsonPath("$.items[1].ancienneteJours").value(31)).andExpect(jsonPath("$.items[1].enAlerte").value(true));
    }

    @Test
    void le_jour_est_celui_du_cabinet_et_non_celui_d_utc() throws Exception {
        // 2026-12-31T23:30Z = 2027-01-01 00:30 à Tunis : l'ancienneté est déjà de 31 jours
        fixer(Instant.parse("2026-12-31T23:30:00Z"));
        aDeclarer(kine).andExpect(status().isOk()).andExpect(jsonPath("$.items[1].ancienneteJours").value(31)).andExpect(jsonPath("$.items[1].enAlerte").value(true));
        resumeADeclarer(kine).andExpect(status().isOk()).andExpect(jsonPath("$.nbEnAlerte").value(2)); // 61 et 31 jours ; la troisième (27 jours) non
    }

    @Test
    void le_seuil_modifie_recalcule_l_alerte_sans_rien_ecrire_sur_les_factures() throws Exception {
        String avant = proprietaire().queryForObject("select md5(string_agg(f::text, ',' order by f.id)) from facture f", String.class);
        resumeADeclarer(kine).andExpect(jsonPath("$.nbEnAlerte").value(1));
        kine.patch(PARAMETRES, Map.of("seuilAlerteDeclarationJours", 7)).andExpect(status().isOk());
        resumeADeclarer(kine).andExpect(status().isOk()).andExpect(jsonPath("$.seuilJours").value(7)).andExpect(jsonPath("$.nbEnAlerte").value(1)); // 36, 6 et 2 jours : 36 seulement
        aDeclarer(kine).andExpect(jsonPath("$.seuilJours").value(7)).andExpect(jsonPath("$.items[1].enAlerte").value(false));
        kine.patch(PARAMETRES, Map.of("seuilAlerteDeclarationJours", 365)).andExpect(status().isOk());
        resumeADeclarer(kine).andExpect(jsonPath("$.nbEnAlerte").value(0));
        String apres = proprietaire().queryForObject("select md5(string_agg(f::text, ',' order by f.id)) from facture f", String.class);
        assertThat(apres).as("aucune facture n'a été touchée par le changement de seuil").isEqualTo(avant);
    }

    // ------------------------------------------------------------------------------------------------------------------------------- états vides et borne

    @Test
    void sans_facture_la_liste_est_vide_et_le_mode_essai_est_dit() throws Exception {
        ClientHttp kineB = connecte(KINE_B); // le cabinet B n'a aucune ligne de levée du mode essai ni aucune facture
        aDeclarer(kineB).andExpect(status().isOk()).andExpect(jsonPath("$.items", empty())).andExpect(jsonPath("$.modeEssai").value(true))
                .andExpect(jsonPath("$.nbEssaiIgnorees").value(0)).andExpect(jsonPath("$.tronque").value(false)).andExpect(jsonPath("$.seuilJours").value(30));
        resumeADeclarer(kineB).andExpect(status().isOk()).andExpect(jsonPath("$.nbADeclarer").value(0)).andExpect(jsonPath("$.nbEnAlerte").value(0))
                .andExpect(jsonPath("$.modeEssai").value(true));
    }

    @Test
    void au_dela_de_500_factures_la_liste_est_tronquee_et_le_resume_compte_tout() throws Exception {
        for (int i = 0; i < 498; i++) factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01")); // 3 + 498 = 501
        aDeclarer(kine).andExpect(status().isOk()).andExpect(jsonPath("$.tronque").value(true)).andExpect(jsonPath("$.items", hasSize(500)));
        resumeADeclarer(kine).andExpect(jsonPath("$.nbADeclarer").value(501));
    }

    // ------------------------------------------------------------------------------------------------------------------------------- propositions d'un brouillon

    @Test
    void les_propositions_d_un_brouillon_sont_celles_de_son_bureau_et_comptent_les_autres() throws Exception {
        UUID d13 = declarationCreee(kine, "13");
        proposees(kine, d13).andExpect(status().isOk()).andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.items", hasSize(2))).andExpect(jsonPath("$.items[0].factureId").value(ancienne.id().toString()))
                .andExpect(jsonPath("$.items[1].factureId").value(recente.id().toString())).andExpect(jsonPath("$.nbAutreBureau").value(1))
                .andExpect(jsonPath("$.items[0].autreBureau").doesNotExist()).andExpect(jsonPath("$.seuilJours").value(30)).andExpect(jsonPath("$.modeEssai").value(false));
        UUID d99 = declarationCreee(kine, "99");
        proposees(kine, d99).andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(1))).andExpect(jsonPath("$.nbAutreBureau").value(2));
        assertThat(compterAudit(cabinetA.id(), "LIST_A_DECLARER")).isEqualTo(2);
        proposees(kine, UUID.randomUUID()).andExpect(status().isNotFound());
    }
}
