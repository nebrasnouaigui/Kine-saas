package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/**
 * S6b lot 1 (LogsSansPiiTest étendu) : lire le mémoire de séances et l'aperçu de facturation d'une PEC n'écrit AUCUN log contenant le nom du patient, son
 * téléphone, son affiliation ou un montant (isolé), y compris pour une PEC refusée (404). Données fictives rares, montants rares.
 */
class FacturePecLogsSansPiiTest extends FacturePecTestBase {

    private static final long TARIF = 11_517;
    private static final long TOTAL = 3 * TARIF;

    @Test
    void memoire_et_apercu_ne_journalisent_ni_nom_ni_telephone_ni_affiliation_ni_montant() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        ClientHttp kine = connecte(KINE_A);
        UUID patient = creer(kine, avec(corps("Zorglub", "Quenelle", "00 000 101"), "numeroAffiliation", "99000001/12", "typeAssure", "ASSURE_PRINCIPAL"));
        Map<String, Object> corpsPec = pec(patient);
        corpsPec.put("tarifCnamMillimes", TARIF);
        UUID pec = pecCreee(kine, corpsPec);
        accord(kine, pec, "ACCORDEE", 10).andExpect(status().isOk());
        confirmer(kine, pec).andExpect(status().isOk());
        effectuer(kine, serieAvecPec(kine, patient, pec, 3), 3);
        ClientHttp secretaire = connecte(SECRETAIRE_A);

        List<String> logs = capturerLogs(() -> {
            memoire(kine, pec).andExpect(status().isOk());
            facturation(kine, pec).andExpect(status().isOk());
            memoire(kine, UUID.randomUUID()).andExpect(status().isNotFound());
            facturation(kine, UUID.randomUUID()).andExpect(status().isNotFound());
            memoire(secretaire, pec).andExpect(status().isForbidden());
            facturation(secretaire, pec).andExpect(status().isForbidden());
        });
        assertThat(logs).isNotEmpty();
        for (String ligne : logs) {
            assertThat(ligne).doesNotContain("Zorglub").doesNotContain("Quenelle").doesNotContain("00 000 101").doesNotContain("99000001");
            assertSansMontant(ligne, TARIF);
            assertSansMontant(ligne, TOTAL);
        }
    }

    /**
     * Lot 2 : génération (201, 200, 409 liste changée, 400, 404, 403), lecture, avoir (201, 409 déjà annulée, 403) et les gardes (409 séance facturée, PEC facturée) :
     * aucun log ne contient le nom, le téléphone, l'affiliation, le nom du praticien ni un montant isolé (ligne, total, HT, TVA).
     */
    @Test
    void generation_lecture_avoir_et_gardes_ne_journalisent_ni_nom_ni_telephone_ni_affiliation_ni_montant() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        ClientHttp kine = connecte(KINE_A);
        UUID patient = creer(kine, avec(corps("Zorglub", "Quenelle", "00 000 101"), "numeroAffiliation", "99000001/12", "typeAssure", "ASSURE_PRINCIPAL"));
        Map<String, Object> corpsPec = pec(patient);
        corpsPec.put("tarifCnamMillimes", TARIF);
        UUID pec = pecCreee(kine, corpsPec);
        accord(kine, pec, "ACCORDEE", 10).andExpect(status().isOk());
        confirmer(kine, pec).andExpect(status().isOk());
        List<UUID> rdvs = serieAvecPec(kine, patient, pec, 3);
        effectuer(kine, rdvs, 3);
        ClientHttp secretaire = connecte(SECRETAIRE_A);
        long ht = Math.round(TOTAL / 1.07);

        List<String> logs = capturerLogs(() -> {
            generer(kine, pec, 2, TOTAL).andExpect(status().isConflict()); // liste changée
            generer(kine, pec, null, null).andExpect(status().isBadRequest());
            generer(secretaire, pec, 3, TOTAL).andExpect(status().isForbidden());
            generer(kine, UUID.randomUUID(), 3, TOTAL).andExpect(status().isNotFound());
            UUID facture = UUID.fromString(lire(generer(kine, pec, 3, TOTAL).andExpect(status().isCreated()), "$.id"));
            generer(kine, pec, 3, TOTAL).andExpect(status().isOk());
            lireFacturePec(kine, facture).andExpect(status().isOk());
            lireFacturePec(kine, UUID.randomUUID()).andExpect(status().isNotFound());
            statut(kine, rdvs.get(0), "ABSENT", false).andExpect(status().isConflict()); // SEANCE_FACTUREE
            rouvrir(kine, pec).andExpect(status().isConflict()); // PEC_FACTUREE
            avoirPec(secretaire, facture, "AUTRE").andExpect(status().isForbidden());
            avoirPec(kine, facture, "AUTRE").andExpect(status().isCreated());
            avoirPec(kine, facture, "AUTRE").andExpect(status().isConflict());
        });
        assertThat(logs).isNotEmpty();
        for (String ligne : logs) {
            assertThat(ligne).doesNotContain("Zorglub").doesNotContain("Quenelle").doesNotContain("00 000 101").doesNotContain("99000001").doesNotContain("A Kine");
            assertSansMontant(ligne, TARIF);
            assertSansMontant(ligne, TOTAL);
            assertSansMontant(ligne, ht);
            assertSansMontant(ligne, TOTAL - ht);
        }
    }
}
