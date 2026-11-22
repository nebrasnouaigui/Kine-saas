package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/**
 * S6a T9 : matrice d'isolation du lot 2 (ADR-002), dans les DEUX sens. Un identifiant d'un autre cabinet répond 404, corps identique à celui d'un identifiant
 * inexistant, et n'écrit RIEN (comparaison SQL avant et après). Listes, caisse, solde et journal sans trace de l'autre cabinet ; compteurs de reçus et mode
 * essai indépendants par cabinet. (Les factures et avoirs sont dans FactureIsolationTest, l'ouverture et la lecture dans EncaissementIsolationTest.)
 */
class PaiementIsolationTest extends FacturationTestBase {

    private ClientHttp kineA;
    private ClientHttp kineB;
    private UUID encA;
    private UUID encB;
    private UUID paiementA;
    private UUID paiementB;
    private UUID recuA;
    private UUID recuB;
    private UUID patientA;

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kineA = connecte(KINE_A);
        kineB = connecte(KINE_B);
        encA = encaissementAvecPec(kineA, "Amel", "2026-12-07", "09:00", 26_500);
        encB = encaissementAvecPec(kineB, "Hela", "2026-12-07", "09:00", 26_500);
        var rA = payer(kineA, encA, 10_000, "ESPECES").andExpect(status().isCreated());
        var rB = payer(kineB, encB, 5_000, "CHEQUE").andExpect(status().isCreated());
        paiementA = idDuPaiement(rA);
        paiementB = idDuPaiement(rB);
        recuA = UUID.fromString(lire(rA, "$.recu.id"));
        recuB = UUID.fromString(lire(rB, "$.recu.id"));
        patientA = proprietaire().queryForObject("select patient_id from encaissement where id = ?", UUID.class, encA);
    }

    private String instantane() {
        return String.valueOf(proprietaire().queryForList("select e.id, e.version, e.statut, e.reste_a_charge_millimes, e.tarif_total_millimes, e.part_cnam_millimes from encaissement e order by e.id"))
                + proprietaire().queryForList("select id, type, montant_millimes, mode, date_paiement from paiement_patient order by id")
                + proprietaire().queryForList("select id, statut, numero from recu order by id")
                + proprietaire().queryForList("select type, cle, dernier_numero from compteur_numerotation order by cabinet_id, type, cle")
                + compter("select count(*) from audit_log");
    }

    @Test
    void les_routes_a_identifiant_repondent_404_identique_a_un_identifiant_inexistant_sans_rien_ecrire_dans_les_deux_sens() throws Exception {
        String avant = instantane();
        // chaque route est comparée à SON PROPRE identifiant inexistant (le champ instance reprend l'URL demandée)
        // cabinet B vise les ressources de A
        memeReponse(payer(kineB, encA, 1_000, "ESPECES", versionEncaissement(encA)), payer(kineB, UUID.randomUUID(), 1_000, "ESPECES", 0));
        memeReponse(corriger(kineB, encA), c(kineB, UUID.randomUUID()));
        memeReponse(annulerPaiement(kineB, paiementA), annulerPaiement(kineB, UUID.randomUUID()));
        memeReponse(kineB.get(RECUS + "/" + recuA), kineB.get(RECUS + "/" + UUID.randomUUID()));
        memeReponse(emettreFacture(kineB, encA), emettreFacture(kineB, UUID.randomUUID()));
        // cabinet A vise les ressources de B
        memeReponse(payer(kineA, encB, 1_000, "ESPECES", versionEncaissement(encB)), payer(kineA, UUID.randomUUID(), 1_000, "ESPECES", 0));
        memeReponse(corriger(kineA, encB), c(kineA, UUID.randomUUID()));
        memeReponse(annulerPaiement(kineA, paiementB), annulerPaiement(kineA, UUID.randomUUID()));
        memeReponse(kineA.get(RECUS + "/" + recuB), kineA.get(RECUS + "/" + UUID.randomUUID()));

        assertThat(instantane()).as("aucune écriture, aucun audit").isEqualTo(avant);
    }

    private static void memeReponse(org.springframework.test.web.servlet.ResultActions reel, org.springframework.test.web.servlet.ResultActions inconnu) throws Exception {
        String attendu = sansIdentifiants(texte(inconnu.andExpect(status().isNotFound())));
        assertThat(sansIdentifiants(texte(reel.andExpect(status().isNotFound())))).isEqualTo(attendu);
    }

    private org.springframework.test.web.servlet.ResultActions c(ClientHttp c, UUID enc) throws Exception {
        return c.post(ENC + "/" + enc + "/corriger", Map.of("version", 0));
    }

    private org.springframework.test.web.servlet.ResultActions corriger(ClientHttp c, UUID enc) throws Exception {
        return c.post(ENC + "/" + enc + "/corriger", Map.of("version", versionEncaissement(enc)));
    }

    @Test
    void les_ressources_propres_restent_lisibles_et_le_recu_de_chaque_cabinet_porte_son_propre_patient() throws Exception {
        kineA.get(RECUS + "/" + recuA).andExpect(status().isOk()).andExpect(jsonPath("$.patient.prenom").value("Amel"));
        kineB.get(RECUS + "/" + recuB).andExpect(status().isOk()).andExpect(jsonPath("$.patient.prenom").value("Hela"));
    }

    @Test
    void les_impayes_la_caisse_et_le_solde_d_un_cabinet_ne_contiennent_rien_de_l_autre() throws Exception {
        String impayesB = texte(kineB.get(ENC).andExpect(status().isOk()));
        assertThat(impayesB).doesNotContain(encA.toString()).doesNotContain("Amel");
        kineB.get(ENC).andExpect(jsonPath("$.totalElements").value(1));
        String caisseB = texte(kineB.get(CAISSE + "?date=2026-12-07").andExpect(status().isOk()));
        assertThat(caisseB).doesNotContain(paiementA.toString()).doesNotContain("Amel");
        kineB.get(CAISSE + "?date=2026-12-07").andExpect(jsonPath("$.totalGeneralMillimes").value(5_000)).andExpect(jsonPath("$.lignes.length()").value(1));
        kineA.get(CAISSE + "?date=2026-12-07").andExpect(jsonPath("$.totalGeneralMillimes").value(10_000));
        // le solde d'un patient de A demandé par B : 404 identique à un inconnu, rien d'audité dans B
        String inconnu = sansIdentifiants(texte(kineB.get("/api/v1/patients/" + UUID.randomUUID() + "/solde").andExpect(status().isNotFound())));
        assertThat(sansIdentifiants(texte(kineB.get("/api/v1/patients/" + patientA + "/solde").andExpect(status().isNotFound())))).isEqualTo(inconnu);
        assertThat(compterAudit(cabinetB.id(), "READ_ENCAISSEMENT")).isZero();
    }

    @Test
    void le_journal_de_b_ne_contient_aucun_libelle_ni_ligne_de_a() throws Exception {
        kineA.get(ENC + "/" + encA).andExpect(status().isOk());
        String journalB = texte(kineB.get("/api/v1/audit-logs?size=100").andExpect(status().isOk()));
        assertThat(journalB).doesNotContain("Amel").doesNotContain(encA.toString()).doesNotContain(paiementA.toString());
        for (UUID id : idsAudit(cabinetA.id())) assertThat(journalB).doesNotContain(id.toString());
    }

    @Test
    void les_compteurs_de_recus_sont_independants_par_cabinet_et_la_validation_d_un_cabinet_ne_leve_pas_le_mode_essai_de_l_autre() throws Exception {
        assertThat(proprietaire().queryForList("select cabinet_id::text || ':' || dernier_numero from compteur_numerotation where type = 'RECU' order by 1", String.class))
                .containsExactlyInAnyOrder(cabinetA.id() + ":1", cabinetB.id() + ":1");
        payer(kineA, encA, 5_000, "ESPECES").andExpect(status().isCreated()).andExpect(jsonPath("$.recu.numeroAffiche").value("R-0002/2026"));
        payer(kineB, encB, 5_000, "ESPECES").andExpect(status().isCreated()).andExpect(jsonPath("$.recu.numeroAffiche").value("R-0002/2026"));

        leverModeEssai(cabinetA.id());
        UUID hA = encaissementHorsCnam(kineA, "Sami", "2026-12-09", "09:00", 11_500);
        UUID hB = encaissementHorsCnam(kineB, "Nour", "2026-12-09", "09:00", 11_500);
        payer(kineA, hA, 11_500, "ESPECES").andExpect(status().isCreated()).andExpect(jsonPath("$.facture.essai").value(false)).andExpect(jsonPath("$.facture.numeroAffiche").value("0001/2026"));
        payer(kineB, hB, 11_500, "ESPECES").andExpect(status().isCreated()).andExpect(jsonPath("$.facture.essai").value(true)).andExpect(jsonPath("$.facture.numeroAffiche").value("E-0001/2026"));
    }

    @Test
    void les_cles_composites_refusent_en_sql_un_paiement_ou_un_recu_qui_vise_une_ressource_d_un_autre_cabinet() {
        UUID creeParA = cabinetUtilisateurA();
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> proprietaire().update(
                "insert into paiement_patient (id, cabinet_id, encaissement_id, type, montant_millimes, mode, date_paiement, cree_par)"
                        + " values (gen_random_uuid(), ?, ?, 'PAIEMENT', 1, 'ESPECES', DATE '2026-12-07', ?)", cabinetB.id(), encA, creeParA))
                .hasMessageContaining("fk_paiement_encaissement");
        UUID sansRecu = UUID.randomUUID();
        proprietaire().update("insert into paiement_patient (id, cabinet_id, encaissement_id, type, montant_millimes, mode, date_paiement, cree_par)"
                + " values (?, ?, ?, 'PAIEMENT', 1, 'ESPECES', DATE '2026-12-07', ?)", sansRecu, cabinetA.id(), encA, creeParA);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> proprietaire().update(
                "insert into recu (id, cabinet_id, paiement_id, annee, numero, statut) values (gen_random_uuid(), ?, ?, 2026, 99, 'EMIS')", cabinetB.id(), sansRecu))
                .hasMessageContaining("fk_recu_paiement");
    }

    private UUID cabinetUtilisateurA() {
        return proprietaire().queryForObject("select id from utilisateur where cabinet_id = ? limit 1", UUID.class, cabinetA.id());
    }

    @Test
    void listes_des_deux_cabinets_aucune_fuite_dans_les_deux_sens() throws Exception {
        List<String> idsB = proprietaire().queryForList("select id::text from paiement_patient where cabinet_id = ?", String.class, cabinetB.id());
        String caisseA = texte(kineA.get(CAISSE + "?date=2026-12-07").andExpect(status().isOk()));
        for (String id : idsB) assertThat(caisseA).doesNotContain(id);
        assertThat(texte(kineA.get(ENC).andExpect(status().isOk()))).doesNotContain(encB.toString());
    }
}
