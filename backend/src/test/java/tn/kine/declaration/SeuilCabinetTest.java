package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/**
 * S7a T2 (L1.14, plan 3.2 et 7) : le seuil d'alerte « à déclarer » est un paramètre du CABINET (1 à 365 jours, 30 par défaut), lu par {@code GET /cabinet/parametres} et réglé
 * par {@code PATCH /cabinet/parametres} sous la permission {@code CABINET_PARAMETRER} (KINE) : pas de seconde route de paramètres sous {@code DECLARATION_GERER}. Écart avec
 * stories L1.14, à valider. Un changement est audité (UPDATE_CABINET_PARAMETRES, ancienne et nouvelle valeur) ; un champ absent laisse le seuil inchangé.
 */
class SeuilCabinetTest extends DeclarationTestBase {

    private ClientHttp kine;

    @BeforeEach
    void connecterKine() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kine = connecte(KINE_A);
    }

    @Test
    void le_seuil_par_defaut_est_30_et_figure_dans_les_parametres() throws Exception {
        kine.get(PARAMETRES).andExpect(status().isOk()).andExpect(jsonPath("$.seuilAlerteDeclarationJours").value(30));
    }

    @Test
    void le_kine_modifie_le_seuil_et_le_changement_est_audite_avec_l_ancienne_et_la_nouvelle_valeur() throws Exception {
        kine.patch(PARAMETRES, Map.of("seuilAlerteDeclarationJours", 45)).andExpect(status().isOk()).andExpect(jsonPath("$.seuilAlerteDeclarationJours").value(45));
        kine.get(PARAMETRES).andExpect(jsonPath("$.seuilAlerteDeclarationJours").value(45));
        assertThat(compter("select seuil_alerte_declaration_jours from cabinet where id = ?", cabinetA.id())).isEqualTo(45);
        assertThat(compterAudit(cabinetA.id(), "UPDATE_CABINET_PARAMETRES")).isEqualTo(1);
        assertThat(proprietaire().queryForObject("select details->'seuilAlerteDeclarationJours'->>'ancien' from audit_log where action = 'UPDATE_CABINET_PARAMETRES'", String.class))
                .isEqualTo("30");
        assertThat(proprietaire().queryForObject("select details->'seuilAlerteDeclarationJours'->>'nouveau' from audit_log where action = 'UPDATE_CABINET_PARAMETRES'", String.class))
                .isEqualTo("45");
    }

    @Test
    void les_bornes_sont_1_et_365() throws Exception {
        kine.patch(PARAMETRES, Map.of("seuilAlerteDeclarationJours", 1)).andExpect(status().isOk()).andExpect(jsonPath("$.seuilAlerteDeclarationJours").value(1));
        kine.patch(PARAMETRES, Map.of("seuilAlerteDeclarationJours", 365)).andExpect(status().isOk()).andExpect(jsonPath("$.seuilAlerteDeclarationJours").value(365));
        for (int hors : new int[]{0, -1, 366, 1000}) {
            kine.patch(PARAMETRES, Map.of("seuilAlerteDeclarationJours", hors)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.errors[0].field").value("seuilAlerteDeclarationJours")).andExpect(jsonPath("$.errors[0].code").value("OUT_OF_RANGE"));
        }
        assertThat(compter("select seuil_alerte_declaration_jours from cabinet where id = ?", cabinetA.id())).isEqualTo(365);
    }

    @Test
    void un_champ_absent_ou_nul_laisse_le_seuil_inchange_et_n_ecrit_rien() throws Exception {
        kine.patch(PARAMETRES, Map.of("dureeSeanceDefautMinutes", 40)).andExpect(status().isOk()).andExpect(jsonPath("$.seuilAlerteDeclarationJours").value(30));
        java.util.Map<String, Object> nul = new java.util.HashMap<>();
        nul.put("seuilAlerteDeclarationJours", null);
        kine.patch(PARAMETRES, nul).andExpect(status().isOk()).andExpect(jsonPath("$.seuilAlerteDeclarationJours").value(30));
        assertThat(compter("select seuil_alerte_declaration_jours from cabinet where id = ?", cabinetA.id())).isEqualTo(30);
        kine.patch(PARAMETRES, Map.of("seuilAlerteDeclarationJours", 30)).andExpect(status().isOk());
        assertThat(compterAudit(cabinetA.id(), "UPDATE_CABINET_PARAMETRES")).as("seule la durée a changé : un seul audit, aucun pour le seuil identique").isEqualTo(1);
    }

    @Test
    void la_secretaire_lit_le_seuil_mais_ne_peut_pas_le_modifier() throws Exception {
        ClientHttp secretaire = connecte(SECRETAIRE_A);
        secretaire.get(PARAMETRES).andExpect(status().isOk()).andExpect(jsonPath("$.seuilAlerteDeclarationJours").value(30));
        secretaire.patch(PARAMETRES, Map.of("seuilAlerteDeclarationJours", 10)).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
        assertThat(compter("select seuil_alerte_declaration_jours from cabinet where id = ?", cabinetA.id())).isEqualTo(30);
    }

    @Test
    void le_seuil_d_un_cabinet_n_affecte_pas_l_autre() throws Exception {
        kine.patch(PARAMETRES, Map.of("seuilAlerteDeclarationJours", 90)).andExpect(status().isOk());
        connecte(KINE_B).get(PARAMETRES).andExpect(status().isOk()).andExpect(jsonPath("$.seuilAlerteDeclarationJours").value(30));
    }
}
