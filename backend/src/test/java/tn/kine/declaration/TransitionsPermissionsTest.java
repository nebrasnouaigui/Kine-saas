package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.ClientHttp;
import tn.kine.utilisateur.domain.Permission;
import tn.kine.utilisateur.domain.Role;

/**
 * S7a T4 et T5 (ADR-031 point 10) : les trois gestes (confirmation, dépôt, clôture) exigent la permission NOMMÉE {@code DECLARATION_GERER} : sans session 401, sans jeton CSRF 403
 * CSRF_INVALIDE, secrétaire 403 ACCES_REFUSE sans RIEN écrire (ni statut, ni numéro, ni PEC, ni audit). Une ligne de la matrice ouvre les routes. Données fictives.
 */
class TransitionsPermissionsTest extends DeclarationTestBase {

    private UUID declaration;

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        leverModeEssai(cabinetA.id());
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patientDe(kine, "Amel");
        declaration = declarationConfirmee(kine, "13", factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01")));
    }

    private Map<String, Function<ClientHttp, ResultActions>> routes() {
        Map<String, Function<ClientHttp, ResultActions>> routes = new LinkedHashMap<>();
        routes.put("POST /declarations/{id}/confirmation", c -> appel(() -> confirmerDeclaration(c, declaration)));
        routes.put("POST /declarations/{id}/depot", c -> appel(() -> deposer(c, declaration, "2026-12-07")));
        routes.put("POST /declarations/{id}/cloture", c -> appel(() -> cloturer(c, declaration)));
        return routes;
    }

    private interface Appel {
        ResultActions faire() throws Exception;
    }

    private static ResultActions appel(Appel a) {
        try {
            return a.faire();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void sans_session_chaque_geste_repond_401() throws Exception {
        for (var r : routes().entrySet()) {
            ClientHttp anonyme = client();
            anonyme.get("/api/v1/config");
            try {
                r.getValue().apply(anonyme).andExpect(status().isUnauthorized());
            } catch (AssertionError e) {
                throw new AssertionError(r.getKey() + " : " + e.getMessage(), e);
            }
        }
    }

    @Test
    void sans_jeton_csrf_chaque_geste_repond_403_et_n_ecrit_rien() throws Exception {
        ClientHttp sansCsrf = connecte(KINE_A).sansCsrf();
        String avant = empreinte();
        for (var r : routes().entrySet()) {
            try {
                r.getValue().apply(sansCsrf).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CSRF_INVALIDE"));
            } catch (AssertionError e) {
                throw new AssertionError(r.getKey() + " : " + e.getMessage(), e);
            }
        }
        assertThat(empreinte()).isEqualTo(avant);
    }

    @Test
    void la_secretaire_recoit_403_acces_refuse_sur_chaque_geste_et_rien_n_est_ecrit() throws Exception {
        ClientHttp secretaire = connecte(SECRETAIRE_A);
        String avant = empreinte();
        for (var r : routes().entrySet()) {
            try {
                r.getValue().apply(secretaire).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
            } catch (AssertionError e) {
                throw new AssertionError(r.getKey() + " : " + e.getMessage(), e);
            }
        }
        assertThat(empreinte()).as("ni statut, ni numéro, ni PEC, ni audit").isEqualTo(avant);
        assertThat(sql("select statut from declaration where id = ?", declaration)).isEqualTo("CONFIRMEE");
    }

    @Test
    void le_kine_atteint_chaque_geste() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        confirmerDeclaration(kine, declaration).andExpect(status().isConflict()); // déjà confirmée : le geste est atteint (409, pas 403)
        deposer(kine, declaration, "2026-12-07").andExpect(status().isOk());
        cloturer(kine, declaration).andExpect(status().isOk());
    }

    @Test
    void une_ligne_de_la_matrice_ouvre_les_gestes_a_la_secretaire_le_temps_de_l_action() throws Exception {
        avecPermissionAjoutee(Role.SECRETAIRE, Permission.DECLARATION_GERER, () -> {
            ClientHttp secretaire = connecte(SECRETAIRE_A);
            deposer(secretaire, declaration, "2026-12-07").andExpect(status().isOk());
        });
        connecte(SECRETAIRE_A).post(DECLARATIONS + "/" + declaration + "/cloture", Map.of()).andExpect(status().isForbidden());
    }
}
