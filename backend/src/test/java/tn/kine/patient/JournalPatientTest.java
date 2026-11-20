package tn.kine.patient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import tn.kine.audit.service.NomsPatients;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.patient.service.PatientNoms;
import tn.kine.support.ClientHttp;

/** Amendement d'audit de S1 (critères 8, 9 et 10) et port NomsPatients : le nom est calculé à la lecture, jamais stocké. Données FICTIVES. */
class JournalPatientTest extends PatientTestBase {

    @Autowired NomsPatients nomsPatients;
    @Autowired ApplicationContext contexte;

    private <T> T pour(UUID cabinetId, Supplier<T> action) {
        return TenantContext.executerPour(cabinetId, action);
    }

    private void ligneAudit(UUID cabinetId, UUID auteur, UUID patientId) {
        proprietaire().update("insert into audit_log (id, cabinet_id, utilisateur_id, action, ressource_type, ressource_id, patient_id, occurred_at)"
                + " values (?,?,?,?,?,?,?,?)", UUID.randomUUID(), cabinetId, auteur, "READ_PATIENT", "PATIENT", patientId, patientId,
                Timestamp.valueOf("2026-11-01 10:00:00"));
    }

    // ---- S1-8 ----

    @Test
    void s1_8_le_journal_du_kine_affiche_nom_et_prenom_du_patient_pour_une_lecture_de_fiche() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID id = creer(secretaire, corps("Fictif", "Amel"));
        secretaire.get(API + "/" + id).andExpect(status().isOk());

        ClientHttp kine = connecte("kine.a@a.example.test");
        kine.get("/api/v1/audit-logs?action=READ_PATIENT").andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].ressourceType").value("PATIENT"))
                .andExpect(jsonPath("$.content[0].patientId").value(id.toString()))
                .andExpect(jsonPath("$.content[0].ressourceLibelle").value("Fictif Amel"));
        kine.get("/api/v1/audit-logs?action=CREATE_PATIENT").andExpect(jsonPath("$.content[0].ressourceLibelle").value("Fictif Amel"));
    }

    // ---- S1-9 ----

    @Test
    void s1_9_aucun_nom_de_patient_n_est_stocke_dans_le_journal_seul_l_identifiant_l_est() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID id = creer(secretaire, avec(corps("Fictif", "Amel", "00 000 777"), "typePiece", "CIN", "numeroPiece", "00000001"));
        secretaire.get(API + "/" + id);
        secretaire.put(API + "/" + id, avec(corps("Imaginaire", "Amel", "00 000 777"), "version", 0)).andExpect(status().isOk());
        secretaire.get(API + "?q=fictif");

        List<String> lignes = proprietaire().queryForList("select row_to_json(a)::text from audit_log a", String.class);
        assertThat(lignes).isNotEmpty();
        for (String ligne : lignes) {
            assertThat(ligne.toLowerCase()).doesNotContain("fictif").doesNotContain("imaginaire").doesNotContain("amel")
                    .doesNotContain("00000001").doesNotContain("00 000 777").doesNotContain("00000777");
        }
        assertThat(proprietaire().queryForList("select column_name from information_schema.columns where table_name = 'audit_log'", String.class))
                .noneMatch(c -> c.contains("nom") || c.contains("libelle") || c.contains("prenom"));
        assertThat(compter("select count(*) from audit_log where patient_id = ?", id)).isEqualTo(3); // création, lecture, modification
    }

    @Test
    void s1_9_le_journal_affiche_le_nom_courant_apres_modification_de_la_fiche() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID id = creer(secretaire, corps("Fictif", "Amel"));
        secretaire.get(API + "/" + id);
        ClientHttp kine = connecte("kine.a@a.example.test");
        kine.get("/api/v1/audit-logs?action=READ_PATIENT").andExpect(jsonPath("$.content[0].ressourceLibelle").value("Fictif Amel"));

        secretaire.put(API + "/" + id, avec(corps("Imaginaire", "Leila"), "version", 0)).andExpect(status().isOk());

        kine.get("/api/v1/audit-logs?action=READ_PATIENT").andExpect(jsonPath("$.content[0].ressourceLibelle").value("Imaginaire Leila"));
        kine.get("/api/v1/audit-logs?action=CREATE_PATIENT").andExpect(jsonPath("$.content[0].ressourceLibelle").value("Imaginaire Leila"));
    }

    @Test
    void s1_9_un_patient_archive_donne_un_libelle_nul_sans_erreur() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID id = creer(secretaire, corps("Fictif", "Rafik"));
        secretaire.get(API + "/" + id);
        proprietaire().update("update patient set archive_le = now() where id = ?", id);

        connecte("kine.a@a.example.test").get("/api/v1/audit-logs?action=READ_PATIENT").andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].patientId").value(id.toString()))
                .andExpect(jsonPath("$.content[0].ressourceLibelle").value(nullValue()));
    }

    @Test
    void s1_9_un_patient_inexistant_ou_d_un_autre_cabinet_donne_un_libelle_nul_et_ne_divulgue_aucun_nom() throws Exception {
        UUID idB = creer(connecte("secretaire.b@b.example.test"), corps("Cabinetb", "Secret"));
        ligneAudit(cabinetA.id(), kineA.id(), idB);            // un patient_id de B inséré en SQL dans le journal de A
        ligneAudit(cabinetA.id(), kineA.id(), UUID.randomUUID()); // un patient qui n'existe pas

        var r = connecte("kine.a@a.example.test").get("/api/v1/audit-logs?action=READ_PATIENT").andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].ressourceLibelle").value(nullValue()))
                .andExpect(jsonPath("$.content[1].ressourceLibelle").value(nullValue()));
        assertThat(texte(r)).doesNotContain("Cabinetb").doesNotContain("Secret");
    }

    // ---- S1-10 ----

    @Test
    void s1_10_la_secretaire_recoit_403_sur_le_journal_sans_aucun_nom_dans_la_reponse() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID id = creer(secretaire, corps("Fictif", "Amel"));
        secretaire.get(API + "/" + id);

        var r = secretaire.get("/api/v1/audit-logs").andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
        assertThat(texte(r)).doesNotContain("Fictif").doesNotContain("Amel");
        secretaire.get("/api/v1/audit-logs?patientId=" + id).andExpect(status().isForbidden());
        assertThat(compterAudit(cabinetA.id(), "READ_AUDIT")).isZero();
    }

    @Test
    void s1_10_la_consultation_du_journal_par_le_kine_est_elle_meme_auditee_y_compris_avec_le_filtre_patient() throws Exception {
        ClientHttp kine = connecte("kine.a@a.example.test");
        UUID id = creer(kine, corps("Fictif", "Amel"));

        kine.get("/api/v1/audit-logs").andExpect(status().isOk());
        kine.get("/api/v1/audit-logs?patientId=" + id).andExpect(status().isOk());

        assertThat(compterAudit(cabinetA.id(), "READ_AUDIT")).isEqualTo(2);
        assertThat(compter("select count(*) from audit_log where action = 'READ_AUDIT' and details->>'patientId' = ?", id.toString())).isEqualTo(1);
    }

    // ---- filtre patientId ----

    @Test
    void le_filtre_patientId_ne_renvoie_que_les_lignes_de_ce_patient_du_cabinet() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID p1 = creer(secretaire, corps("Fictif", "Un"));
        UUID p2 = creer(secretaire, corps("Fictif", "Deux"));
        secretaire.get(API + "/" + p1);
        secretaire.get(API + "/" + p1);
        secretaire.get(API + "/" + p2);
        ClientHttp kine = connecte("kine.a@a.example.test");

        kine.get("/api/v1/audit-logs?patientId=" + p1).andExpect(jsonPath("$.totalElements").value(3)) // création + 2 lectures
                .andExpect(jsonPath("$.content[0].ressourceLibelle").value("Fictif Un"));
        kine.get("/api/v1/audit-logs?patientId=" + p2 + "&action=READ_PATIENT").andExpect(jsonPath("$.totalElements").value(1));
        kine.get("/api/v1/audit-logs?patientId=" + UUID.randomUUID()).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        kine.get("/api/v1/audit-logs?patientId=pas-un-uuid").andExpect(status().isBadRequest());
    }

    // ---- port NomsPatients ----

    @Test
    void un_seul_bean_NomsPatients_et_c_est_PatientNoms() {
        assertThat(contexte.getBeansOfType(NomsPatients.class)).hasSize(1).allSatisfy((nom, bean) -> assertThat(bean).isInstanceOf(PatientNoms.class));
    }

    @Test
    void noms_resout_nom_prenom_par_lot_et_ignore_inconnus_archives_et_autres_cabinets() throws Exception {
        UUID a1 = creer(connecte("secretaire.a@a.example.test"), corps("Fictif", "Un"));
        UUID a2 = creer(connecte("secretaire.a@a.example.test"), corps("Fictif", "Deux"));
        UUID archive = creer(connecte("secretaire.a@a.example.test"), corps("Fictif", "Rafik"));
        UUID b1 = creer(connecte("secretaire.b@b.example.test"), corps("Imaginaire", "Trois"));
        proprietaire().update("update patient set archive_le = now() where id = ?", archive);

        Map<UUID, String> noms = pour(cabinetA.id(), () -> nomsPatients.noms(cabinetA.id(), List.of(a1, a2, archive, b1, UUID.randomUUID())));
        assertThat(noms).containsOnly(Map.entry(a1, "Fictif Un"), Map.entry(a2, "Fictif Deux"));
        assertThat(pour(cabinetA.id(), () -> nomsPatients.noms(cabinetA.id(), List.of()))).isEmpty();
    }

    @Test
    void noms_pour_un_autre_cabinet_donne_une_carte_vide_dans_les_deux_sens() throws Exception {
        UUID idA = creer(connecte("secretaire.a@a.example.test"), corps("Fictif", "Amel"));
        UUID idB = creer(connecte("secretaire.b@b.example.test"), corps("Imaginaire", "Sami"));

        assertThat(pour(cabinetB.id(), () -> nomsPatients.noms(cabinetB.id(), List.of(idA)))).isEmpty();
        assertThat(pour(cabinetA.id(), () -> nomsPatients.noms(cabinetA.id(), List.of(idB)))).isEmpty();
        // échec fermé : on demande le cabinet A alors que l'identité courante est celle de B
        assertThat(pour(cabinetB.id(), () -> nomsPatients.noms(cabinetA.id(), List.of(idA)))).isEmpty();
        assertThat(pour(cabinetA.id(), () -> nomsPatients.noms(cabinetB.id(), List.of(idB)))).isEmpty();
        // sans identité du tout
        assertThat(pour(TenantContext.AUCUN, () -> nomsPatients.noms(cabinetA.id(), List.of(idA)))).isEmpty();
    }
}
