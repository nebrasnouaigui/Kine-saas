package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/**
 * S7a T3 (L1.3, L1.4, plan 5.1 et 7.1) : ajouter des factures à un brouillon. Atomique (tout ou rien), de 1 à 50 par appel, 200 au plus par déclaration. ORDRE des refus fixé :
 * 404, DECLARATION_FIGEE, puis pour chaque facture dans l'ordre de la requête FACTURE_HORS_CNAM, FACTURE_NON_DECLARABLE (AVOIR puis ANNULEE), FACTURE_ESSAI_NON_DECLARABLE,
 * FACTURE_DEJA_DECLAREE, BUREAU_DIFFERENT, enfin DECLARATION_PLEINE. Une facture d'essai, un avoir ou une facture hors CNAM ne se déclare JAMAIS (service ; la base le refuse
 * aussi, voir MigrationLiensTest). Données fictives ; factures en SQL (dates, montants, bureau maîtrisés).
 */
class AjoutFacturesApiTest extends DeclarationTestBase {

    private ClientHttp kine;
    private UUID patient;
    private UUID declaration;
    private FactureSql f1;
    private FactureSql f2;

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        leverModeEssai(cabinetA.id());
        kine = connecte(KINE_A);
        patient = patientDe(kine, "Amel");
        f1 = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        f2 = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-02"));
        declaration = declarationCreee(kine, "13");
    }

    private void refus(org.springframework.test.web.servlet.ResultActions r, String code) throws Exception {
        r.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(code));
        assertThat(liensActifs(declaration)).as("un refus n'écrit aucun lien").isZero();
        assertThat(compter("select count(*) from declaration_facture")).isZero();
    }

    // ------------------------------------------------------------------------------------------------------------------------------- succès et totaux

    @Test
    void ajouter_deux_factures_donne_leurs_lignes_triees_et_le_resume_230_000_214_954_15_046() throws Exception {
        ajouter(kine, declaration, f2.id(), f1.id()).andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("BROUILLON")).andExpect(jsonPath("$.lignes", hasSize(2)))
                .andExpect(jsonPath("$.lignes[0].factureId").value(f1.id().toString())).andExpect(jsonPath("$.lignes[0].numeroAffiche").value("0001/2026"))
                .andExpect(jsonPath("$.lignes[0].clientNom").value("Fictif Amel")).andExpect(jsonPath("$.lignes[0].pecCode").value("13/2026/0101"))
                .andExpect(jsonPath("$.lignes[0].bureauCnam").value("13")).andExpect(jsonPath("$.lignes[0].nbSeances").value(10))
                .andExpect(jsonPath("$.lignes[0].frequenceParSemaine").value(3)).andExpect(jsonPath("$.lignes[0].totalTtcMillimes").value(115_000))
                .andExpect(jsonPath("$.lignes[0].dateEmission").value("2026-12-07")).andExpect(jsonPath("$.lignes[0].datePremiereSeance").value("2026-11-11"))
                .andExpect(jsonPath("$.lignes[0].dateDerniereSeance").value("2026-12-01"))
                .andExpect(jsonPath("$.lignes[1].factureId").value(f2.id().toString())).andExpect(jsonPath("$.lignes[1].numeroAffiche").value("0002/2026"))
                .andExpect(jsonPath("$.resume.nbFactures").value(2)).andExpect(jsonPath("$.resume.totalTtcMillimes").value(230_000))
                .andExpect(jsonPath("$.resume.totalHtMillimes").value(214_954)).andExpect(jsonPath("$.resume.totalTvaMillimes").value(15_046));
        assertThat(liensActifs(declaration)).isEqualTo(2);
        // les factures ne sont plus « à déclarer » et la liste des déclarations compte leur nombre et leur total
        aDeclarer(kine).andExpect(jsonPath("$.items", hasSize(0)));
        kine.get(DECLARATIONS).andExpect(jsonPath("$.content[0].nbFactures").value(2)).andExpect(jsonPath("$.content[0].totalTtcMillimes").value(230_000));
        detail(kine, declaration).andExpect(jsonPath("$.resume.totalTvaMillimes").value(15_046)).andExpect(jsonPath("$.lignes", hasSize(2)));
    }

    @Test
    void les_totaux_sont_la_somme_des_factures_tva_comprise_hypothese_a_confirmer() throws Exception {
        FactureSql f3 = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-03"));
        ajouter(kine, declaration, f1.id(), f2.id(), f3.id()).andExpect(status().isOk()).andExpect(jsonPath("$.resume.totalTtcMillimes").value(345_000))
                .andExpect(jsonPath("$.resume.totalHtMillimes").value(322_431)).andExpect(jsonPath("$.resume.totalTvaMillimes").value(22_569));
    }

    @Test
    void un_doublon_dans_la_requete_est_compte_une_fois() throws Exception {
        ajouter(kine, declaration, f1.id(), f1.id()).andExpect(status().isOk()).andExpect(jsonPath("$.lignes", hasSize(1))).andExpect(jsonPath("$.resume.nbFactures").value(1));
        assertThat(compter("select count(*) from declaration_facture")).isEqualTo(1);
    }

    @Test
    void l_ajout_en_deux_temps_cumule_les_lignes() throws Exception {
        ajouter(kine, declaration, f1.id()).andExpect(status().isOk()).andExpect(jsonPath("$.lignes", hasSize(1)));
        ajouter(kine, declaration, f2.id()).andExpect(status().isOk()).andExpect(jsonPath("$.lignes", hasSize(2))).andExpect(jsonPath("$.resume.totalTtcMillimes").value(230_000));
    }

    // ------------------------------------------------------------------------------------------------------------------------------- validation

    @Test
    void factureIds_est_obligatoire_et_borne_de_1_a_50() throws Exception {
        kine.post(DECLARATIONS + "/" + declaration + "/factures", Map.of()).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("factureIds")).andExpect(jsonPath("$.errors[0].code").value("REQUIRED"));
        ajouter(kine, declaration, List.of()).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("factureIds"))
                .andExpect(jsonPath("$.errors[0].code").value("OUT_OF_RANGE"));
        List<UUID> cinquanteEtUn = new ArrayList<>();
        for (int i = 0; i < 51; i++) cinquanteEtUn.add(UUID.randomUUID());
        ajouter(kine, declaration, cinquanteEtUn).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("factureIds"))
                .andExpect(jsonPath("$.errors[0].code").value("OUT_OF_RANGE"));
        Map<String, Object> corps = new LinkedHashMap<>();
        List<String> avecNul = new ArrayList<>();
        avecNul.add(f1.id().toString());
        avecNul.add(null);
        corps.put("factureIds", avecNul);
        kine.post(DECLARATIONS + "/" + declaration + "/factures", corps).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("factureIds"));
        kine.post(DECLARATIONS + "/" + declaration + "/factures", Map.of("factureIds", List.of("pas-un-uuid"))).andExpect(status().isBadRequest());
        assertThat(compter("select count(*) from declaration_facture")).isZero();
    }

    @Test
    void cinquante_factures_a_la_fois_sont_acceptees() throws Exception {
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < 50; i++) ids.add(factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01")).id());
        ajouter(kine, declaration, ids).andExpect(status().isOk()).andExpect(jsonPath("$.resume.nbFactures").value(50)).andExpect(jsonPath("$.lignes", hasSize(50)));
    }

    // ------------------------------------------------------------------------------------------------------------------------------- 404

    @Test
    void une_facture_inconnue_ou_un_recu_repond_404_et_rien_n_est_ajoute() throws Exception {
        ajouter(kine, declaration, UUID.randomUUID()).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE"));
        UUID enc = encaissementAvecPec(kine, "Hela", "2026-12-07", "10:00", 26_500);
        UUID recu = UUID.fromString(lire(payer(kine, enc, 15_000, "ESPECES").andExpect(status().is2xxSuccessful()), "$.recu.id"));
        ajouter(kine, declaration, recu).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE"));
        ajouter(kine, declaration, enc).andExpect(status().isNotFound());
        ajouter(kine, declaration, f1.id(), UUID.randomUUID()).andExpect(status().isNotFound());
        assertThat(compter("select count(*) from declaration_facture")).as("un lot dont un identifiant est inconnu est refusé en entier").isZero();
        ajouter(kine, UUID.randomUUID(), f1.id()).andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------------------------------------------------------------------- refus, un par raison

    @Test
    void une_facture_hors_cnam_est_refusee() throws Exception {
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "10:00", 26_500);
        emettreFacture(kine, enc).andExpect(status().is2xxSuccessful());
        UUID horsCnam = proprietaire().queryForObject("select id from facture where cabinet_id = ? and pec_id is null", UUID.class, cabinetA.id());
        refus(ajouter(kine, declaration, horsCnam), "FACTURE_HORS_CNAM");
    }

    @Test
    void un_avoir_est_refuse_avec_la_raison_avoir_et_une_facture_annulee_avec_la_raison_annulee() throws Exception {
        FactureSql origine = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        UUID avoir = avoirSql(cabinetA.id(), kineA.id(), origine, false);
        refus(ajouter(kine, declaration, avoir), "FACTURE_NON_DECLARABLE");
        ajouter(kine, declaration, avoir).andExpect(jsonPath("$.raison").value("AVOIR"));
        ajouter(kine, declaration, origine.id()).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("FACTURE_NON_DECLARABLE"))
                .andExpect(jsonPath("$.raison").value("ANNULEE"));
        assertThat(compter("select count(*) from declaration_facture")).isZero();
    }

    @Test
    void une_facture_d_essai_est_refusee_meme_apres_la_levee_du_mode_essai() throws Exception {
        FactureSql essai = factureCnam(cabinetA.id(), kineA.id(), patient, "Amel", "13", true, LocalDate.parse("2026-12-01"), 115_000, 107_477, 7_523);
        refus(ajouter(kine, declaration, essai.id()), "FACTURE_ESSAI_NON_DECLARABLE"); // le mode essai est levé (preparer) : la facture, elle, reste « E- »
    }

    @Test
    void une_facture_d_essai_de_l_api_est_refusee_dans_un_cabinet_en_mode_essai() throws Exception {
        ClientHttp kineB = connecte(KINE_B);
        Dossier d = dossier(kineB, "Hela", 10, true, 10, 10);
        UUID essai = facturePecGeneree(kineB, d.pec());
        UUID declarationB = declarationCreee(kineB, "13");
        ajouter(kineB, declarationB, essai).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("FACTURE_ESSAI_NON_DECLARABLE"));
        assertThat(compter("select count(*) from declaration_facture")).isZero();
    }

    @Test
    void une_facture_deja_dans_un_brouillon_est_refusee_avec_la_raison_brouillon_et_la_declaration() throws Exception {
        UUID autre = declarationCreee(kine, "13");
        ajouter(kine, autre, f1.id()).andExpect(status().isOk());
        ajouter(kine, declaration, f1.id()).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("FACTURE_DEJA_DECLAREE"))
                .andExpect(jsonPath("$.raison").value("BROUILLON")).andExpect(jsonPath("$.declarationId").value(autre.toString()))
                .andExpect(jsonPath("$.codeAffiche").doesNotExist());
        // déjà dans CETTE déclaration : même refus
        ajouter(kine, autre, f1.id()).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("FACTURE_DEJA_DECLAREE")).andExpect(jsonPath("$.raison").value("BROUILLON"));
        assertThat(liensActifs(declaration)).isZero();
        assertThat(liensActifs(autre)).isEqualTo(1);
    }

    @Test
    void une_facture_dans_une_declaration_figee_est_refusee_avec_la_raison_figee_et_le_code() throws Exception {
        UUID confirmee = declarationSql(cabinetA.id(), kineA.id(), "13", "CONFIRMEE");
        lienSql(cabinetA.id(), kineA.id(), confirmee, f1);
        ajouter(kine, declaration, f1.id()).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("FACTURE_DEJA_DECLAREE"))
                .andExpect(jsonPath("$.raison").value("FIGEE")).andExpect(jsonPath("$.declarationId").value(confirmee.toString()))
                .andExpect(jsonPath("$.codeAffiche").value("DEC/12/2026/001"));
        assertThat(liensActifs(declaration)).isZero();
    }

    @Test
    void une_facture_d_un_autre_bureau_est_refusee_par_l_appel_direct_avec_les_deux_bureaux() throws Exception {
        FactureSql autreBureau = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "99", LocalDate.parse("2026-12-01"));
        ajouter(kine, declaration, autreBureau.id()).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("BUREAU_DIFFERENT"))
                .andExpect(jsonPath("$.bureauDeclaration").value("13")).andExpect(jsonPath("$.bureauFacture").value("99"));
        assertThat(liensActifs(declaration)).isZero();
        // la même facture dans un brouillon du bon bureau
        ajouter(kine, declarationCreee(kine, "99"), autreBureau.id()).andExpect(status().isOk());
    }

    @Test
    void la_proposition_de_l_ecran_ne_propose_jamais_une_facture_que_l_appel_direct_refuserait() throws Exception {
        FactureSql autreBureau = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "99", LocalDate.parse("2026-12-01"));
        List<String> proposees = lire(proposees(kine, declaration).andExpect(status().isOk()), "$.items[*].factureId");
        assertThat(proposees).containsExactlyInAnyOrder(f1.id().toString(), f2.id().toString()).doesNotContain(autreBureau.id().toString());
        for (String id : proposees) ajouter(kine, declaration, UUID.fromString(id)).andExpect(status().isOk()); // tout ce qui est proposé est acceptable
    }

    // ------------------------------------------------------------------------------------------------------------------------------- ordre des refus

    @Test
    void l_ordre_des_refus_est_hors_cnam_avoir_annulee_essai_deja_declaree_bureau_pleine() throws Exception {
        // avoir d'essai : AVOIR avant ESSAI
        FactureSql origineEssai = factureCnam(cabinetA.id(), kineA.id(), patient, "Amel", "13", true, LocalDate.parse("2026-12-01"), 115_000, 107_477, 7_523);
        UUID avoirEssai = avoirSql(cabinetA.id(), kineA.id(), origineEssai, true);
        ajouter(kine, declaration, avoirEssai).andExpect(jsonPath("$.code").value("FACTURE_NON_DECLARABLE")).andExpect(jsonPath("$.raison").value("AVOIR"));
        // facture d'essai annulée : ANNULEE avant ESSAI
        ajouter(kine, declaration, origineEssai.id()).andExpect(jsonPath("$.code").value("FACTURE_NON_DECLARABLE")).andExpect(jsonPath("$.raison").value("ANNULEE"));
        // facture d'essai d'un autre bureau : ESSAI avant BUREAU_DIFFERENT
        FactureSql essaiAutreBureau = factureCnam(cabinetA.id(), kineA.id(), patient, "Amel", "99", true, LocalDate.parse("2026-12-01"), 115_000, 107_477, 7_523);
        ajouter(kine, declaration, essaiAutreBureau.id()).andExpect(jsonPath("$.code").value("FACTURE_ESSAI_NON_DECLARABLE"));
        // facture déjà déclarée ailleurs ET d'un autre bureau : DEJA_DECLAREE avant BUREAU_DIFFERENT
        FactureSql autreBureau = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "99", LocalDate.parse("2026-12-01"));
        ajouter(kine, declarationCreee(kine, "99"), autreBureau.id()).andExpect(status().isOk());
        ajouter(kine, declaration, autreBureau.id()).andExpect(jsonPath("$.code").value("FACTURE_DEJA_DECLAREE"));
        assertThat(liensActifs(declaration)).isZero();
    }

    @Test
    void dans_un_lot_le_premier_refus_dans_l_ordre_de_la_requete_gagne_et_rien_n_est_ajoute() throws Exception {
        FactureSql essai = factureCnam(cabinetA.id(), kineA.id(), patient, "Amel", "13", true, LocalDate.parse("2026-12-01"), 115_000, 107_477, 7_523);
        UUID enc = encaissementHorsCnam(kine, "Sami", "2026-12-07", "10:00", 26_500);
        emettreFacture(kine, enc).andExpect(status().is2xxSuccessful());
        UUID horsCnam = proprietaire().queryForObject("select id from facture where cabinet_id = ? and pec_id is null", UUID.class, cabinetA.id());
        ajouter(kine, declaration, f1.id(), essai.id(), horsCnam).andExpect(jsonPath("$.code").value("FACTURE_ESSAI_NON_DECLARABLE"));
        ajouter(kine, declaration, f1.id(), horsCnam, essai.id()).andExpect(jsonPath("$.code").value("FACTURE_HORS_CNAM"));
        assertThat(compter("select count(*) from declaration_facture")).as("tout ou rien").isZero();
        assertThat(compterAudit(cabinetA.id(), "UPDATE_DECLARATION")).isZero();
    }

    // ------------------------------------------------------------------------------------------------------------------------------- borne de 200

    @Test
    void une_declaration_ne_depasse_pas_200_factures_plafond_inventé_a_valider() throws Exception {
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < 200; i++) ids.add(factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01")).id());
        for (int i = 0; i < 199; i++) lienSql(cabinetA.id(), kineA.id(), declaration, new FactureSql(ids.get(i), pecDe(ids.get(i)), patient, "x"));
        // 199 + 1 = 200 : accepté
        ajouter(kine, declaration, ids.get(199)).andExpect(status().isOk()).andExpect(jsonPath("$.resume.nbFactures").value(200));
        // 200 + 1 : refusé
        FactureSql de_trop = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        ajouter(kine, declaration, de_trop.id()).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DECLARATION_PLEINE"));
        assertThat(liensActifs(declaration)).isEqualTo(200);
    }

    @Test
    void un_lot_qui_ferait_depasser_200_est_refuse_en_entier() throws Exception {
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < 199; i++) ids.add(factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01")).id());
        for (UUID id : ids) lienSql(cabinetA.id(), kineA.id(), declaration, new FactureSql(id, pecDe(id), patient, "x"));
        ajouter(kine, declaration, f1.id(), f2.id()).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DECLARATION_PLEINE")); // 199 + 2 = 201
        assertThat(liensActifs(declaration)).isEqualTo(199);
    }

    private UUID pecDe(UUID facture) {
        return proprietaire().queryForObject("select pec_id from facture where id = ?", UUID.class, facture);
    }

    // ------------------------------------------------------------------------------------------------------------------------------- audit et valeurs

    @Test
    void un_brouillon_sans_code_garde_un_code_nul_apres_l_ajout() throws Exception {
        ajouter(kine, declaration, f1.id()).andExpect(status().isOk()).andExpect(jsonPath("$.code").value(nullValue())).andExpect(jsonPath("$.codeAffiche").value(nullValue()));
    }
}
