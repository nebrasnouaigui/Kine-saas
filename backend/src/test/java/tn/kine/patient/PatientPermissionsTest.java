package tn.kine.patient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.TestSecurityContextHolder;
import tn.kine.support.ClientHttp;
import tn.kine.utilisateur.domain.Permission;
import tn.kine.utilisateur.domain.Permissions;
import tn.kine.utilisateur.domain.Role;

/** Matrice rôle x permission de S2 (H11 : la secrétaire écrit et lit les fiches et le consentement) et protection par permission. */
class PatientPermissionsTest extends PatientTestBase {

    /** Le post-processeur user() laisse son contexte dans le thread de test : on le nettoie pour ne pas contaminer les autres tests. */
    @AfterEach
    void nettoyerContexteDeSecurite() {
        TestSecurityContextHolder.clearContext();
        SecurityContextHolder.clearContext();
    }

    @Test
    void la_matrice_donne_aux_deux_roles_lecture_ecriture_patient_et_consentement() {
        for (Role role : Role.values()) {
            assertThat(Permissions.pour(role)).contains(Permission.PATIENT_LIRE, Permission.PATIENT_ECRIRE, Permission.CONSENTEMENT_ECRIRE);
        }
        assertThat(Permissions.pour(Role.SECRETAIRE)).doesNotContain(Permission.AUDIT_LIRE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"secretaire.a@a.example.test", "kine.a@a.example.test"})
    void chaque_role_peut_parcourir_tout_le_cycle_de_la_fiche(String email) throws Exception {
        ClientHttp c = connecte(email);
        UUID id = creer(c, corps("Fictif", "Amel"));
        c.get(API).andExpect(status().isOk());
        c.get(API + "/" + id).andExpect(status().isOk());
        c.put(API + "/" + id, avec(corps("Fictif", "Leila"), "version", 0)).andExpect(status().isOk());
        c.post(API + "/" + id + "/consentements", Map.of("versionTexte", "2026-11-BROUILLON")).andExpect(status().isCreated());
        c.delete(API + "/" + id + "/consentements/courant").andExpect(status().isNoContent());
    }

    @Test
    void sans_la_permission_requise_la_reponse_est_403_ACCES_REFUSE() throws Exception {
        // principal fictif qui n'a que la lecture du journal : aucune permission patient
        var sansPermission = user("fictif").authorities(new SimpleGrantedAuthority(Permission.AUDIT_LIRE.name()));
        mvc.perform(get(API).with(sansPermission).secure(true)).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
        // jeton CSRF obtenu comme le navigateur (cookie posé par un premier GET) : on n'utilise PAS le post-processeur csrf(), qui remplace
        // durablement le dépôt de jetons du filtre partagé par tous les tests du même contexte Spring.
        String xsrf = mvc.perform(get("/api/v1/config").secure(true)).andReturn().getResponse().getCookie("XSRF-TOKEN").getValue();
        var lectureSeule = user("fictif").authorities(new SimpleGrantedAuthority(Permission.PATIENT_LIRE.name()));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(API).with(lectureSeule).secure(true)
                        .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", xsrf)).header("X-XSRF-TOKEN", xsrf)
                        .contentType("application/json").content("{\"nom\":\"Fictif\",\"prenom\":\"Amel\",\"telephone\":\"00000101\"}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
        assertThat(compter("select count(*) from patient")).isZero();
    }

    @Test
    void le_role_applicatif_ne_peut_supprimer_ni_patient_ni_consentement() throws Exception {
        UUID id = creer(connecte("secretaire.a@a.example.test"), corps("Fictif", "Amel"));
        connecte("secretaire.a@a.example.test").post(API + "/" + id + "/consentements", Map.of("versionTexte", "2026-11-BROUILLON"));

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> jdbcApplication.update("delete from consentement where patient_id = ?", id))
                .rootCause().hasMessageContaining("permission denied");
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> jdbcApplication.update("delete from patient where id = ?", id))
                .rootCause().hasMessageContaining("permission denied");
        assertThat(compter("select count(*) from patient")).isEqualTo(1);
    }
}
