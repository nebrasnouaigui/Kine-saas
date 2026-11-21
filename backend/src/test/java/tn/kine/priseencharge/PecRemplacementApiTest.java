package tn.kine.priseencharge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import tn.kine.support.ClientHttp;

/**
 * Contrat 0.6.0, décision CEO (M-2 et M-4 de la revue S4) : {@code PUT /pec/{id}} est un REMPLACEMENT COMPLET. Les quatre champs obligatoires
 * de la création le sont aussi ici ; {@code null} efface un champ facultatif ; un bureau vide ou d'espaces est refusé (400 et CHECK
 * {@code ck_pec_bureau}). Données fictives.
 */
class PecRemplacementApiTest extends PecTestBase {

    private UUID pecComplete(ClientHttp kine) throws Exception {
        return pecCreee(kine, avec(pec(patientCnam(kine, "Amel"), "13", 1), "qualite", "ASSURE", "nomAssure", "Assure-Fictif", "frequenceParSemaine", 3,
                "referenceOrdonnance", "ORD-FICTIVE-1"));
    }

    @Test
    void put_avec_null_efface_les_champs_facultatifs() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID id = pecComplete(kine);
        // la sonde de la revue : qualité et tarif vidés par le formulaire
        kine.put(PEC + "/" + id, remplacement(kine, id, "qualite", null, "tarifCnamMillimes", null)).andExpect(status().isOk())
                .andExpect(jsonPath("$.qualite").doesNotExist()).andExpect(jsonPath("$.tarifCnamMillimes").doesNotExist());
        lirePec(kine, id).andExpect(jsonPath("$.qualite").doesNotExist()).andExpect(jsonPath("$.tarifCnamMillimes").doesNotExist())
                .andExpect(jsonPath("$.frequenceParSemaine").value(3)).andExpect(jsonPath("$.referenceOrdonnance").value("ORD-FICTIVE-1"));
        assertThat(sql("select qualite from prise_en_charge where id = ?", id)).isNull();
        assertThat(sql("select tarif_cnam_millimes::text from prise_en_charge where id = ?", id)).isNull();
    }

    @Test
    void put_avec_null_efface_aussi_frequence_reference_nom_racine_et_cle_et_l_index_aveugle() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID id = pecComplete(kine);
        assertThat(sql("select affiliation_bidx from prise_en_charge where id = ?", id)).hasSize(64);
        kine.put(PEC + "/" + id, remplacement(kine, id, "frequenceParSemaine", null, "referenceOrdonnance", null, "nomAssure", null,
                "affiliationRacine", null, "affiliationCle", null)).andExpect(status().isOk());
        lirePec(kine, id).andExpect(jsonPath("$.frequenceParSemaine").doesNotExist()).andExpect(jsonPath("$.referenceOrdonnance").doesNotExist())
                .andExpect(jsonPath("$.nomAssure").doesNotExist()).andExpect(jsonPath("$.affiliationRacine").doesNotExist())
                .andExpect(jsonPath("$.affiliationCle").doesNotExist());
        assertThat(sql("select affiliation_bidx from prise_en_charge where id = ?", id)).isNull();
        assertThat(sql("select nom_assure_chiffre from prise_en_charge where id = ?", id)).isNull();
        // audit : les NOMS des champs effacés, jamais leurs valeurs
        String details = sql("select details::text from audit_log where details->>'operation' = 'CHAMPS' and ressource_id = ?", id);
        assertThat(details).contains("frequenceParSemaine", "nomAssure").doesNotContain("Assure-Fictif").doesNotContain("ORD-FICTIVE-1").doesNotContain("99000001");
    }

    @Test
    void put_sans_les_champs_obligatoires_est_refuse_400_required() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID id = pecComplete(kine);
        for (String champ : List.of("bureauCnam", "annee", "numeroOrdre", "nbPrescrites")) {
            Map<String, Object> corps = remplacement(kine, id);
            corps.remove(champ);
            kine.put(PEC + "/" + id, corps).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value(champ))
                    .andExpect(jsonPath("$.errors[0].code").value("REQUIRED"));
            Map<String, Object> nul = remplacement(kine, id, champ, null);
            kine.put(PEC + "/" + id, nul).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value(champ));
        }
        // un PUT partiel de l'ancien contrat (un seul champ) est désormais refusé
        kine.put(PEC + "/" + id, Map.of("referenceOrdonnance", "X", "version", versionPec(id))).andExpect(status().isBadRequest());
    }

    @Test
    void put_en_confirmee_refuse_toujours_les_ecarts_des_champs_figes_et_accepte_les_champs_libres_effaces() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID id = pecComplete(kine);
        confirmer(kine, id).andExpect(status().isOk());
        kine.put(PEC + "/" + id, remplacement(kine, id, "tarifCnamMillimes", null)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PEC_FIGEE")).andExpect(jsonPath("$.champsManquants[0]").value("tarifCnamMillimes"));
        kine.put(PEC + "/" + id, remplacement(kine, id, "frequenceParSemaine", null, "referenceOrdonnance", null)).andExpect(status().isOk())
                .andExpect(jsonPath("$.frequenceParSemaine").doesNotExist()).andExpect(jsonPath("$.referenceOrdonnance").doesNotExist());
    }

    // ---- M-4 ----

    @Test
    void put_avec_un_bureau_vide_ou_d_espaces_est_refuse_400_et_la_pec_est_inchangee() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID id = pecComplete(kine);
        for (String bureau : List.of("", "   ")) {
            kine.put(PEC + "/" + id, remplacement(kine, id, "bureauCnam", bureau)).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("bureauCnam")).andExpect(jsonPath("$.errors[0].code").value("REQUIRED"));
        }
        assertThat(sql("select bureau_cnam from prise_en_charge where id = ?", id)).isEqualTo("13");
    }

    @Test
    void la_base_refuse_un_bureau_vide_ou_d_espaces_par_la_contrainte_nommee_ck_pec_bureau() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID id = pecComplete(kine);
        assertThat(sql("select count(*)::text from pg_constraint where conname = 'ck_pec_bureau'")).isEqualTo("1");
        for (String bureau : List.of("", "   ")) {
            assertThatThrownBy(() -> proprietaire().update("update prise_en_charge set bureau_cnam = ? where id = ?", bureau, id))
                    .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("ck_pec_bureau");
        }
    }
}
