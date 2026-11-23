package tn.kine.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;
import tn.kine.support.AbstractApiTest;
import tn.kine.support.ClientHttp;

/**
 * S6b T6 (plan section 9) : AUCUNE facture CNAM n'est préchargée (elle verrouillerait des séances d'autres scénarios de démonstration), mais le jeu de démonstration
 * permet de la générer : au moins une PEC confirmée, accordée, avec au moins 8 séances facturables ; le parcours « aperçu, génération en essai, redemande,
 * séance facturée refusée, avoir, régénération » se joue sur les données de démo. Données FICTIVES.
 */
@ActiveProfiles("demo")
class DonneesDemoFacturePecTest extends AbstractApiTest {

    private static final String MDP_DEMO = "Demo-Fictif-2026";

    @Autowired DemoDataLoader demo;

    private int compter(String sql, Object... args) {
        Integer n = proprietaire().queryForObject(sql, Integer.class, args);
        return n == null ? 0 : n;
    }

    private ClientHttp charger() throws Exception {
        horloge.fixer(instant("2026-12-02T10:30:00Z"));
        demo.charger();
        horloge.reinitialiser();
        ClientHttp kine = client();
        kine.login("kine@example.test", MDP_DEMO).andExpect(status().isOk());
        return kine;
    }

    private UUID pecGenerable(ClientHttp kine) throws Exception {
        UUID cabinet = proprietaire().queryForObject("select id from cabinet where nom = ?", UUID.class, DemoDataLoader.NOM_CABINET);
        List<UUID> pecs = proprietaire().queryForList("select id from prise_en_charge where cabinet_id = ? order by bureau_cnam, numero_ordre", UUID.class, cabinet);
        for (UUID pec : pecs) {
            String apercu = kine.get("/api/v1/pec/" + pec + "/facturation").andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            Boolean generable = JsonPath.read(apercu, "$.generable");
            Number nb = JsonPath.read(apercu, "$.seancesFacturables.length()");
            if (generable && nb.intValue() >= 8) return pec;
        }
        throw new AssertionError("aucune PEC de démonstration générable avec au moins 8 séances facturables");
    }

    @Test
    void aucune_facture_cnam_n_est_prechargee_et_une_pec_de_demo_est_generable_avec_au_moins_8_seances() throws Exception {
        ClientHttp kine = charger();
        assertThat(compter("select count(*) from facture where pec_id is not null")).isZero();
        assertThat(compter("select count(*) from facture_seance")).isZero();
        assertThat(pecGenerable(kine)).isNotNull();
    }

    @Test
    void le_parcours_de_demonstration_apercu_generation_redemande_garde_avoir_regeneration() throws Exception {
        ClientHttp kine = charger();
        UUID pec = pecGenerable(kine);
        String apercu = kine.get("/api/v1/pec/" + pec + "/facturation").andReturn().getResponse().getContentAsString();
        int nb = ((Number) JsonPath.read(apercu, "$.seancesFacturables.length()")).intValue();
        long total = ((Number) JsonPath.read(apercu, "$.totalTtcMillimes")).longValue();
        String premiere = JsonPath.read(apercu, "$.seancesFacturables[0].rendezVousId");

        // le jeu de démonstration contient déjà des factures de séance : la suite est UNIQUE, la facture CNAM prend le numéro suivant (essai, E-000n/2026)
        int dernier = compter("select coalesce(max(numero), 0) from facture where essai and annee = 2026");
        String facture = kine.post("/api/v1/pec/" + pec + "/facture", Map.of("nbSeances", nb, "totalTtcMillimes", total)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.essai").value(true)).andExpect(jsonPath("$.numero").value(dernier + 1)).andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(facture, "$.id");
        kine.post("/api/v1/pec/" + pec + "/facture", Map.of("nbSeances", nb, "totalTtcMillimes", total)).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id));

        long version = compter("select version from rendez_vous where id = ?", UUID.fromString(premiere));
        kine.put("/api/v1/rendez-vous/" + premiere + "/statut", Map.of("statut", "ABSENT", "confirmerHorsAccord", false, "version", version)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SEANCE_FACTUREE"));
        kine.post("/api/v1/factures-pec/" + id + "/avoir", Map.of("motif", "ERREUR_MONTANT")).andExpect(status().isCreated()).andExpect(jsonPath("$.numero").value(dernier + 2));
        kine.post("/api/v1/pec/" + pec + "/facture", Map.of("nbSeances", nb, "totalTtcMillimes", total)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.numero").value(dernier + 3));
        assertThat(compter("select count(*) from facture where essai and annee = 2026 and cabinet_id = (select cabinet_id from prise_en_charge where id = ?)", pec))
                .isEqualTo(dernier + 3);
    }

    @Test
    void le_cabinet_b_de_demonstration_n_a_aucune_facture_cnam() throws Exception {
        charger();
        UUID b = proprietaire().queryForObject("select id from cabinet where nom = ?", UUID.class, DemoDataLoader.NOM_CABINET_B);
        assertThat(compter("select count(*) from facture where cabinet_id = ?", b)).isZero();
    }
}
