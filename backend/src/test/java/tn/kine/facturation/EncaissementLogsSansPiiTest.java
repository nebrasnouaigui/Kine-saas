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
 * S6a T9 (LogsSansPiiTest étendu au lot 2) : payer, annuler, corriger, lire le reçu, la caisse, les impayés et le solde n'écrivent AUCUN log contenant le nom du
 * patient, son téléphone ou un montant (isolé) ; une valeur rejetée (mode inconnu) n'est jamais journalisée. Données fictives rares, montants rares.
 */
class EncaissementLogsSansPiiTest extends FacturationTestBase {

    private static final long TARIF = 26_517;
    private static final long PAYE = 14_123;

    private void verifier(List<String> logs, String... interdits) {
        assertThat(logs).isNotEmpty();
        for (String ligne : logs) {
            for (String s : interdits) assertThat(ligne).doesNotContain(s);
            assertThat(ligne).doesNotContain("Zorglub").doesNotContain("Quenelle").doesNotContain("00 000 101");
            assertSansMontant(ligne, TARIF);
            assertSansMontant(ligne, PAYE);
        }
    }

    @Test
    void payer_annuler_corriger_et_toutes_les_lectures_du_lot_2_ne_journalisent_ni_nom_ni_telephone_ni_montant() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        ClientHttp kine = connecte(KINE_A);
        UUID patient = creer(kine, avec(corps("Zorglub", "Quenelle", "00 000 101"), "numeroAffiliation", "99000001/12", "typeAssure", "ASSURE_PRINCIPAL"));
        UUID pec = pecCreee(kine, pec(patient));
        UUID rdv = seanceEffectueeAvecPec(kine, patient, pec, "2026-12-07", "09:00");
        UUID enc = encaissementOuvert(kine, rdv, TARIF);
        UUID horsCnam = encaissementOuvert(kine, seanceEffectuee(kine, patient(kine, "Autre"), "2026-12-09", "09:00"), TARIF);

        verifier(capturerLogs(() -> {
            String corpsPaiement = texte(payer(kine, enc, PAYE - 5_000, "ESPECES").andExpect(status().isCreated()));
            UUID paiement = UUID.fromString(com.jayway.jsonpath.JsonPath.read(corpsPaiement, "$.paiement.id"));
            String recu = com.jayway.jsonpath.JsonPath.read(corpsPaiement, "$.recu.id");
            kine.get(RECUS + "/" + recu).andExpect(status().isOk());
            kine.get(CAISSE + "?date=2026-12-07").andExpect(status().isOk());
            kine.get(ENC + "?soldeRestant=true").andExpect(status().isOk());
            kine.get("/api/v1/patients/" + patient + "/solde").andExpect(status().isOk());
            payer(kine, enc, 1, "CARTE-REJETEE-Zq9").andExpect(status().isBadRequest());
            payer(kine, enc, PAYE * 10, "ESPECES").andExpect(status().isBadRequest());
            annulerPaiement(kine, paiement).andExpect(status().isOk());
            kine.post(ENC + "/" + enc + "/corriger", Map.of("tarifTotalMillimes", PAYE, "version", versionEncaissement(enc))).andExpect(status().isOk());
            payer(kine, horsCnam, TARIF, "VIREMENT").andExpect(status().isCreated());
            kine.post(ENC + "/" + enc + "/corriger", Map.of("version", 0)).andExpect(status().isConflict());
        }), "CARTE-REJETEE-Zq9");
    }
}
