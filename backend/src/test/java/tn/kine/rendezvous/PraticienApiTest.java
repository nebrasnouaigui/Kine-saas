package tn.kine.rendezvous;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.ClientHttp;
import tn.kine.utilisateur.service.UtilisateurInfo;

/** GET /praticiens (plan S3 test 24) et intégrité multi-praticiens (test 26). */
class PraticienApiTest extends AgendaTestBase {

    private static final String URL = "/api/v1/praticiens";

    @Test
    void S3_24_seuls_les_kines_actifs_du_cabinet_tries_par_nom_accessible_a_la_secretaire() throws Exception {
        UtilisateurInfo second = secondKineA(); // "Imaginaire Sami"
        kineInactifA();
        ResultActions r = connecte(SECRETAIRE_A).get(URL).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].nom", contains("Imaginaire", "Kine"))) // « Kine » (kine.a) après « Imaginaire »
                .andExpect(jsonPath("$[0].id").value(second.id().toString()))
                .andExpect(jsonPath("$[0].prenom").value("Sami"))
                .andExpect(jsonPath("$[1].id").value(kineA.id().toString()));
        // ni secrétaire, ni inactif, ni autre cabinet ; jamais d'e-mail ni de rôle
        assertThat(texte(r)).doesNotContain("@").doesNotContain("role").doesNotContain("Inactif").doesNotContain("Secretaire");
        connecte(KINE_A).get(URL).andExpect(jsonPath("$", hasSize(2)));
        connecte(SECRETAIRE_B).get(URL).andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].id").value(kineB.id().toString()));
    }

    @Test
    void S3_24_sans_session_401() throws Exception {
        client().get(URL).andExpect(status().isUnauthorized());
    }

    @Test
    void S3_24_la_liste_n_est_pas_auditee() throws Exception {
        connecte(SECRETAIRE_A).get(URL).andExpect(status().isOk());
        assertThat(compter("select count(*) from audit_log where action not in ('LOGIN')")).isZero();
    }

    @Test
    void S3_26_un_rendez_vous_avec_un_praticien_d_un_autre_cabinet_est_refuse_par_la_base() throws Exception {
        ClientHttp sec = connecte(SECRETAIRE_A);
        UUID patient = patient(sec, "Amel");
        assertThat(org.assertj.core.api.Assertions.catchThrowable(() -> proprietaire().update(
                "insert into rendez_vous(id, cabinet_id, patient_id, praticien_id, debut, fin, statut) values (?, ?, ?, ?, now(), now() + interval '30 minutes', 'PLANIFIE')",
                UUID.randomUUID(), cabinetA.id(), patient, kineB.id())))
                .rootCause().hasMessageContaining("fk_rdv_praticien");
    }
}
