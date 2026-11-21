package tn.kine.rendezvous.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tn.kine.rendezvous.api.AgendaDtos.CreerSerie;
import tn.kine.rendezvous.api.AgendaDtos.SerieRequest;

/** S3b (plan, test 4) : {@code sauterJoursFeries} vaut vrai quand le champ est absent du JSON ; faux explicite respecté, simulation et création. */
class SerieRequestDefautTest {

    private final ObjectMapper json = new ObjectMapper().findAndRegisterModules().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    private static String corps(String complement) {
        return "{\"patientId\":\"" + UUID.randomUUID() + "\",\"nombre\":3,\"joursSemaine\":[\"MONDAY\"],\"heureDebut\":\"09:00\",\"dateDebut\":\"2026-12-07\""
                + complement + "}";
    }

    @Test
    void champ_absent_vaut_vrai_pour_la_simulation_et_la_creation() throws Exception {
        assertThat(json.readValue(corps(""), SerieRequest.class).demande().sauterJoursFeries()).isTrue();
        assertThat(json.readValue(corps(""), CreerSerie.class).demande().sauterJoursFeries()).isTrue();
    }

    @Test
    void champ_nul_vaut_vrai() throws Exception {
        assertThat(json.readValue(corps(",\"sauterJoursFeries\":null"), SerieRequest.class).demande().sauterJoursFeries()).isTrue();
    }

    @Test
    void faux_explicite_est_respecte_et_vrai_explicite_aussi() throws Exception {
        assertThat(json.readValue(corps(",\"sauterJoursFeries\":false"), SerieRequest.class).demande().sauterJoursFeries()).isFalse();
        assertThat(json.readValue(corps(",\"sauterJoursFeries\":false"), CreerSerie.class).demande().sauterJoursFeries()).isFalse();
        assertThat(json.readValue(corps(",\"sauterJoursFeries\":true"), CreerSerie.class).demande().sauterJoursFeries()).isTrue();
    }
}
