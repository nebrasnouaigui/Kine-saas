package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.ClientHttp;
import tn.kine.utilisateur.domain.Permission;
import tn.kine.utilisateur.domain.Permissions;
import tn.kine.utilisateur.domain.Role;

/**
 * S7a T1 à T3 (L1.14, ADR-031 point 10) : la déclaration est réservée au KINE par la permission NOMMÉE {@code DECLARATION_GERER} (jamais par le nom du rôle). Sans session :
 * 401. Secrétaire : 403 ACCES_REFUSE sur CHAQUE route, sans rien écrire. Une ligne de la matrice des rôles ouvre les routes sans autre changement, mais n'accorde ni
 * {@code FACTURE_PEC_GERER} ni {@code MEMOIRE_SEANCES_LIRE}.
 */
class DeclarationPermissionsTest extends DeclarationTestBase {

    private UUID declaration;
    private UUID facture;

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        ClientHttp kine = connecte(KINE_A);
        declaration = declarationCreee(kine, "13");
        UUID patient = patientDe(kine, "Amel");
        facture = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-11")).id();
    }

    private Map<String, Function<ClientHttp, ResultActions>> routes() {
        Map<String, Function<ClientHttp, ResultActions>> routes = new LinkedHashMap<>();
        routes.put("POST /declarations", c -> appel(() -> creerDeclaration(c, "13")));
        routes.put("GET /declarations", c -> appel(() -> c.get(DECLARATIONS)));
        routes.put("GET /declarations/{id}", c -> appel(() -> detail(c, declaration)));
        routes.put("PUT /declarations/{id}/bureau", c -> appel(() -> changerBureau(c, declaration, "13")));
        routes.put("GET /factures-a-declarer", c -> appel(() -> aDeclarer(c)));
        routes.put("GET /factures-a-declarer/resume", c -> appel(() -> resumeADeclarer(c)));
        routes.put("GET /declarations/{id}/factures-proposees", c -> appel(() -> proposees(c, declaration)));
        routes.put("POST /declarations/{id}/factures", c -> appel(() -> ajouter(c, declaration, facture)));
        routes.put("POST /declarations/{id}/factures/{fid}/retrait", c -> appel(() -> retirer(c, declaration, facture)));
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
    void sans_session_chaque_route_repond_401() throws Exception {
        for (var r : routes().entrySet()) {
            try {
                ClientHttp anonyme = client();
                anonyme.get("/api/v1/config"); // pose le cookie du jeton CSRF : une requête sans session reçoit alors 401, pas 403 CSRF_INVALIDE
                r.getValue().apply(anonyme).andExpect(status().isUnauthorized());
            } catch (Exception | AssertionError e) {
                throw new AssertionError(r.getKey() + " : " + e.getMessage(), e);
            }
        }
    }

    @Test
    void la_secretaire_recoit_403_acces_refuse_sur_chaque_route_et_rien_n_est_ecrit() throws Exception {
        ClientHttp secretaire = connecte(SECRETAIRE_A);
        int declarations = compter("select count(*) from declaration");
        int audits = compter("select count(*) from audit_log");
        for (var r : routes().entrySet()) {
            try {
                r.getValue().apply(secretaire).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
            } catch (AssertionError e) {
                throw new AssertionError(r.getKey() + " : " + e.getMessage(), e);
            }
        }
        assertThat(compter("select count(*) from declaration")).isEqualTo(declarations);
        assertThat(compter("select count(*) from declaration_facture")).isZero();
        assertThat(compter("select count(*) from audit_log")).as("ni lecture ni écriture au journal").isEqualTo(audits);
    }

    @Test
    void le_kine_accede_a_chaque_route() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        for (var r : routes().entrySet()) {
            ResultActions res = r.getValue().apply(kine);
            int statut = res.andReturn().getResponse().getStatus();
            assertThat(statut).as(r.getKey()).isIn(200, 201);
        }
    }

    @Test
    void la_matrice_donne_la_permission_au_kine_et_pas_a_la_secretaire() {
        assertThat(Permissions.pour(Role.KINE)).contains(Permission.DECLARATION_GERER);
        assertThat(Permissions.pour(Role.SECRETAIRE)).doesNotContain(Permission.DECLARATION_GERER);
    }

    @Test
    void auth_moi_expose_la_permission_au_kine_seulement() throws Exception {
        List<String> kine = lire(connecte(KINE_A).get("/api/v1/auth/me").andExpect(status().isOk()), "$.permissions");
        List<String> secretaire = lire(connecte(SECRETAIRE_A).get("/api/v1/auth/me").andExpect(status().isOk()), "$.permissions");
        assertThat(kine).contains("DECLARATION_GERER");
        assertThat(secretaire).doesNotContain("DECLARATION_GERER");
    }

    @Test
    void une_ligne_de_la_matrice_ouvre_les_routes_sans_accorder_les_documents_de_facturation() throws Exception {
        avecPermissionAjoutee(Role.SECRETAIRE, Permission.DECLARATION_GERER, () -> {
            ClientHttp secretaire = connecte(SECRETAIRE_A);
            secretaire.get(DECLARATIONS).andExpect(status().isOk());
            aDeclarer(secretaire).andExpect(status().isOk());
            creerDeclaration(secretaire, "13").andExpect(status().isCreated());
            List<String> permissions = lire(secretaire.get("/api/v1/auth/me").andExpect(status().isOk()), "$.permissions");
            assertThat(permissions).contains("DECLARATION_GERER").doesNotContain("FACTURE_PEC_GERER", "MEMOIRE_SEANCES_LIRE");
            // la facture CNAM et le mémoire restent fermés : la déclaration ne donne pas un accès que le rôle n'a pas
            facturation(secretaire, UUID.randomUUID()).andExpect(status().isForbidden());
            memoire(secretaire, UUID.randomUUID()).andExpect(status().isForbidden());
        });
        // la permission est retirée de nouveau : retour à 403
        ClientHttp secretaire = connecte(SECRETAIRE_A);
        secretaire.get(DECLARATIONS).andExpect(status().isForbidden());
    }
}
