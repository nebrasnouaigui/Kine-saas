package tn.kine.cabinet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.patient.PatientTestBase;
import tn.kine.support.ClientHttp;

/** S3b-1 critère 6 (plan test 8) : isolation entre cabinets A et B des jours fériés. Données FICTIVES. */
class JoursFeriesIsolationTest extends PatientTestBase {

    private static final String API_JF = "/api/v1/cabinet/jours-feries";

    private static String neutre(ResultActions r) throws Exception {
        return texte(r).replaceAll("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}", "<id>");
    }

    private UUID cree(ClientHttp c, String jour, String libelle) throws Exception {
        return UUID.fromString(lire(c.post(API_JF, Map.of("jour", jour, "libelle", libelle)).andExpect(status().isCreated()), "$.id"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"kine.b@b.example.test", "secretaire.b@b.example.test"})
    void B_ne_voit_aucun_ferie_de_A_et_le_delete_d_un_ferie_de_A_donne_404_identique_a_un_inconnu_sans_ecriture(String intrus) throws Exception {
        ClientHttp a = connecte("kine.a@a.example.test");
        UUID id = cree(a, "2026-12-16", "Férié fictif A");
        ClientHttp b = connecte(intrus);

        b.get(API_JF + "?from=2026-12-01&to=2026-12-31").andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        a.get(API_JF + "?from=2026-12-01&to=2026-12-31").andExpect(jsonPath("$", hasSize(1)));

        String attendu = neutre(connecte("kine.b@b.example.test").delete(API_JF + "/" + UUID.randomUUID()).andExpect(status().isNotFound()));
        ClientHttp kineB = connecte("kine.b@b.example.test");
        assertThat(neutre(kineB.delete(API_JF + "/" + id).andExpect(status().isNotFound()))).isEqualTo(attendu);
        assertThat(compter("select count(*) from jour_ferie where id = ?", id)).isEqualTo(1);
        assertThat(compterAudit(cabinetB.id(), "DELETE_JOUR_FERIE")).isZero();
        assertThat(compterAudit(cabinetA.id(), "DELETE_JOUR_FERIE")).isZero();
    }

    @Test
    void le_meme_jour_dans_A_et_B_sans_conflit_et_chaque_cabinet_ne_voit_que_le_sien() throws Exception {
        ClientHttp a = connecte("kine.a@a.example.test");
        ClientHttp b = connecte("kine.b@b.example.test");
        cree(a, "2026-12-16", "Férié fictif A");
        cree(b, "2026-12-16", "Férié fictif B");
        a.get(API_JF + "?from=2026-12-01&to=2026-12-31").andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].libelle").value("Férié fictif A"));
        b.get(API_JF + "?from=2026-12-01&to=2026-12-31").andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].libelle").value("Férié fictif B"));
    }

    @Test
    void le_journal_de_B_ne_contient_aucune_ligne_de_jour_ferie_de_A_et_inversement() throws Exception {
        ClientHttp a = connecte("kine.a@a.example.test");
        UUID id = cree(a, "2026-12-16", "Férié fictif A");
        a.delete(API_JF + "/" + id).andExpect(status().isNoContent());
        ClientHttp b = connecte("kine.b@b.example.test");
        cree(b, "2026-12-17", "Férié fictif B");

        assertThat(compter("select count(*) from audit_log where cabinet_id = ? and action in ('CREATE_JOUR_FERIE','DELETE_JOUR_FERIE')", cabinetB.id())).isEqualTo(1);
        assertThat(compter("select count(*) from audit_log where cabinet_id = ? and action in ('CREATE_JOUR_FERIE','DELETE_JOUR_FERIE')", cabinetA.id())).isEqualTo(2);
        // la consultation du journal par B ne montre que les lignes de B
        kineBJournal(b);
    }

    private void kineBJournal(ClientHttp b) throws Exception {
        String corps = texte(b.get("/api/v1/audit-logs?size=100").andExpect(status().isOk()));
        assertThat(corps).doesNotContain("2026-12-16").doesNotContain("Férié fictif A");
    }

    @Test
    void les_jours_feries_de_la_table_portent_le_cabinet_de_leur_createur() throws Exception {
        cree(connecte("kine.a@a.example.test"), "2026-12-16", "Férié fictif A");
        cree(connecte("kine.b@b.example.test"), "2026-12-16", "Férié fictif B");
        assertThat(compter("select count(*) from jour_ferie j join utilisateur u on u.id = j.created_by where u.cabinet_id <> j.cabinet_id")).isZero();
    }
}
