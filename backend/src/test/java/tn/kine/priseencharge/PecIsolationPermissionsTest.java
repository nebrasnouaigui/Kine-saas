package tn.kine.priseencharge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/** Plan S4, tests 23 et 24 : isolation entre cabinets (404 identique, aucune écriture) et permissions (secrétaire en lecture seule des PEC). */
class PecIsolationPermissionsTest extends PecTestBase {

    // ---- test 23 : isolation ----

    @Test
    void toutes_les_operations_sur_une_pec_d_un_autre_cabinet_donnent_404_sans_ecriture() throws Exception {
        ClientHttp kineA = connecte(KINE_A);
        UUID patientA = patientCnam(kineA, "Amel");
        UUID pecA = pecCreee(kineA, pec(patientA));
        List<UUID> rdvsA = serieAvecPec(kineA, patientA, pecA, 2);
        List<UUID> sansPecA = serieSansPec(kineA, patientA, 1, "2027-01-04");
        ClientHttp kineB = connecte(KINE_B);
        UUID patientB = patientCnam(kineB, "Hela");
        List<UUID> rdvsB = serieSansPec(kineB, patientB, 1, "2026-12-07");
        long versionPec = versionPec(pecA);
        String avant = sql("select md5(string_agg(p::text, ',')) from prise_en_charge p");
        String avantRdv = sql("select md5(string_agg(r::text, ',')) from rendez_vous r");

        UUID inexistante = UUID.randomUUID();
        String corpsInconnu = texte(lirePec(kineB, inexistante).andExpect(status().isNotFound()));
        String corpsAutre = texte(lirePec(kineB, pecA).andExpect(status().isNotFound()));
        assertThat(com.jayway.jsonpath.JsonPath.<Object>read(corpsAutre, "$.code")).isEqualTo(com.jayway.jsonpath.JsonPath.<Object>read(corpsInconnu, "$.code"));
        assertThat(com.jayway.jsonpath.JsonPath.<Object>read(corpsAutre, "$.type")).isEqualTo(com.jayway.jsonpath.JsonPath.<Object>read(corpsInconnu, "$.type")); // indiscernable d'un identifiant inexistant
        kineB.put(PEC + "/" + pecA, avec(remplacement(kineA, pecA), "referenceOrdonnance", "X")).andExpect(status().isNotFound());
        kineB.post(PEC + "/" + pecA + "/accord", Map.of("decision", "REFUSEE", "version", versionPec)).andExpect(status().isNotFound());
        kineB.post(PEC + "/" + pecA + "/confirmation", Map.of("version", versionPec)).andExpect(status().isNotFound());
        kineB.post(PEC + "/" + pecA + "/reouverture", Map.of("version", versionPec)).andExpect(status().isNotFound());
        rattacherSerie(kineB, pecA, serieIdDe(rdvsB.get(0)), false).andExpect(status().isNotFound());
        rattacherSerie(kineB, pecA, serieIdDe(rdvsA.get(0)), false).andExpect(status().isNotFound());
        kineB.get(PEC + "?patientId=" + patientA).andExpect(status().isOk()).andExpect(jsonPath("$.content").isEmpty()).andExpect(jsonPath("$.totalElements").value(0));
        kineB.get(PEC + "/pre-saisie?patientId=" + patientA).andExpect(status().isNotFound());
        rattacherRdv(kineB, rdvsB.get(0), pecA, false).andExpect(status().isNotFound());
        creerSerie(kineB, avec(serie(patientB, 1, "MONDAY", "10:00", "2027-02-01"), "pecId", pecA.toString())).andExpect(status().isNotFound());
        kineB.get("/api/v1/series?patientId=" + patientA).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        creerPec(kineB, pec(patientA, "13", 9)).andExpect(status().isNotFound()); // patient de A
        assertThat(sansPecA).hasSize(1);

        assertThat(sql("select md5(string_agg(p::text, ',')) from prise_en_charge p")).isEqualTo(avant);
        assertThat(sql("select md5(string_agg(r::text, ',')) from rendez_vous r")).isEqualTo(avantRdv);
        // même code dans les deux cabinets sans conflit ; journal de B sans ligne de A
        pecCreee(kineB, pec(patientB, "13", 1));
        assertThat(compter("select count(*) from audit_log where cabinet_id = ? and ressource_id = ?", cabinetB.id(), pecA)).isZero();
        assertThat(compter("select count(*) from audit_log where cabinet_id = ? and patient_id = ?", cabinetB.id(), patientA)).isZero();
    }

    @Test
    void le_sens_inverse_b_vers_a_est_aussi_etanche() throws Exception {
        ClientHttp kineB = connecte(KINE_B);
        UUID patientB = patientCnam(kineB, "Hela");
        UUID pecB = pecCreee(kineB, pec(patientB));
        ClientHttp kineA = connecte(KINE_A);
        lirePec(kineA, pecB).andExpect(status().isNotFound());
        kineA.post(PEC + "/" + pecB + "/accord", Map.of("decision", "REFUSEE", "version", versionPec(pecB))).andExpect(status().isNotFound());
        kineA.get(PEC + "?patientId=" + patientB).andExpect(jsonPath("$.totalElements").value(0));
        assertThat(sql("select statut_accord from prise_en_charge where id = ?", pecB)).isEqualTo("EN_ATTENTE");
    }

    // ---- test 24 : permissions ----

    @Test
    void la_secretaire_lit_les_pec_mais_ne_les_ecrit_pas() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecCreee(kine, pec(patient));
        List<UUID> sansPec = serieSansPec(kine, patient, 1, "2027-01-04");
        ClientHttp sec = connecte(SECRETAIRE_A);
        sec.get(PEC + "?patientId=" + patient).andExpect(status().isOk());
        sec.get(PEC + "/" + pec).andExpect(status().isOk()).andExpect(jsonPath("$.bureauCnamNom").value("Ben Arous"));
        sec.get(PEC + "/pre-saisie?patientId=" + patient).andExpect(status().isOk());
        sec.get(REFERENTIEL).andExpect(status().isOk());
        sec.get("/api/v1/series?patientId=" + patient).andExpect(status().isOk());
        sec.post(PEC, pec(patient, "13", 5)).andExpect(status().isForbidden());
        sec.put(PEC + "/" + pec, remplacement(kine, pec, "referenceOrdonnance", "X")).andExpect(status().isForbidden());
        accord(sec, pec, "REFUSEE", null).andExpect(status().isForbidden());
        confirmer(sec, pec).andExpect(status().isForbidden());
        rouvrir(sec, pec).andExpect(status().isForbidden());
        rattacherSerie(sec, pec, serieIdDe(sansPec.get(0)), false).andExpect(status().isForbidden());
        // matrice H11 inchangée : la secrétaire peut rattacher un rendez-vous (AGENDA_ECRIRE + PRISE_EN_CHARGE_LIRE)
        rattacherRdv(sec, sansPec.get(0), pec, false).andExpect(status().isOk());
        assertThat(sql("select statut_accord from prise_en_charge where id = ?", pec)).isEqualTo("EN_ATTENTE");
    }

    @Test
    void sans_session_401_sur_tous_les_points_d_entree() throws Exception {
        ClientHttp anonyme = client();
        UUID id = UUID.randomUUID();
        anonyme.get(PEC).andExpect(status().isUnauthorized());
        anonyme.get(PEC + "/" + id).andExpect(status().isUnauthorized());
        anonyme.get(PEC + "/pre-saisie?patientId=" + id).andExpect(status().isUnauthorized());
        anonyme.get(REFERENTIEL).andExpect(status().isUnauthorized());
        anonyme.get("/api/v1/series?patientId=" + id).andExpect(status().isUnauthorized());
    }
}
