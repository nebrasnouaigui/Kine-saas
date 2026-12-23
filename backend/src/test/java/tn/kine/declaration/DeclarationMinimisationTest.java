package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
 * S7a (L1.16) : aucune donnée de santé inutile dans une réponse de déclaration (ni téléphone, ni date de naissance, ni adresse, ni n° d'affiliation, ni nom de l'assuré :
 * seul le nom copié sur la facture) ; réponses {@code Cache-Control: no-store} ; aucun log ne contient de nom, de téléphone, d'affiliation ni de montant isolé.
 * Le patient est créé avec des valeurs RARES pour qu'une fuite soit détectable, et la facture est celle de l'API réelle (mode essai levé).
 */
class DeclarationMinimisationTest extends DeclarationTestBase {

    private static final long TARIF = 11_517;
    private static final long TOTAL = 10 * TARIF;

    private ClientHttp kine;
    private UUID facture;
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
        facture = facturePecGeneree(kine, pec);
        declaration = declarationCreee(kine, "13");
    }

    private List<ResultActions> toutesLesRoutes() throws Exception {
        List<ResultActions> r = new ArrayList<>();
        r.add(creerDeclaration(kine, "13"));
        r.add(kine.get(DECLARATIONS));
        r.add(detail(kine, declaration));
        r.add(changerBureau(kine, declaration, "13"));
        r.add(aDeclarer(kine));
        r.add(resumeADeclarer(kine));
        r.add(proposees(kine, declaration));
        r.add(ajouter(kine, declaration, facture));
        r.add(detail(kine, declaration));
        r.add(retirer(kine, declaration, facture));
        return r;
    }

    @Test
    void chaque_route_repond_no_store() throws Exception {
        for (ResultActions r : toutesLesRoutes()) {
            r.andExpect(status().is2xxSuccessful());
            assertThat(r.andReturn().getResponse().getHeader("Cache-Control")).contains("no-store");
        }
    }

    @Test
    void aucune_reponse_ne_porte_telephone_naissance_adresse_affiliation_ni_nom_de_l_assure() throws Exception {
        ajouter(kine, declaration, facture).andExpect(status().isOk());
        List<String> corps = new ArrayList<>();
        corps.add(texte(detail(kine, declaration)));
        corps.add(texte(kine.get(DECLARATIONS)));
        corps.add(texte(aDeclarer(kine)));
        corps.add(texte(resumeADeclarer(kine)));
        corps.add(texte(retirer(kine, declaration, facture)));
        corps.add(texte(proposees(kine, declaration)));
        corps.add(texte(ajouter(kine, declaration, facture)));
        for (String c : corps) {
            assertThat(c).doesNotContain("00 000 101").doesNotContain("99000001").doesNotContain("1971-03-04").doesNotContain("Rue Rare").doesNotContain("Rarissime")
                    .doesNotContain("telephone").doesNotContain("dateNaissance").doesNotContain("affiliation").doesNotContain("adresse").doesNotContain("numeroPiece");
        }
        // le nom copié sur la facture est, lui, bien présent dans le détail (c'est l'identification de la ligne)
        assertThat(corps.get(0)).contains("Zorglub");
    }

    @Test
    void aucun_log_ne_contient_nom_telephone_affiliation_ni_montant() throws Exception {
        CalculFacture.Ventilation v = CalculFacture.depuisTtc(Millimes.de(TOTAL), 700);
        List<String> logs = capturerLogs(() -> {
            for (ResultActions r : toutesLesRoutes()) r.andReturn();
            detail(kine, UUID.randomUUID()).andExpect(status().isNotFound());
            connecte(SECRETAIRE_A).get(DECLARATIONS).andExpect(status().isForbidden());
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
    void les_vues_et_les_objets_de_transfert_ne_revelent_rien_dans_to_string() throws Exception {
        ajouter(kine, declaration, facture).andExpect(status().isOk());
        String corps = texte(detail(kine, declaration));
        com.fasterxml.jackson.databind.JsonNode ligne = new com.fasterxml.jackson.databind.ObjectMapper().readTree(corps).get("lignes").get(0);
        assertThat(ligne.get("clientNom").asText()).contains("Zorglub");
        tn.kine.declaration.service.VuesDeclaration.LigneVue vue = new tn.kine.declaration.service.VuesDeclaration.LigneVue(UUID.randomUUID(), "0001/2026",
                java.time.LocalDate.parse("2026-12-07"), "Zorglub Quenelle", UUID.randomUUID(), "13/2026/0001", "13", 10, java.time.LocalDate.parse("2026-11-20"),
                java.time.LocalDate.parse("2026-12-11"), 3, 115_170);
        assertThat(vue.toString()).doesNotContain("Zorglub").doesNotContain("115170").doesNotContain("115_170");
    }
}
