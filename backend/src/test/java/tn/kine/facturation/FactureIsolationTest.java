package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/**
 * S6a T3 : isolation entre cabinets des factures et des avoirs (ADR-002), dans les DEUX sens : 404 identique à un identifiant inexistant et AUCUNE
 * écriture (ni facture, ni numéro consommé, ni audit). Suites de numéros indépendantes par cabinet ; la levée du mode essai d'un cabinet est sans effet
 * sur l'autre. Données fictives.
 */
class FactureIsolationTest extends FacturationTestBase {

    private ClientHttp clientA;
    private ClientHttp clientB;
    private UUID encA;
    private UUID encB;
    private String factureA;
    private String factureB;

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        clientA = connecte(KINE_A);
        clientB = connecte(KINE_B);
        encA = encaissementHorsCnam(clientA, "Amel", "2026-12-07", "09:00", 26_500);
        encB = encaissementHorsCnam(clientB, "Hela", "2026-12-07", "09:00", 11_500);
        factureA = lire(emettreFacture(clientA, encA).andExpect(status().isCreated()), "$.id");
        factureB = lire(emettreFacture(clientB, encB).andExpect(status().isCreated()), "$.id");
    }

    private String inconnu(ClientHttp c, String methode, String suffixe) throws Exception {
        UUID id = UUID.randomUUID();
        return sansIdentifiants(texte(methode.equals("GET") ? c.get(FACTURES + "/" + id + suffixe).andExpect(status().isNotFound())
                : c.post(FACTURES + "/" + id + suffixe, java.util.Map.of("motif", "AUTRE")).andExpect(status().isNotFound())));
    }

    @Test
    void lire_une_facture_de_l_autre_cabinet_404_identique_a_un_inconnu_dans_les_deux_sens() throws Exception {
        String modele = inconnu(clientB, "GET", "");
        assertThat(sansIdentifiants(texte(clientB.get(FACTURES + "/" + factureA).andExpect(status().isNotFound())))).isEqualTo(modele);
        assertThat(sansIdentifiants(texte(clientA.get(FACTURES + "/" + factureB).andExpect(status().isNotFound())))).isEqualTo(modele);
        clientA.get(FACTURES + "/" + factureA).andExpect(status().isOk());
        clientB.get(FACTURES + "/" + factureB).andExpect(status().isOk());
        assertThat(compterAudit(cabinetA.id(), "READ_FACTURE")).isEqualTo(1);
        assertThat(compterAudit(cabinetB.id(), "READ_FACTURE")).isEqualTo(1);
    }

    @Test
    void emettre_sur_un_encaissement_de_l_autre_cabinet_404_et_aucune_ecriture_dans_les_deux_sens() throws Exception {
        int factures = compter("select count(*) from facture");
        int numeros = compter("select sum(dernier_numero) from compteur_numerotation");
        int audits = compterAudit(cabinetA.id(), "CREATE_FACTURE") + compterAudit(cabinetB.id(), "CREATE_FACTURE");
        String modele = sansIdentifiants(texte(emettreFacture(clientB, UUID.randomUUID()).andExpect(status().isNotFound())));
        assertThat(sansIdentifiants(texte(emettreFacture(clientB, encA).andExpect(status().isNotFound())))).isEqualTo(modele);
        assertThat(sansIdentifiants(texte(emettreFacture(clientA, encB).andExpect(status().isNotFound())))).isEqualTo(modele);
        assertThat(compter("select count(*) from facture")).isEqualTo(factures);
        assertThat(compter("select sum(dernier_numero) from compteur_numerotation")).as("aucun numéro consommé").isEqualTo(numeros);
        assertThat(compterAudit(cabinetA.id(), "CREATE_FACTURE") + compterAudit(cabinetB.id(), "CREATE_FACTURE")).isEqualTo(audits);
    }

    @Test
    void emettre_un_avoir_sur_une_facture_de_l_autre_cabinet_404_et_la_facture_reste_emise_dans_les_deux_sens() throws Exception {
        String modele = inconnu(clientB, "POST", "/avoir");
        assertThat(sansIdentifiants(texte(avoir(clientB, UUID.fromString(factureA), "AUTRE").andExpect(status().isNotFound())))).isEqualTo(modele);
        assertThat(sansIdentifiants(texte(avoir(clientA, UUID.fromString(factureB), "AUTRE").andExpect(status().isNotFound())))).isEqualTo(modele);
        assertThat(compter("select count(*) from facture where type = 'AVOIR'")).isZero();
        assertThat(compter("select count(*) from facture where statut = 'ANNULEE'")).isZero();
        assertThat(compterAudit(cabinetA.id(), "CREATE_AVOIR") + compterAudit(cabinetB.id(), "CREATE_AVOIR")).isZero();
    }

    @Test
    void les_suites_de_numeros_sont_independantes_par_cabinet() throws Exception {
        // A et B ont chacun émis leur première facture : numéro 1 des deux côtés
        assertThat(numeros(cabinetA.id(), true, "FACTURE")).containsExactly(1);
        assertThat(numeros(cabinetB.id(), true, "FACTURE")).containsExactly(1);
        UUID enc2 = encaissementHorsCnam(clientA, "Sami", "2026-12-09", "09:00", 26_500);
        emettreFacture(clientA, enc2).andExpect(jsonPath("$.numeroAffiche").value("E-0002/2026"));
        assertThat(numeros(cabinetB.id(), true, "FACTURE")).containsExactly(1);
        assertThat(compter("select count(*) from compteur_numerotation where cabinet_id = ?", cabinetB.id())).isEqualTo(1);
    }

    @Test
    void la_validation_du_comptable_d_un_cabinet_est_sans_effet_sur_l_autre() throws Exception {
        leverModeEssai(cabinetA.id());
        UUID enc2 = encaissementHorsCnam(clientA, "Sami", "2026-12-09", "09:00", 26_500);
        emettreFacture(clientA, enc2).andExpect(jsonPath("$.essai").value(false)).andExpect(jsonPath("$.numeroAffiche").value("0001/2026"));
        UUID encB2 = encaissementHorsCnam(clientB, "Nour", "2026-12-09", "09:00", 26_500);
        emettreFacture(clientB, encB2).andExpect(jsonPath("$.essai").value(true)).andExpect(jsonPath("$.numeroAffiche").value("E-0002/2026"));
    }

    @Test
    void les_cles_composites_refusent_une_facture_qui_croise_les_cabinets_en_sql() throws Exception {
        UUID patientB = proprietaire().queryForObject("select patient_id from encaissement where id = ?", UUID.class, encB);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> proprietaire().update("insert into facture (id, cabinet_id, type, essai, annee, numero, date_emission,"
                + " patient_id, encaissement_id, statut, taux_tva_bp, total_ttc_millimes, total_ht_millimes, total_tva_millimes, date_prestation, client_nom,"
                + " emetteur_nom, cree_par) values (?, ?, 'FACTURE', true, 2026, 99, DATE '2026-12-07', ?, ?, 'ANNULEE', 700, 1000, 935, 65, DATE '2026-12-07', 'x', 'y', ?)",
                UUID.randomUUID(), cabinetA.id(), patientB, encB, kineA.id())).hasMessageContaining("fk_facture_encaissement");
    }

    @Test
    void le_journal_de_l_autre_cabinet_ne_contient_ni_facture_ni_libelle_de_ce_cabinet() throws Exception {
        String journalB = texte(clientB.get("/api/v1/audit-logs?size=100").andExpect(status().isOk()));
        assertThat(journalB).doesNotContain(factureA).doesNotContain(encA.toString()).doesNotContain("Amel");
        String journalA = texte(clientA.get("/api/v1/audit-logs?size=100").andExpect(status().isOk()));
        assertThat(journalA).doesNotContain(factureB).doesNotContain(encB.toString()).doesNotContain("Hela");
    }
}
