package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;
import tn.kine.audit.AuditAction;
import tn.kine.audit.service.AuditService;
import tn.kine.support.ClientHttp;
import tn.kine.utilisateur.domain.Permission;
import tn.kine.utilisateur.domain.Role;

/**
 * S7a T6 (L2.7 et L2.8, ADR-031 points 10 à 12) : les IMPRESSIONS EN LOT. {@code GET /declarations/{id}/factures-imprimables} (les factures dans l'ordre des numéros, identiques à la
 * lecture individuelle) et {@code GET /declarations/{id}/memoires-seances} (un mémoire par PEC, calculé à la demande). PERMISSIONS DOUBLES : {@code DECLARATION_GERER} ET la permission du
 * document ({@code FACTURE_PEC_GERER} ou {@code MEMOIRE_SEANCES_LIRE}) : la déclaration ne donne pas un accès que le rôle n'a pas. AUDIT : une ligne READ_DECLARATION, plus une ligne
 * READ_FACTURE par facture ou READ_MEMOIRE_SEANCES par PEC, avec le patient, dans la même transaction (échec fermé). Factures et PEC de l'API réelle ; données fictives.
 */
class ImpressionsLotApiTest extends DeclarationTestBase {

    private static final ObjectMapper JSON = new ObjectMapper();

    @MockitoSpyBean AuditService audit;
    @Autowired TransactionTemplate tx;

    private ClientHttp kine;
    private Dossier amel;
    private Dossier hela;
    private Dossier lina;
    private UUID fAmel;
    private UUID fHela;
    private UUID fLina;
    private UUID declaration;

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        leverModeEssai(cabinetA.id());
        kine = connecte(KINE_A);
        amel = dossier(kine, "Amel", 10, true, 3, 3, "2026-09-07");
        hela = dossier(kine, "Hela", 10, true, 4, 4, "2026-10-05");
        lina = dossier(kine, "Lina", 10, true, 2, 2, "2026-11-02");
        fAmel = facturePecGeneree(kine, amel.pec());
        fHela = facturePecGeneree(kine, hela.pec());
        fLina = facturePecGeneree(kine, lina.pec());
        declaration = declarationCreee(kine, "13");
        ajouter(kine, declaration, fLina, fAmel, fHela).andExpect(status().isOk()); // ajoutées dans le désordre
    }

    @AfterEach
    void reinitialiserAudit() {
        org.mockito.Mockito.reset(audit);
    }

    private static JsonNode arbre(String json) throws Exception {
        return JSON.readTree(json);
    }

    private int audits(String action) {
        return compterAudit(cabinetA.id(), action);
    }

    // ------------------------------------------------------------------------------------------------------------------------------- factures

    @Test
    void les_factures_sont_dans_l_ordre_des_numeros_et_identiques_a_la_lecture_individuelle() throws Exception {
        String lot = texte(facturesImprimables(kine, declaration).andExpect(status().isOk()).andExpect(jsonPath("$.factures", hasSize(3)))
                .andExpect(r -> assertThat(r.getResponse().getHeader("Cache-Control")).contains("no-store")));
        JsonNode factures = arbre(lot).get("factures");
        List<UUID> attendu = List.of(fAmel, fHela, fLina); // générées dans cet ordre : numéros 1, 2, 3
        for (int i = 0; i < 3; i++) {
            assertThat(factures.get(i).get("id").asText()).as("facture %d dans l'ordre des numéros", i + 1).isEqualTo(attendu.get(i).toString());
            JsonNode individuelle = arbre(texte(lireFacturePec(kine, attendu.get(i)).andExpect(status().isOk())));
            assertThat(factures.get(i)).as("identique à GET /factures-pec/{id}").isEqualTo(individuelle);
        }
        assertThat(factures.get(0).get("numeroAffiche").asText()).isEqualTo("0001/2026"); // facture réelle (mode essai levé) : sans préfixe E-
        assertThat(arbre(lot).get("declaration").get("id").asText()).isEqualTo(declaration.toString());
    }

    @Test
    void la_declaration_du_lot_est_celle_de_l_ecran_meme_totaux() throws Exception {
        JsonNode lot = arbre(texte(facturesImprimables(kine, declaration).andExpect(status().isOk()))).get("declaration");
        JsonNode ecran = arbre(texte(detail(kine, declaration).andExpect(status().isOk())));
        assertThat(lot).isEqualTo(ecran);
        assertThat(lot.get("resume").get("nbFactures").asInt()).isEqualTo(3);
    }

    @Test
    void l_audit_ecrit_une_ligne_par_declaration_et_une_ligne_par_facture_avec_le_patient_sans_aucun_nom() throws Exception {
        int declarations = audits("READ_DECLARATION");
        int lectures = audits("READ_FACTURE");
        facturesImprimables(kine, declaration).andExpect(status().isOk());
        assertThat(audits("READ_DECLARATION")).isEqualTo(declarations + 1);
        assertThat(audits("READ_FACTURE")).isEqualTo(lectures + 3);
        List<String> patients = proprietaire().queryForList("select patient_id::text from audit_log where cabinet_id = ? and action = 'READ_FACTURE' order by occurred_at desc, id limit 3",
                String.class, cabinetA.id());
        assertThat(patients).containsExactlyInAnyOrder(amel.patient().toString(), hela.patient().toString(), lina.patient().toString());
        List<String> ressources = proprietaire().queryForList("select ressource_id::text from audit_log where cabinet_id = ? and action = 'READ_FACTURE' order by occurred_at desc, id limit 3",
                String.class, cabinetA.id());
        assertThat(ressources).containsExactlyInAnyOrder(fAmel.toString(), fHela.toString(), fLina.toString());
        assertThat(proprietaire().queryForObject("select count(*) from audit_log where cabinet_id = ? and action in ('READ_DECLARATION', 'READ_FACTURE')"
                + " and (details::text ilike '%Fictif%' or details::text ilike '%Amel%' or details::text ilike '%Kine%')", Integer.class, cabinetA.id())).isZero();
        assertThat(proprietaire().queryForObject("select patient_id from audit_log where cabinet_id = ? and action = 'READ_DECLARATION' order by occurred_at desc limit 1", String.class,
                cabinetA.id())).as("la ligne de la déclaration n'a pas de patient").isNull();
    }

    @Test
    void si_l_audit_d_une_facture_echoue_rien_n_est_servi() throws Exception {
        tx.executeWithoutResult(s -> doThrow(new IllegalStateException("audit en panne")).when(audit).enregistrer(eq(AuditAction.READ_FACTURE), any(), any(), any(), any()));
        int avant = audits("READ_DECLARATION");
        String corps = texte(facturesImprimables(kine, declaration).andExpect(status().isInternalServerError()));
        assertThat(corps).doesNotContain("clientNom").doesNotContain("Fictif");
        assertThat(audits("READ_DECLARATION")).as("la ligne de la déclaration est annulée avec la transaction").isEqualTo(avant);
    }

    // ------------------------------------------------------------------------------------------------------------------------------- mémoires

    @Test
    void les_memoires_sont_un_par_pec_dans_l_ordre_des_factures_et_identiques_a_la_lecture_individuelle() throws Exception {
        String lot = texte(memoiresSeances(kine, declaration).andExpect(status().isOk()).andExpect(jsonPath("$.memoires", hasSize(3)))
                .andExpect(r -> assertThat(r.getResponse().getHeader("Cache-Control")).contains("no-store")));
        JsonNode memoires = arbre(lot).get("memoires");
        List<Dossier> ordre = List.of(amel, hela, lina);
        List<Integer> nbSeances = List.of(3, 4, 2);
        for (int i = 0; i < 3; i++) {
            JsonNode individuel = arbre(texte(memoire(kine, ordre.get(i).pec()).andExpect(status().isOk())));
            assertThat(memoires.get(i)).as("mémoire %d identique à GET /pec/{id}/memoire-seances", i + 1).isEqualTo(individuel);
            assertThat(memoires.get(i).get("nbSeances").asInt()).isEqualTo(nbSeances.get(i));
        }
        assertThat(arbre(lot).get("declaration").get("id").asText()).isEqualTo(declaration.toString());
        assertThat(compter("select count(*) from information_schema.tables where table_name like '%memoire%'")).as("un mémoire n'est jamais stocké").isZero();
    }

    @Test
    void l_audit_ecrit_une_ligne_par_pec_avec_le_patient_et_le_nombre_de_seances() throws Exception {
        int declarations = audits("READ_DECLARATION");
        int lectures = audits("READ_MEMOIRE_SEANCES");
        memoiresSeances(kine, declaration).andExpect(status().isOk());
        assertThat(audits("READ_DECLARATION")).isEqualTo(declarations + 1);
        assertThat(audits("READ_MEMOIRE_SEANCES")).isEqualTo(lectures + 3);
        List<String> patients = proprietaire().queryForList("select patient_id::text from audit_log where cabinet_id = ? and action = 'READ_MEMOIRE_SEANCES' order by occurred_at desc, id limit 3",
                String.class, cabinetA.id());
        assertThat(patients).containsExactlyInAnyOrder(amel.patient().toString(), hela.patient().toString(), lina.patient().toString());
        List<String> ressources = proprietaire().queryForList("select ressource_id::text from audit_log where cabinet_id = ? and action = 'READ_MEMOIRE_SEANCES' order by occurred_at desc, id limit 3",
                String.class, cabinetA.id());
        assertThat(ressources).containsExactlyInAnyOrder(amel.pec().toString(), hela.pec().toString(), lina.pec().toString());
        assertThat(proprietaire().queryForObject("select count(*) from audit_log where cabinet_id = ? and action = 'READ_MEMOIRE_SEANCES' and details->>'nbSeances' is null", Integer.class,
                cabinetA.id())).isZero();
    }

    @Test
    void si_l_audit_d_un_memoire_echoue_rien_n_est_servi() throws Exception {
        tx.executeWithoutResult(s -> doThrow(new IllegalStateException("audit en panne")).when(audit).enregistrer(eq(AuditAction.READ_MEMOIRE_SEANCES), any(), any(), any(), any()));
        String corps = texte(memoiresSeances(kine, declaration).andExpect(status().isInternalServerError()));
        assertThat(corps).doesNotContain("nbSeances").doesNotContain("praticienNom").doesNotContain("Fictif");
    }

    @Test
    void un_patient_archive_donne_404_pour_les_memoires_comme_la_lecture_individuelle_et_rien_n_est_audite() throws Exception {
        archiver(lina.patient());
        int avant = audits("READ_MEMOIRE_SEANCES");
        memoire(kine, lina.pec()).andExpect(status().isNotFound());
        memoiresSeances(kine, declaration).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE"));
        assertThat(audits("READ_MEMOIRE_SEANCES")).as("rien n'est audité, rien n'est servi").isEqualTo(avant);
    }

    // ------------------------------------------------------------------------------------------------------------------------------- permissions doubles

    @Test
    void declaration_gerer_seule_ne_suffit_pas_la_permission_du_document_est_exigee_en_plus() throws Exception {
        int audits = compter("select count(*) from audit_log where action not in ('LOGIN', 'LOGOUT')");
        avecPermissionRetiree(Role.KINE, Permission.FACTURE_PEC_GERER, () -> {
            ClientHttp c = connecte(KINE_A);
            facturesImprimables(c, declaration).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
            memoiresSeances(c, declaration).andExpect(status().isOk()); // l'autre permission suffit pour les mémoires
            detail(c, declaration).andExpect(status().isOk());
        });
        avecPermissionRetiree(Role.KINE, Permission.MEMOIRE_SEANCES_LIRE, () -> {
            ClientHttp c = connecte(KINE_A);
            memoiresSeances(c, declaration).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
            facturesImprimables(c, declaration).andExpect(status().isOk());
        });
        assertThat(compter("select count(*) from audit_log where action = 'READ_FACTURE'")).as("les 403 n'ont rien lu ni audité de plus que les deux 200").isEqualTo(3);
        assertThat(audits).isLessThan(compter("select count(*) from audit_log where action not in ('LOGIN', 'LOGOUT')"));
    }

    @Test
    void la_secretaire_avec_declaration_gerer_seule_n_a_ni_les_factures_ni_les_memoires() throws Exception {
        avecPermissionAjoutee(Role.SECRETAIRE, Permission.DECLARATION_GERER, () -> {
            ClientHttp secretaire = connecte(SECRETAIRE_A);
            detail(secretaire, declaration).andExpect(status().isOk());
            facturesImprimables(secretaire, declaration).andExpect(status().isForbidden());
            memoiresSeances(secretaire, declaration).andExpect(status().isForbidden());
        });
        ClientHttp secretaire = connecte(SECRETAIRE_A);
        facturesImprimables(secretaire, declaration).andExpect(status().isForbidden());
        memoiresSeances(secretaire, declaration).andExpect(status().isForbidden());
    }

    @Test
    void sans_session_les_deux_impressions_repondent_401() throws Exception {
        ClientHttp anonyme = client();
        anonyme.get("/api/v1/config");
        facturesImprimables(anonyme, declaration).andExpect(status().isUnauthorized());
        memoiresSeances(anonyme, declaration).andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------------------------------------------------------------------------------------- statuts et cas limites

    @Test
    void les_impressions_servent_la_declaration_a_chaque_statut_et_une_declaration_vide_donne_des_listes_vides() throws Exception {
        UUID vide = declarationCreee(kine, "13");
        facturesImprimables(kine, vide).andExpect(status().isOk()).andExpect(jsonPath("$.factures", hasSize(0)));
        memoiresSeances(kine, vide).andExpect(status().isOk()).andExpect(jsonPath("$.memoires", hasSize(0)));
        facturesImprimables(kine, declaration).andExpect(status().isOk()).andExpect(jsonPath("$.declaration.statut").value("BROUILLON")).andExpect(jsonPath("$.factures", hasSize(3)));
        confirmerDeclaration(kine, declaration).andExpect(status().isOk());
        facturesImprimables(kine, declaration).andExpect(status().isOk()).andExpect(jsonPath("$.declaration.statut").value("CONFIRMEE")).andExpect(jsonPath("$.factures", hasSize(3)));
        deposer(kine, declaration, "2026-12-07").andExpect(status().isOk());
        memoiresSeances(kine, declaration).andExpect(status().isOk()).andExpect(jsonPath("$.declaration.statut").value("DEPOSEE")).andExpect(jsonPath("$.memoires", hasSize(3)));
        cloturer(kine, declaration).andExpect(status().isOk());
        facturesImprimables(kine, declaration).andExpect(status().isOk()).andExpect(jsonPath("$.declaration.statut").value("TERMINEE")).andExpect(jsonPath("$.factures", hasSize(3)));
    }

    @Test
    void un_lien_retire_n_est_pas_imprime() throws Exception {
        retirer(kine, declaration, fHela).andExpect(status().isOk());
        List<String> ids = new ArrayList<>(lire(facturesImprimables(kine, declaration).andExpect(status().isOk()), "$.factures[*].id"));
        assertThat(ids).containsExactly(fAmel.toString(), fLina.toString());
        List<String> pecs = lire(memoiresSeances(kine, declaration).andExpect(status().isOk()), "$.memoires[*].pecCode");
        assertThat(pecs).hasSize(2);
    }

    @Test
    void une_declaration_inconnue_donne_404_sans_audit() throws Exception {
        int avant = compter("select count(*) from audit_log where action not in ('LOGIN', 'LOGOUT')");
        facturesImprimables(kine, UUID.randomUUID()).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE"));
        memoiresSeances(kine, UUID.randomUUID()).andExpect(status().isNotFound());
        assertThat(compter("select count(*) from audit_log where action not in ('LOGIN', 'LOGOUT')")).isEqualTo(avant);
    }
}
