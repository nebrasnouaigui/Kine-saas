package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/**
 * S7a T6 (L2.9, ADR-031 point 13, ADR-019) : {@code GET /declarations/{id}/fichier} répond TOUJOURS 404 (le drapeau {@code kine.declaration.fichier.actif}, sans effet, a été retiré). Aucun
 * générateur ni port n'existe dans S7a (S7b) : la route ne lit rien, n'écrit rien, n'audite rien. Un identifiant inconnu et une déclaration existante donnent le même 404. Permission
 * DECLARATION_GERER (401 sans session, 403 pour la secrétaire). Données fictives.
 */
class FichierDesactiveTest extends DeclarationTestBase {

    private ClientHttp kine;
    private UUID declaration;

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        leverModeEssai(cabinetA.id());
        kine = connecte(KINE_A);
        UUID patient = patientDe(kine, "Amel");
        declaration = declarationConfirmee(kine, "13", factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01")));
    }

    @Test
    void la_route_fichier_repond_404_meme_si_l_ancien_drapeau_est_pose_a_vrai_dans_l_environnement() throws Exception {
        // le drapeau a été retiré (sans effet) : le positionner ne doit rien ouvrir
        System.setProperty("kine.declaration.fichier.actif", "true");
        try {
            fichier(kine, declaration).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE"));
        } finally {
            System.clearProperty("kine.declaration.fichier.actif");
        }
    }

    @Test
    void la_route_fichier_repond_404_pour_une_declaration_existante_comme_pour_une_inconnue_sans_rien_ecrire() throws Exception {
        String avant = empreinte();
        String existante = sansIdentifiants(texte(fichier(kine, declaration).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE"))));
        String inconnue = sansIdentifiants(texte(fichier(kine, UUID.randomUUID()).andExpect(status().isNotFound())));
        assertThat(existante).isEqualTo(inconnue);
        assertThat(empreinte()).as("aucune écriture, aucun audit").isEqualTo(avant);
    }

    @Test
    void la_route_exige_declaration_gerer_401_sans_session_403_pour_la_secretaire() throws Exception {
        ClientHttp anonyme = client();
        anonyme.get("/api/v1/config");
        fichier(anonyme, declaration).andExpect(status().isUnauthorized());
        fichier(connecte(SECRETAIRE_A), declaration).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
    }
}
