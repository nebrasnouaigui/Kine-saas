package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.commun.montant.Millimes;
import tn.kine.facturation.service.CalculFacture;
import tn.kine.support.ClientHttp;

/**
 * S7a T6 et T4/T5 (L2.6, L1.16) : les données des documents imprimés ont les MÊMES totaux que l'écran, ne portent NI téléphone, NI date de naissance, NI adresse, NI n° d'affiliation,
 * NI nom de l'assuré, et aucune mention « compatible CNAM » ni « accepté » ; chaque route de transition ou d'impression répond {@code Cache-Control: no-store} ; aucun log ne contient de nom,
 * de téléphone, d'affiliation ni de montant isolé. Le patient a des valeurs RARES pour qu'une fuite soit détectable ; facture et PEC de l'API réelle.
 */
class DeclarationImprimableDonneesTest extends DeclarationTestBase {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final long TARIF = 11_517;
    private static final long TOTAL = 10 * TARIF;

    private ClientHttp kine;
    private UUID declaration;

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        leverModeEssai(cabinetA.id());
        kine = connecte(KINE_A);
        UUID patient = creer(kine, avec(corps("Zorglub", "Quenelle", "00 000 101"), "numeroAffiliation", "99000001/12", "typeAssure", "ASSURE_PRINCIPAL",
                "dateNaissance", "1971-03-04", "adresse", "Rue Rare 7, Ville Fictive"));
        Map<String, Object> corpsPec = pec(patient);
        corpsPec.put("tarifCnamMillimes", TARIF);
        corpsPec.put("nomAssure", "Assure Rarissime");
        UUID pec = pecCreee(kine, corpsPec);
        accord(kine, pec, "ACCORDEE", 10).andExpect(status().isOk());
        confirmer(kine, pec).andExpect(status().isOk());
        effectuer(kine, serieAvecPec(kine, patient, pec, 10), 10);
        UUID facture = facturePecGeneree(kine, pec);
        declaration = declarationCreee(kine, "13");
        ajouter(kine, declaration, facture).andExpect(status().isOk());
    }

    private static void sansDonneeInutile(String corps) {
        assertThat(corps).doesNotContain("00 000 101").doesNotContain("99000001").doesNotContain("1971-03-04").doesNotContain("Rue Rare").doesNotContain("Rarissime")
                .doesNotContain("telephone").doesNotContain("dateNaissance").doesNotContain("affiliation").doesNotContain("adresse").doesNotContain("numeroPiece")
                .doesNotContain("nomAssure");
        assertThat(corps.toLowerCase()).doesNotContain("compatible").doesNotContain("accepté").doesNotContain("acceptee").doesNotContain("remboursé");
    }

    @Test
    void les_documents_en_lot_ont_les_memes_totaux_que_l_ecran_et_aucune_donnee_inutile() throws Exception {
        confirmerDeclaration(kine, declaration).andExpect(status().isOk());
        String ecran = texte(detail(kine, declaration).andExpect(status().isOk()));
        String factures = texte(facturesImprimables(kine, declaration).andExpect(status().isOk()));
        String memoires = texte(memoiresSeances(kine, declaration).andExpect(status().isOk()));
        sansDonneeInutile(ecran);
        sansDonneeInutile(factures);
        sansDonneeInutile(memoires);
        JsonNode resume = JSON.readTree(ecran).get("resume");
        for (String doc : List.of(factures, memoires)) assertThat(JSON.readTree(doc).get("declaration").get("resume")).as("mêmes totaux que l'écran").isEqualTo(resume);
        JsonNode facture = JSON.readTree(factures).get("factures").get(0);
        assertThat(facture.get("totalTtcMillimes").asLong()).isEqualTo(resume.get("totalTtcMillimes").asLong()).isEqualTo(TOTAL);
        assertThat(facture.get("totalHtMillimes").asLong()).isEqualTo(resume.get("totalHtMillimes").asLong());
        assertThat(facture.get("totalTvaMillimes").asLong()).isEqualTo(resume.get("totalTvaMillimes").asLong());
        // le document nomme le client (identification de la facture) : seul identifiant de personne présent
        assertThat(facture.get("clientNom").asText()).contains("Zorglub");
        assertThat(JSON.readTree(memoires).get("memoires").get(0).get("patient").get("nom").asText()).isEqualTo("Zorglub");
    }

    private List<ResultActions> toutesLesRoutesDuLot2() throws Exception {
        List<ResultActions> r = new ArrayList<>();
        r.add(facturesImprimables(kine, declaration)); // brouillon : lisible
        r.add(memoiresSeances(kine, declaration));
        r.add(confirmerDeclaration(kine, declaration));
        r.add(facturesImprimables(kine, declaration));
        r.add(deposer(kine, declaration, "2026-12-07"));
        r.add(memoiresSeances(kine, declaration));
        r.add(cloturer(kine, declaration));
        return r;
    }

    @Test
    void chaque_route_de_transition_et_d_impression_repond_no_store() throws Exception {
        for (ResultActions r : toutesLesRoutesDuLot2()) {
            r.andExpect(status().isOk());
            assertThat(r.andReturn().getResponse().getHeader("Cache-Control")).contains("no-store");
        }
    }

    @Test
    void les_reponses_de_transition_ne_portent_aucune_donnee_inutile() throws Exception {
        for (ResultActions r : toutesLesRoutesDuLot2()) sansDonneeInutile(texte(r));
    }

    @Test
    void aucun_log_ne_contient_nom_telephone_affiliation_ni_montant() throws Exception {
        CalculFacture.Ventilation v = CalculFacture.depuisTtc(Millimes.de(TOTAL), 700);
        List<String> logs = capturerLogs(() -> {
            for (ResultActions r : toutesLesRoutesDuLot2()) r.andReturn();
            confirmerDeclaration(kine, UUID.randomUUID()).andExpect(status().isNotFound());
            deposer(kine, declaration, "2999-01-01").andExpect(status().isConflict());
            connecte(SECRETAIRE_A).get(DECLARATIONS + "/" + declaration + "/factures-imprimables").andExpect(status().isForbidden());
        });
        assertThat(logs).isNotEmpty();
        for (String ligne : logs) {
            assertThat(ligne).doesNotContain("Zorglub").doesNotContain("Quenelle").doesNotContain("00 000 101").doesNotContain("99000001").doesNotContain("Rarissime");
            assertSansMontant(ligne, TOTAL);
            assertSansMontant(ligne, v.ht().valeur());
            assertSansMontant(ligne, v.tva().valeur());
        }
    }

    @Test
    void le_journal_d_audit_des_transitions_et_des_lots_ne_contient_aucune_donnee_de_sante() throws Exception {
        for (ResultActions r : toutesLesRoutesDuLot2()) r.andReturn();
        assertThat(proprietaire().queryForObject("select count(*) from audit_log where cabinet_id = ? and (details::text ilike '%Zorglub%' or details::text ilike '%Quenelle%'"
                + " or details::text like '%00 000 101%' or details::text like '%99000001%' or details::text ilike '%Rarissime%' or details::text like '%1971%')",
                Integer.class, cabinetA.id())).isZero();
    }
}
