package tn.kine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import tn.kine.support.AbstractApiTest;

/** Test de contrat (ADR-008) : springdoc contre docs/architecture/openapi.yaml, périmètre S1 (v0.2) : chemins, méthodes, propriétés, required, nullable. */
class ContratOpenApiTest extends AbstractApiTest {

    static final List<String> SCHEMAS_S1 = List.of("LoginRequest", "ChangerMotDePasse", "Moi", "Utilisateur",
            "CreerUtilisateur", "ModifierUtilisateur", "AuditLog", "PageAuditLog", "ConfigPublique");

    static Set<String> noms(JsonNode n) {
        Set<String> r = new TreeSet<>();
        if (n != null) n.fieldNames().forEachRemaining(r::add);
        return r;
    }

    static Set<String> valeurs(JsonNode tableau) {
        Set<String> r = new TreeSet<>();
        if (tableau != null) tableau.forEach(n -> r.add(n.asText()));
        return r;
    }

    static Set<String> nullables(JsonNode proprietes) {
        Set<String> r = new TreeSet<>();
        if (proprietes != null) {
            proprietes.fields().forEachRemaining(e -> {
                if (e.getValue().path("nullable").asBoolean(false)) r.add(e.getKey());
            });
        }
        return r;
    }

    @Test
    void chemins_methodes_et_schemas_S1_conformes_au_contrat() throws Exception {
        JsonNode contrat = new YAMLMapper().readTree(Files.readString(Path.of("../docs/architecture/openapi.yaml")));
        String corps = connecte("kine.a@a.example.test").get("/v3/api-docs").andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode genere = new ObjectMapper().readTree(corps);

        List<String> ecarts = new ArrayList<>();
        for (String chemin : noms(contrat.get("paths"))) {
            if (!(chemin.startsWith("/config") || chemin.startsWith("/auth") || chemin.startsWith("/utilisateurs") || chemin.startsWith("/audit-logs"))) continue;
            JsonNode attendu = contrat.get("paths").get(chemin);
            JsonNode reel = genere.get("paths").get("/api/v1" + chemin);
            if (reel == null) { ecarts.add("chemin manquant " + chemin); continue; }
            Set<String> methodesAttendues = noms(attendu);
            methodesAttendues.removeIf(m -> m.equals("parameters"));
            Set<String> methodesReelles = noms(reel);
            if (!methodesAttendues.equals(methodesReelles)) ecarts.add(chemin + " méthodes " + methodesReelles + " au lieu de " + methodesAttendues);
            for (String m : methodesAttendues) {
                if (reel.get(m) == null) continue;
                for (String code : noms(attendu.get(m).get("responses"))) {
                    if (List.of("401", "403", "429").contains(code)) continue; // posés par la sécurité ou le reverse proxy (429), pas par le contrôleur
                    if (reel.get(m).get("responses").get(code) == null) {
                        // les codes d'erreur de validation/404 sont gérés par le handler global, non déclarés par springdoc
                        if (!List.of("400", "404", "409").contains(code)) ecarts.add(chemin + " " + m + " réponse " + code + " absente");
                    }
                }
            }
        }
        for (String schema : SCHEMAS_S1) {
            JsonNode attendu = contrat.get("components").get("schemas").get(schema);
            JsonNode reel = genere.get("components").get("schemas").get(schema);
            if (reel == null) { ecarts.add("schéma manquant " + schema); continue; }
            if (!noms(attendu.get("properties")).equals(noms(reel.get("properties")))) {
                ecarts.add("schéma " + schema + " propriétés " + noms(reel.get("properties")) + " au lieu de " + noms(attendu.get("properties")));
            }
            Set<String> requisAttendus = valeurs(attendu.get("required"));
            Set<String> requisReels = valeurs(reel.get("required"));
            if (!requisAttendus.equals(requisReels)) {
                ecarts.add("schéma " + schema + " required " + requisReels + " au lieu de " + requisAttendus);
            }
            // nullable : seulement les propriétés déclarées directement (une propriété $ref ne peut pas porter nullable en OAS 3.0)
            Set<String> nullablesAttendus = nullables(attendu.get("properties"));
            Set<String> nullablesReels = nullables(reel.get("properties"));
            if (!nullablesReels.containsAll(nullablesAttendus)) {
                Set<String> manquants = new TreeSet<>(nullablesAttendus);
                manquants.removeAll(nullablesReels);
                ecarts.add("schéma " + schema + " propriétés non nullable alors que le contrat dit nullable : " + manquants);
            }
            for (String propriete : nullablesReels) {
                if (!nullablesAttendus.contains(propriete) && attendu.get("properties").has(propriete)
                        && !attendu.get("properties").get(propriete).has("$ref")) {
                    ecarts.add("schéma " + schema + "." + propriete + " nullable dans le code mais pas dans le contrat");
                }
            }
        }
        assertThat(ecarts).as("écarts avec openapi.yaml").isEmpty();
    }
}
