package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/**
 * S6a : isolation entre cabinets (ADR-002), dans les DEUX sens, pour l'ouverture et la lecture d'un encaissement. Un identifiant d'un autre cabinet
 * répond 404, corps identique à celui d'un identifiant inexistant, et n'écrit RIEN. (La matrice des factures et avoirs est dans FactureIsolationTest.)
 */
class EncaissementIsolationTest extends FacturationTestBase {

    private ClientHttp kineA;
    private ClientHttp kineB;
    private UUID rdvA;
    private UUID rdvB;
    private UUID encA;
    private UUID encB;

    private void preparer() throws Exception {
        kineA = connecte(KINE_A);
        kineB = connecte(KINE_B);
        rdvA = seanceEffectuee(kineA, patient(kineA, "Amel"), "2026-12-07", "09:00");
        rdvB = seanceEffectuee(kineB, patient(kineB, "Hela"), "2026-12-07", "09:00");
        encA = encaissementOuvert(kineA, rdvA, 26_500L);
        encB = encaissementOuvert(kineB, rdvB, 11_500L);
    }

    @Test
    void lire_un_encaissement_de_l_autre_cabinet_404_identique_a_un_identifiant_inexistant_dans_les_deux_sens() throws Exception {
        preparer();
        String inconnu = sansIdentifiants(texte(kineB.get(ENC + "/" + UUID.randomUUID()).andExpect(status().isNotFound())));
        assertThat(sansIdentifiants(texte(kineB.get(ENC + "/" + encA).andExpect(status().isNotFound())))).isEqualTo(inconnu);
        assertThat(sansIdentifiants(texte(kineA.get(ENC + "/" + encB).andExpect(status().isNotFound())))).isEqualTo(inconnu);
        kineA.get(ENC + "/" + encA).andExpect(status().isOk());
        kineB.get(ENC + "/" + encB).andExpect(status().isOk());
        assertThat(compterAudit(cabinetA.id(), "READ_ENCAISSEMENT")).as("une seule lecture réussie dans A").isEqualTo(1);
        assertThat(compterAudit(cabinetB.id(), "READ_ENCAISSEMENT")).isEqualTo(1);
    }

    @Test
    void ouvrir_avec_un_rendez_vous_de_l_autre_cabinet_404_et_aucune_ecriture_dans_les_deux_sens() throws Exception {
        kineA = connecte(KINE_A);
        kineB = connecte(KINE_B);
        UUID rdvDeA = seanceEffectuee(kineA, patient(kineA, "Amel"), "2026-12-07", "09:00");
        UUID rdvDeB = seanceEffectuee(kineB, patient(kineB, "Hela"), "2026-12-07", "09:00");
        String inconnu = texte(ouvrir(kineB, UUID.randomUUID(), 26_500L).andExpect(status().isNotFound()));
        assertThat(texte(ouvrir(kineB, rdvDeA, 26_500L).andExpect(status().isNotFound()))).isEqualTo(inconnu);
        assertThat(texte(ouvrir(kineA, rdvDeB, 26_500L).andExpect(status().isNotFound()))).isEqualTo(inconnu);
        assertThat(compter("select count(*) from encaissement")).isZero();
        assertThat(compterAudit(cabinetA.id(), "CREATE_ENCAISSEMENT") + compterAudit(cabinetB.id(), "CREATE_ENCAISSEMENT")).isZero();
    }

    @Test
    void la_creance_d_un_cabinet_porte_son_cabinet_et_le_tarif_par_defaut_de_l_un_n_atteint_pas_l_autre() throws Exception {
        kineA = connecte(KINE_A);
        kineB = connecte(KINE_B);
        definirTarifParDefaut(kineA, 26_500);
        UUID rdvB1 = seanceEffectuee(kineB, patient(kineB, "Hela"), "2026-12-07", "09:00");
        ouvrir(kineB, rdvB1, null).andExpect(status().isBadRequest()); // B n'a aucun défaut : le défaut de A ne fuit pas
        UUID rdvA1 = seanceEffectuee(kineA, patient(kineA, "Amel"), "2026-12-07", "09:00");
        UUID enc = encaissementOuvert(kineA, rdvA1, null);
        assertThat(proprietaire().queryForObject("select cabinet_id from encaissement where id = ?", UUID.class, enc)).isEqualTo(cabinetA.id());
    }

    @Test
    void le_journal_de_l_autre_cabinet_ne_contient_ni_ligne_ni_libelle_de_ce_cabinet() throws Exception {
        preparer();
        String journalB = texte(kineB.get("/api/v1/audit-logs?size=100").andExpect(status().isOk()));
        assertThat(journalB).doesNotContain(encA.toString()).doesNotContain("Amel");
        assertThat(texte(kineA.get("/api/v1/audit-logs?size=100").andExpect(status().isOk()))).doesNotContain(encB.toString()).doesNotContain("Hela");
    }

    @Test
    void une_cle_etrangere_composite_refuse_un_encaissement_qui_croise_les_cabinets_en_sql() throws Exception {
        preparer();
        UUID patientDeB = proprietaire().queryForObject("select patient_id from rendez_vous where id = ?", UUID.class, rdvB);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> proprietaire().update("insert into encaissement (id, cabinet_id, rendez_vous_id, patient_id,"
                + " hors_accord, tarif_total_millimes, part_cnam_millimes, reste_a_charge_millimes, statut) values (?, ?, ?, ?, false, 1000, 0, 1000, 'OUVERTE')",
                UUID.randomUUID(), cabinetA.id(), UUID.randomUUID(), patientDeB)).hasMessageContaining("fk_encaissement_rdv");
        assertThat(Map.of("a", encA, "b", encB)).hasSize(2);
    }
}
