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
}
