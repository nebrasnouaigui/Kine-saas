package tn.kine.rendezvous;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tn.kine.support.ClientHttp;
import tn.kine.utilisateur.domain.Permission;
import tn.kine.utilisateur.domain.Permissions;
import tn.kine.utilisateur.domain.Role;

/** Matrice rôle x permission de l'agenda (plan S3 test 18) et protection par permission de chaque point d'accès. */
class AgendaPermissionsTest extends AgendaTestBase {

    @AfterEach
    void nettoyerContexteDeSecurite() {
        TestSecurityContextHolder.clearContext();
        SecurityContextHolder.clearContext();
    }

    @Test
    void la_matrice_donne_l_agenda_aux_deux_roles_et_les_parametres_au_seul_kine() {
        for (Role role : Role.values()) {
            assertThat(Permissions.pour(role)).contains(Permission.AGENDA_LIRE, Permission.AGENDA_ECRIRE);
        }
        assertThat(Permissions.pour(Role.KINE)).contains(Permission.CABINET_PARAMETRER);
        assertThat(Permissions.pour(Role.SECRETAIRE)).doesNotContain(Permission.CABINET_PARAMETRER);
    }

    @ParameterizedTest
    @ValueSource(strings = {SECRETAIRE_A, KINE_A})
    void chaque_role_cree_une_serie_la_liste_la_modifie_et_change_son_statut(String email) throws Exception {
        ClientHttp c = connecte(email);
        UUID patient = patient(c, "Amel");
        UUID rdv = serieCreee(c, serie(patient, 2, LUN_MER_VEN, "09:00", "2026-12-07")).get(0);
        c.post(SERIES + "/simulation", serie(patient, 2, LUN_MER_VEN, "09:00", "2026-12-14")).andExpect(status().isOk());
        liste(c, "2026-12-07", "2026-12-13").andExpect(status().isOk());
        c.patch(RDV + "/" + rdv, Map.of("dureeMinutes", 45, "version", 0)).andExpect(status().isOk());
        c.put(RDV + "/" + rdv + "/statut", Map.of("statut", "EFFECTUE", "version", 1)).andExpect(status().isOk());
        c.get("/api/v1/praticiens").andExpect(status().isOk());
        c.get("/api/v1/cabinet/parametres").andExpect(status().isOk());
    }

    @Test
    void sans_session_chaque_point_d_acces_repond_401() throws Exception {
        ClientHttp anonyme = client();
        anonyme.get("/api/v1/config"); // pose le cookie CSRF, comme le navigateur
        String id = UUID.randomUUID().toString();
        anonyme.get(RDV + "?from=2026-12-01&to=2026-12-07").andExpect(status().isUnauthorized());
        anonyme.post(SERIES, Map.of()).andExpect(status().isUnauthorized());
        anonyme.post(SERIES + "/simulation", Map.of()).andExpect(status().isUnauthorized());
        anonyme.patch(RDV + "/" + id, Map.of("version", 0)).andExpect(status().isUnauthorized());
        anonyme.put(RDV + "/" + id + "/statut", Map.of("statut", "ANNULE", "version", 0)).andExpect(status().isUnauthorized());
        anonyme.get("/api/v1/praticiens").andExpect(status().isUnauthorized());
        anonyme.get("/api/v1/cabinet/parametres").andExpect(status().isUnauthorized());
        anonyme.patch("/api/v1/cabinet/parametres", Map.of()).andExpect(status().isUnauthorized());
    }

    private MockHttpServletRequestBuilder avecPermissions(MockHttpServletRequestBuilder req, String xsrf, Permission... permissions) {
        var auth = user("fictif").authorities(java.util.Arrays.stream(permissions).map(p -> new SimpleGrantedAuthority(p.name())).toList());
        return req.with(auth).secure(true).cookie(new Cookie("XSRF-TOKEN", xsrf)).header("X-XSRF-TOKEN", xsrf).contentType(MediaType.APPLICATION_JSON);
    }

    @Test
    void sans_la_permission_requise_la_reponse_est_403_ACCES_REFUSE() throws Exception {
        String xsrf = mvc.perform(get("/api/v1/config").secure(true)).andReturn().getResponse().getCookie("XSRF-TOKEN").getValue();
        String id = UUID.randomUUID().toString();
        String serieJson = "{\"patientId\":\"" + id + "\",\"nombre\":1,\"joursSemaine\":[\"MONDAY\"],\"heureDebut\":\"09:00\",\"dateDebut\":\"2026-12-07\"}";

        // lecture seule : les écritures sont refusées
        mvc.perform(avecPermissions(post(SERIES).content(serieJson), xsrf, Permission.AGENDA_LIRE)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
        mvc.perform(avecPermissions(post(SERIES + "/simulation").content(serieJson), xsrf, Permission.AGENDA_LIRE)).andExpect(status().isForbidden());
        mvc.perform(avecPermissions(patch(RDV + "/" + id).content("{\"dureeMinutes\":45,\"version\":0}"), xsrf, Permission.AGENDA_LIRE)).andExpect(status().isForbidden());
        mvc.perform(avecPermissions(put(RDV + "/" + id + "/statut").content("{\"statut\":\"ANNULE\",\"version\":0}"), xsrf, Permission.AGENDA_LIRE))
                .andExpect(status().isForbidden());
        // écriture seule : la liste et les praticiens sont refusés
        mvc.perform(avecPermissions(get(RDV + "?from=2026-12-01&to=2026-12-07"), xsrf, Permission.AGENDA_ECRIRE)).andExpect(status().isForbidden());
        mvc.perform(avecPermissions(get("/api/v1/praticiens"), xsrf, Permission.AGENDA_ECRIRE)).andExpect(status().isForbidden());
        mvc.perform(avecPermissions(get("/api/v1/cabinet/parametres"), xsrf, Permission.PATIENT_LIRE)).andExpect(status().isForbidden());
        // paramètres : AGENDA_ECRIRE ne suffit pas pour modifier
        mvc.perform(avecPermissions(patch("/api/v1/cabinet/parametres").content("{\"dureeSeanceDefautMinutes\":45}"), xsrf, Permission.AGENDA_ECRIRE, Permission.AGENDA_LIRE))
                .andExpect(status().isForbidden());
        assertThat(nombreSeries()).isZero();
    }
}
