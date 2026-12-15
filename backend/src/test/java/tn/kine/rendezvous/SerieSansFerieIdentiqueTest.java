package tn.kine.rendezvous;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/**
 * Non-régression S3b (plan test 10) : dans un cabinet SANS jour férié, les mêmes requêtes que S3-1 et S3-2 de {@code SerieApiTest} donnent des réponses
 * identiques champ par champ à celles de S3, avec pour seule différence {@code joursFeriesSautes: []}. L'attendu est écrit EN DUR (les dates de S3-1,
 * les mêmes que {@code GenerateurSerieTest}), pas calculé par le code testé. Données FICTIVES.
 */
class SerieSansFerieIdentiqueTest extends AgendaTestBase {

    private static final ObjectMapper JSON = new ObjectMapper();
    /** Dates de S3-1 : lundi, mercredi, vendredi à 09:00 locale (08:00Z), 10 séances de 30 minutes à partir du lundi 2026-12-07. */
    private static final List<String> DEBUTS = List.of("2026-12-07T08:00:00Z", "2026-12-09T08:00:00Z", "2026-12-11T08:00:00Z", "2026-12-14T08:00:00Z",
            "2026-12-16T08:00:00Z", "2026-12-18T08:00:00Z", "2026-12-21T08:00:00Z", "2026-12-23T08:00:00Z", "2026-12-25T08:00:00Z", "2026-12-28T08:00:00Z");

    private static String fin(String debut) {
        return debut.replace(":00:00Z", ":30:00Z");
    }

    private static JsonNode arbre(String corps) throws Exception {
        return JSON.readTree(corps);
    }

    @Test
    void S3_1_simulation_identique_a_S3_avec_joursFeriesSautes_vide() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID patient = patient(sec, "Amel");
        JsonNode r = arbre(json(sec.post(SERIES + "/simulation", serie(patient, 10, LUN_MER_VEN, "09:00", "2026-12-07")).andExpect(status().isOk())));

        assertThat(noms(r)).containsExactlyInAnyOrder("praticien", "dureeMinutes", "occurrences", "nombreConflits", "joursFeriesSautes");
        assertThat(r.get("joursFeriesSautes").isArray()).isTrue();
        assertThat(r.get("joursFeriesSautes")).isEmpty();
        assertThat(r.get("dureeMinutes").asInt()).isEqualTo(30);
        assertThat(r.get("nombreConflits").asInt()).isZero();
        assertThat(r.get("praticien").get("id").asText()).isEqualTo(kineA.id().toString());
        ArrayNode occurrences = (ArrayNode) r.get("occurrences");
        assertThat(occurrences).hasSize(10);
        for (int i = 0; i < 10; i++) {
            assertThat(noms(occurrences.get(i))).containsExactlyInAnyOrder("debut", "fin", "conflit");
            assertThat(occurrences.get(i).get("debut").asText()).isEqualTo(DEBUTS.get(i));
            assertThat(occurrences.get(i).get("fin").asText()).isEqualTo(fin(DEBUTS.get(i)));
            assertThat(occurrences.get(i).get("conflit").asBoolean()).isFalse();
        }
    }

    @Test
    void S3_1_creation_identique_a_S3_avec_joursFeriesSautes_vide() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID patient = patient(sec, "Amel");
        JsonNode r = arbre(json(creerSerie(sec, serie(patient, 10, LUN_MER_VEN, "09:00", "2026-12-07")).andExpect(status().isCreated())));

        assertThat(noms(r)).containsExactlyInAnyOrder("serieId", "dureeMinutes", "rendezVous", "datesSautees", "joursFeriesSautes");
        assertThat(r.get("joursFeriesSautes")).isEmpty();
        assertThat(r.get("datesSautees")).isEmpty();
        assertThat(r.get("dureeMinutes").asInt()).isEqualTo(30);
        ArrayNode rdv = (ArrayNode) r.get("rendezVous");
        assertThat(rdv).hasSize(10);
        for (int i = 0; i < 10; i++) {
            JsonNode n = rdv.get(i);
            assertThat(noms(n)).containsExactlyInAnyOrder("id", "serieId", "patient", "praticien", "debut", "fin", "dureeMinutes", "statut", "pec", "horsAccord", "version", "encaissement");
            assertThat(n.get("debut").asText()).isEqualTo(DEBUTS.get(i));
            assertThat(n.get("fin").asText()).isEqualTo(fin(DEBUTS.get(i)));
            assertThat(n.get("dureeMinutes").asInt()).isEqualTo(30);
            assertThat(n.get("statut").asText()).isEqualTo("PLANIFIE");
            assertThat(n.get("serieId").asText()).isEqualTo(r.get("serieId").asText());
            assertThat(n.get("patient").get("id").asText()).isEqualTo(patient.toString());
            assertThat(n.get("praticien").get("id").asText()).isEqualTo(kineA.id().toString());
            assertThat(n.get("horsAccord").asBoolean()).isFalse();
            assertThat(n.get("version").asLong()).isZero();
        }
        assertThat(sql("select nombre::text from serie_seances")).isEqualTo("10");
        assertThat(sql("select details::text from audit_log where action = 'CREATE_SERIE'")).doesNotContain("joursFeriesSautes");
    }

    @Test
    void S3_2_conflit_simulation_REFUSER_et_SAUTER_identiques_a_S3_sans_ferie() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID p1 = patient(sec, "Amel");
        UUID p2 = patient(sec, "Sami");
        rendezVousUnique(sec, p2, "2026-12-09", "09:00", null); // mercredi 09:00 déjà pris, aucun férié dans ce cabinet
        JsonNode sim = arbre(json(sec.post(SERIES + "/simulation", serie(p1, 10, LUN_MER_VEN, "09:00", "2026-12-07")).andExpect(status().isOk())));
        assertThat(sim.get("nombreConflits").asInt()).isEqualTo(1);
        assertThat(sim.get("joursFeriesSautes")).isEmpty();
        List<String> enConflit = new ArrayList<>();
        sim.get("occurrences").forEach(o -> { if (o.get("conflit").asBoolean()) enConflit.add(o.get("debut").asText()); });
        assertThat(enConflit).containsExactly("2026-12-09T08:00:00Z");

        Map<String, Object> refuser = serie(p1, 10, LUN_MER_VEN, "09:00", "2026-12-07");
        refuser.put("surConflit", "REFUSER");
        JsonNode refus = arbre(json(sec.post(SERIES, refuser).andExpect(status().isConflict())));
        assertThat(refus.get("code").asText()).isEqualTo("CRENEAU_OCCUPE");
        assertThat(refus.get("conflits")).hasSize(1);
        assertThat(refus.get("conflits").get(0).get("debut").asText()).isEqualTo("2026-12-09T08:00:00Z");

        Map<String, Object> sauter = serie(p1, 10, LUN_MER_VEN, "09:00", "2026-12-07");
        sauter.put("surConflit", "SAUTER");
        JsonNode cree = arbre(json(sec.post(SERIES, sauter).andExpect(status().isCreated())));
        assertThat(cree.get("rendezVous")).hasSize(9);
        assertThat(cree.get("datesSautees")).hasSize(1);
        assertThat(cree.get("datesSautees").get(0).get("debut").asText()).isEqualTo("2026-12-09T08:00:00Z");
        assertThat(cree.get("joursFeriesSautes")).isEmpty();
    }

    private static List<String> noms(JsonNode n) {
        List<String> r = new ArrayList<>();
        n.fieldNames().forEachRemaining(r::add);
        return r;
    }

}
