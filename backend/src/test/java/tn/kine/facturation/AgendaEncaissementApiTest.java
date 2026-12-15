package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManagerFactory;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import tn.kine.support.ClientHttp;

/**
 * S-UI-3b, D-120 : {@code GET /rendez-vous} expose, par séance, un champ ADDITIF {@code encaissement { statut, soldeMillimes }} (AUCUN, PARTIEL, SOLDE),
 * absent sans créance ouverte. Pas de requête par ligne, mêmes permissions que l'agenda. Données fictives.
 */
class AgendaEncaissementApiTest extends FacturationTestBase {

    @Autowired EntityManagerFactory emf;

    private ClientHttp kine;

    @BeforeEach
    void connecterKine() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kine = connecte(KINE_A);
    }

    private String agenda(ClientHttp c) throws Exception {
        return texte(liste(c, "2026-12-01", "2026-12-31").andExpect(status().isOk()));
    }

    private Object champ(String corps, UUID rdv, String chemin) {
        List<Object> r = JsonPath.read(corps, "$[?(@.id=='" + rdv + "')]" + chemin);
        return r.isEmpty() ? null : r.get(0);
    }

    @Test
    void une_seance_non_effectuee_ou_sans_creance_n_a_pas_de_champ_encaissement() throws Exception {
        UUID planifiee = rendezVousUnique(kine, patient(kine, "Amel"), "2026-12-07", "09:00", null);
        UUID effectueeSansCreance = seanceEffectuee(kine, patient(kine, "Hela"), "2026-12-08", "09:00");
        String corps = agenda(kine);
        assertThat(JsonPath.<List<Object>>read(corps, "$[?(@.id=='" + planifiee + "')].encaissement")).containsOnlyNulls();
        assertThat(JsonPath.<List<Object>>read(corps, "$[?(@.id=='" + effectueeSansCreance + "')].encaissement")).containsOnlyNulls();
    }

    @Test
    void ouverte_puis_partiel_puis_solde_avec_le_solde_en_millimes_entiers() throws Exception {
        UUID rdv = seanceEffectuee(kine, patient(kine, "Amel"), "2026-12-07", "09:00");
        UUID enc = encaissementOuvert(kine, rdv, 26_500L);
        liste(kine, "2026-12-01", "2026-12-31").andExpect(jsonPath("$[0].encaissement.statut").value("AUCUN"))
                .andExpect(jsonPath("$[0].encaissement.soldeMillimes").value(26_500));
        payer(kine, enc, 10_000, "ESPECES").andExpect(status().isCreated());
        liste(kine, "2026-12-01", "2026-12-31").andExpect(jsonPath("$[0].encaissement.statut").value("PARTIEL"))
                .andExpect(jsonPath("$[0].encaissement.soldeMillimes").value(16_500));
        payer(kine, enc, 16_500, "ESPECES").andExpect(status().isCreated());
        liste(kine, "2026-12-01", "2026-12-31").andExpect(jsonPath("$[0].encaissement.statut").value("SOLDE"))
                .andExpect(jsonPath("$[0].encaissement.soldeMillimes").value(0));
    }

    @Test
    void un_paiement_annule_ramene_le_statut_a_aucun() throws Exception {
        UUID rdv = seanceEffectuee(kine, patient(kine, "Amel"), "2026-12-07", "09:00");
        UUID enc = encaissementOuvert(kine, rdv, 11_500L);
        UUID paiement = idDuPaiement(payer(kine, enc, 11_500, "ESPECES").andExpect(status().isCreated()));
        liste(kine, "2026-12-01", "2026-12-31").andExpect(jsonPath("$[0].encaissement.statut").value("SOLDE"));
        annulerPaiement(kine, paiement).andExpect(status().is2xxSuccessful());
        liste(kine, "2026-12-01", "2026-12-31").andExpect(jsonPath("$[0].encaissement.statut").value("AUCUN"))
                .andExpect(jsonPath("$[0].encaissement.soldeMillimes").value(11_500));
    }

    @Test
    void une_creance_abandonnee_n_est_pas_exposee() throws Exception {
        UUID rdv = seanceEffectuee(kine, patient(kine, "Amel"), "2026-12-07", "09:00");
        encaissementOuvert(kine, rdv, 11_500L);
        statut(kine, rdv, "PLANIFIE", false).andExpect(status().isOk()); // quitte EFFECTUE sans paiement : la créance est abandonnée
        assertThat(JsonPath.<List<Object>>read(agenda(kine), "$[?(@.id=='" + rdv + "')].encaissement")).containsOnlyNulls();
    }

    @Test
    void le_champ_ne_contient_que_statut_et_solde() throws Exception {
        UUID rdv = seanceEffectuee(kine, patient(kine, "Amel"), "2026-12-07", "09:00");
        encaissementOuvert(kine, rdv, 11_500L);
        String corps = agenda(kine);
        assertThat(JsonPath.<java.util.Map<String, Object>>read(corps, "$[0].encaissement").keySet()).containsExactlyInAnyOrder("statut", "soldeMillimes");
        assertThat(champ(corps, rdv, ".encaissement.soldeMillimes")).isInstanceOf(Integer.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {SECRETAIRE_A, KINE_A})
    void la_secretaire_voit_le_champ_comme_l_agenda(String compte) throws Exception {
        UUID rdv = seanceEffectuee(kine, patient(kine, "Amel"), "2026-12-07", "09:00");
        encaissementOuvert(kine, rdv, 11_500L);
        liste(connecte(compte), "2026-12-01", "2026-12-31").andExpect(jsonPath("$[0].encaissement.statut").value("AUCUN"));
    }

    @Test
    void le_nombre_de_requetes_ne_depend_pas_du_nombre_de_seances_effectuees() throws Exception {
        UUID patient = patient(kine, "Amel");
        encaissementOuvert(kine, seanceEffectuee(kine, patient, "2026-12-07", "09:00"), 11_500L);
        long avec1 = requetes();
        for (int h = 10; h < 15; h++) encaissementOuvert(kine, seanceEffectuee(kine, patient, "2026-12-07", h + ":00"), 11_500L);
        assertThat(requetes()).as("6 séances encaissées coûtent autant de requêtes qu'une").isEqualTo(avec1);
    }

    private long requetes() throws Exception {
        var stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        liste(kine, "2026-12-01", "2026-12-31").andExpect(status().isOk()); // échauffement
        stats.clear();
        liste(kine, "2026-12-01", "2026-12-31").andExpect(status().isOk());
        return stats.getPrepareStatementCount();
    }

    @Test
    void isolation_l_etat_de_paiement_d_une_seance_du_cabinet_A_n_apparait_jamais_pour_B() throws Exception {
        UUID rdvA = seanceEffectuee(kine, patient(kine, "Amel"), "2026-12-07", "09:00");
        encaissementOuvert(kine, rdvA, 26_500L);
        ClientHttp b = connecte(KINE_B);
        UUID rdvB = seanceEffectuee(b, patient(b, "Hela"), "2026-12-07", "09:00");
        encaissementOuvert(b, rdvB, 11_500L);
        String corpsB = agenda(b);
        assertThat(corpsB).doesNotContain(rdvA.toString()).doesNotContain("26500");
        assertThat(JsonPath.<Integer>read(corpsB, "$[0].encaissement.soldeMillimes")).isEqualTo(11_500);
        assertThat(JsonPath.<List<Object>>read(corpsB, "$")).hasSize(1);
        assertThat(JsonPath.<Integer>read(agenda(kine), "$[0].encaissement.soldeMillimes")).isEqualTo(26_500);
    }
}
