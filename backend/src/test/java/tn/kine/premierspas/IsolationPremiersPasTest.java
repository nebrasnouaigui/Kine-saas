package tn.kine.premierspas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.kine.facturation.FacturationTestBase;
import tn.kine.support.ClientHttp;

/**
 * S-UI-4a B3 : isolation des deux cabinets (ADR-002) pour les premiers pas. Comptages ET préférence ne se croisent jamais. Le test de sonde générique
 * ({@code TenantIdIsolationTest}) travaille sur une table de sonde, pas sur les tables métier : ce n'est pas le bon endroit, d'où ce test dédié.
 */
class IsolationPremiersPasTest extends FacturationTestBase {

    private static final String GET = "/api/v1/moi/premiers-pas";
    private static final String PUT = "/api/v1/moi/premiers-pas/masquage";

    private ClientHttp kineDeA;
    private ClientHttp kineDeB;

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kineDeA = connecte(KINE_A);
        kineDeB = connecte(KINE_B);
    }

    @Test
    void les_cinq_etapes_faites_dans_A_restent_a_0_sur_5_dans_B() throws Exception {
        definirTarifParDefaut(kineDeA, 26_500);
        UUID enc = encaissementAvecPec(kineDeA, "Amel", "2026-12-07", "09:00", 26_500);
        payer(kineDeA, enc, 10_000, "ESPECES").andExpect(status().isCreated());
        creerSerie(kineDeA, serie(patient(kineDeA, "Hela"), 3, LUN_MER_VEN, "11:00", "2026-12-08")).andExpect(status().isCreated());

        kineDeA.get(GET).andExpect(jsonPath("$.faites").value(5));
        kineDeB.get(GET).andExpect(status().isOk()).andExpect(jsonPath("$.faites").value(0)).andExpect(jsonPath("$.total").value(5))
                .andExpect(jsonPath("$.masquee").value(false));
    }

    @Test
    void chaque_comptage_est_filtre_par_cabinet_un_seul_patient_dans_B_ne_fait_que_cette_etape() throws Exception {
        UUID enc = encaissementAvecPec(kineDeA, "Amel", "2026-12-07", "09:00", 26_500);
        payer(kineDeA, enc, 10_000, "ESPECES").andExpect(status().isCreated());
        patient(kineDeB, "Sami");

        String corps = texte(kineDeB.get(GET).andExpect(status().isOk()).andExpect(jsonPath("$.faites").value(1)));
        assertThat(com.jayway.jsonpath.JsonPath.<java.util.List<String>>read(corps, "$.etapes[?(@.fait==true)].code")).containsExactly("PREMIER_PATIENT");
    }

    @Test
    void la_fin_de_checklist_d_un_cabinet_ne_masque_pas_celle_de_l_autre() throws Exception {
        definirTarifParDefaut(kineDeA, 26_500);
        UUID enc = encaissementAvecPec(kineDeA, "Amel", "2026-12-07", "09:00", 26_500);
        payer(kineDeA, enc, 10_000, "ESPECES").andExpect(status().isCreated());
        kineDeA.get(GET).andExpect(jsonPath("$.masquee").value(false));
        kineDeA.get(GET).andExpect(jsonPath("$.masquee").value(true));

        kineDeB.get(GET).andExpect(jsonPath("$.masquee").value(false));
    }

    @Test
    void la_preference_de_A_n_est_ni_vue_ni_modifiee_par_B_et_inversement() throws Exception {
        kineDeA.put(PUT, Map.of("masquee", true)).andExpect(status().isOk());
        kineDeB.get(GET).andExpect(jsonPath("$.masquee").value(false));

        kineDeB.put(PUT, Map.of("masquee", true)).andExpect(status().isOk());
        kineDeB.put(PUT, Map.of("masquee", false)).andExpect(status().isOk());
        kineDeA.get(GET).andExpect(jsonPath("$.masquee").value(true));

        assertThat(compter("select count(*) from onboarding_utilisateur where cabinet_id = ? and utilisateur_id = ? and checklist_masquee_le is not null",
                cabinetA.id(), kineA.id())).isEqualTo(1);
        assertThat(compter("select count(*) from onboarding_utilisateur where cabinet_id = ? and utilisateur_id = ? and checklist_masquee_le is null",
                cabinetB.id(), kineB.id())).isEqualTo(1);
    }

    @Test
    void chaque_ligne_est_rattachee_au_cabinet_de_son_utilisateur() throws Exception {
        kineDeA.put(PUT, Map.of("masquee", true)).andExpect(status().isOk());
        kineDeB.put(PUT, Map.of("masquee", true)).andExpect(status().isOk());
        connecte(SECRETAIRE_A).put(PUT, Map.of("masquee", true)).andExpect(status().isOk());
        assertThat(compter("select count(*) from onboarding_utilisateur o join utilisateur u on u.id = o.utilisateur_id and u.cabinet_id = o.cabinet_id"))
                .isEqualTo(3);
        assertThat(compter("select count(*) from onboarding_utilisateur")).isEqualTo(3);
    }
}
