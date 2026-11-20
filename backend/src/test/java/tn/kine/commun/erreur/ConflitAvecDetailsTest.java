package tn.kine.commun.erreur;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.kine.commun.erreur.Exceptions.ConflitAvecDetails;

/** 409 avec extensions à la racine du problem+json, et mappage de l'unicité SQL en 409 sans fuite du message SQL. Faux contrôleur. */
class ConflitAvecDetailsTest {

    @RestController
    static class FauxControleur {
        @GetMapping("/faux/doublon")
        String doublon() {
            throw new ConflitAvecDetails("DOUBLON_PATIENT", Map.of("champsEnDoublon", List.of("PIECE"),
                    "patientsExistants", List.of(Map.of("id", "00000000-0000-0000-0000-000000000001"))));
        }

        @GetMapping("/faux/unicite")
        String unicite() {
            throw new DataIntegrityViolationException("could not execute statement; duplicate key value violates unique constraint secret_idx",
                    new SQLException("ERREUR: la valeur d'une clé dupliquée viole la contrainte unique secret_idx Detail: Key (x)=(valeur-sensible)", "23505"));
        }

        @GetMapping("/faux/cle-etrangere")
        String cleEtrangere() {
            throw new DataIntegrityViolationException("violates foreign key constraint secret_fk (valeur-sensible)",
                    new SQLException("violates foreign key constraint secret_fk (valeur-sensible)", "23503"));
        }
    }

    private MockMvc mvc;

    @BeforeEach
    void preparer() {
        mvc = MockMvcBuilders.standaloneSetup(new FauxControleur()).setControllerAdvice(new ApiExceptionHandler()).build();
    }

    @Test
    void les_extensions_sont_a_la_racine_du_probleme() throws Exception {
        mvc.perform(get("/faux/doublon").accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.code").value("DOUBLON_PATIENT"))
                .andExpect(jsonPath("$.type").value("urn:kine:erreur:DOUBLON_PATIENT"))
                .andExpect(jsonPath("$.champsEnDoublon[0]").value("PIECE"))
                .andExpect(jsonPath("$.patientsExistants[0].id").value("00000000-0000-0000-0000-000000000001"));
    }

    @Test
    void une_violation_d_unicite_donne_409_sans_message_sql() throws Exception {
        mvc.perform(get("/faux/unicite").accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLIT_UNICITE"))
                .andExpect(content().string(not(containsString("secret_idx"))))
                .andExpect(content().string(not(containsString("valeur-sensible"))));
    }

    @Test
    void les_autres_violations_d_integrite_restent_une_erreur_interne_sans_fuite() throws Exception {
        mvc.perform(get("/faux/cle-etrangere").accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("ERREUR_INTERNE"))
                .andExpect(content().string(not(containsString("secret_fk"))))
                .andExpect(content().string(not(containsString("valeur-sensible"))));
    }
}
