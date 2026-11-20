package tn.kine.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.test.context.ActiveProfiles;
import tn.kine.commun.crypto.AesGcmCipher;
import tn.kine.commun.crypto.DomaineIndex;
import tn.kine.commun.crypto.Hmac;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.patient.service.PatientDemo;
import tn.kine.patient.service.PatientPourPec;
import tn.kine.patient.service.PatientResume;
import tn.kine.patient.service.PatientResumeLecture;
import tn.kine.support.AbstractApiTest;
import tn.kine.support.ClientHttp;

/** Jeu de démonstration S2 : 20 patients fictifs (plan S2 section 6). Aucune donnée réelle : noms inventés, pièces et affiliations manifestement fausses. */
@ActiveProfiles("demo")
class DonneesDemoPatientsTest extends AbstractApiTest {

    private static final String MDP_DEMO = "Demo-Fictif-2026";

    @Autowired DemoDataLoader demo;
    @Autowired PatientResumeLecture lecture;
    @Value("${kine.crypto.data-key-v1}") String cleDonnees;
    @Value("${kine.crypto.bidx-key-v1}") String cleIndex;

    private int compter(String sql, Object... args) {
        Integer n = proprietaire().queryForObject(sql, Integer.class, args);
        return n == null ? 0 : n;
    }

    private UUID cabinet(String nom) {
        return proprietaire().queryForObject("select id from cabinet where nom = ?", UUID.class, nom);
    }

    private UUID cabinetA() { return cabinet(DemoDataLoader.NOM_CABINET); }

    private UUID cabinetB() { return cabinet(DemoDataLoader.NOM_CABINET_B); }

    @Test
    void vingt_patients_dont_douze_avec_cnam_et_huit_hors_cnam() {
        demo.charger();
        UUID a = cabinetA();
        assertThat(compter("select count(*) from patient where cabinet_id = ?", a)).isEqualTo(20);
        assertThat(compter("select count(*) from patient where cabinet_id = ? and numero_affiliation_chiffre is not null", a)).isEqualTo(12);
        assertThat(compter("select count(*) from patient where cabinet_id = ? and numero_affiliation_chiffre is null and type_assure is null", a)).isEqualTo(8);
        assertThat(compter("select count(*) from patient where cabinet_id = ? and type_piece = 'PASSEPORT'", a)).isEqualTo(2);
        assertThat(compter("select count(*) from patient where cabinet_id = ? and archive_le is not null", a)).isEqualTo(1);
        assertThat(compter("select count(*) from patient where cabinet_id = ? and date_naissance is null", a)).isEqualTo(1);
        assertThat(compter("select count(*) from patient where cabinet_id = ? and nom = 'تجريبي'", a)).isEqualTo(1);
    }

    @Test
    void consentements_17_donnes_2_non_recueillis_1_retire() {
        demo.charger();
        UUID a = cabinetA();
        assertThat(compter("select count(*) from consentement c where c.cabinet_id = ? and c.retire_le is null", a)).isEqualTo(17);
        assertThat(compter("select count(*) from consentement c where c.cabinet_id = ? and c.retire_le is not null", a)).isEqualTo(1);
        assertThat(compter("select count(*) from patient p where p.cabinet_id = ? and not exists (select 1 from consentement c where c.patient_id = p.id)", a)).isEqualTo(2);
        assertThat(compter("select count(*) from consentement where cabinet_id = ? and version_texte <> '2026-11-BROUILLON'", a)).isZero();
    }

    @Test
    void quatre_fiches_incompletes_et_consentement_selon_le_dernier_consentement_non_retire() {
        demo.charger();
        UUID a = cabinetA();
        List<String> codes = List.of("P01", "P02", "P03", "P04", "P05", "P06", "P07", "P08", "P09", "P10", "P11", "P12", "P13", "P14", "P15", "P16",
                "P17", "P18", "P19", "P20");
        Map<UUID, PatientResume> resumes = TenantContext.executerPour(a, () -> lecture.resumes(codes.stream().map(PatientDemo::idDe).toList()));
        assertThat(resumes).hasSize(19).doesNotContainKey(PatientDemo.idDe("P19")); // P19 archivé : « patient indisponible »
        Set<String> incompletes = new TreeSet<>();
        Set<String> sansConsentement = new TreeSet<>();
        for (String code : codes) {
            PatientResume r = resumes.get(PatientDemo.idDe(code));
            if (r == null) continue;
            if (!r.champsManquants().isEmpty()) incompletes.add(code);
            if (!r.consentementRecueilli()) sansConsentement.add(code);
        }
        assertThat(incompletes).containsExactly("P03", "P11", "P12", "P13");
        assertThat(sansConsentement).containsExactly("P03", "P10", "P14");
    }

    @Test
    void les_donnees_sensibles_sont_chiffrees_et_indexees_jamais_en_clair() {
        demo.charger();
        List<Map<String, Object>> lignes = proprietaire().queryForList(
                "select numero_piece_chiffre, piece_bidx, numero_affiliation_chiffre, affiliation_bidx, recherche from patient");
        assertThat(lignes).hasSize(23); // 20 du cabinet A, 3 du cabinet B
        for (Map<String, Object> l : lignes) {
            String piece = (String) l.get("numero_piece_chiffre");
            if (piece != null) assertThat(piece).startsWith("v2:").doesNotContain("0000").doesNotContain("XX000");
            String aff = (String) l.get("numero_affiliation_chiffre");
            if (aff != null) assertThat(aff).startsWith("v2:").doesNotContain("9900");
            assertThat((String) l.get("recherche")).doesNotContain("xx000");
        }
    }

    @Test
    void trois_patients_partagent_l_affiliation_99000001_un_principal_et_deux_ayants_droit() throws Exception {
        demo.charger();
        UUID a = cabinetA();
        assertThat(compter("select count(distinct affiliation_bidx) from patient where cabinet_id = ? and nom = 'Fictif' and prenom in ('Amel','Karim','Nour')", a)).isEqualTo(1);
        assertThat(proprietaire().queryForList("select type_assure from patient where cabinet_id = ? and nom = 'Fictif' and prenom in ('Amel','Karim','Nour') order by prenom", String.class, a))
                .containsExactly("ASSURE_PRINCIPAL", "AYANT_DROIT", "AYANT_DROIT");
        ClientHttp kine = connecteDemo("kine@example.test");
        kine.get("/api/v1/patients?numeroAffiliation=99000001").andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(3));
    }

    @Test
    void les_identifiants_sont_deterministes_et_les_valeurs_se_relisent_avec_les_cles_fictives_stables() {
        demo.charger();
        UUID a = cabinetA();
        assertThat(proprietaire().queryForObject("select id from patient where cabinet_id = ? and nom = 'Fictif' and prenom = 'Amel'", UUID.class, a))
                .isEqualTo(PatientDemo.idDe("P01"));
        assertThat(PatientDemo.idDe("P01")).isNotEqualTo(PatientDemo.idDe("P02")).isEqualTo(PatientDemo.idDe("P01"));
        // « après redémarrage » : un chiffreur et un index construits à neuf avec les mêmes clés fictives relisent les valeurs stockées
        AesGcmCipher neuf = new AesGcmCipher("v1", Map.of("v1", cleDonnees));
        Hmac index = new Hmac(cleIndex);
        Map<String, Object> ligne = proprietaire().queryForMap("select numero_piece_chiffre, piece_bidx, numero_affiliation_chiffre, affiliation_bidx from patient where id = ?",
                PatientDemo.idDe("P01"));
        assertThat(neuf.dechiffrer((String) ligne.get("numero_piece_chiffre"), "patient.numero_piece")).isEqualTo("00000001");
        assertThat(neuf.dechiffrer((String) ligne.get("numero_affiliation_chiffre"), "patient.numero_affiliation")).isEqualTo("99000001");
        assertThat(index.indexAveugle(a, DomaineIndex.CIN, "00000001")).isEqualTo(ligne.get("piece_bidx"));
        assertThat(index.indexAveugle(a, DomaineIndex.AFFILIATION, "99000001")).isEqualTo(ligne.get("affiliation_bidx"));
    }

    @Test
    void rechargement_sans_doublon_ni_ecriture_supplementaire() {
        demo.charger();
        int patients = compter("select count(*) from patient");
        int consentements = compter("select count(*) from consentement");
        int audit = compter("select count(*) from audit_log");
        List<UUID> ids = proprietaire().queryForList("select id from patient order by id", UUID.class);
        Map<UUID, String> versions = new HashMap<>();
        proprietaire().queryForList("select id, version from patient").forEach(m -> versions.put((UUID) m.get("id"), String.valueOf(m.get("version"))));

        demo.charger();
        demo.charger();

        assertThat(compter("select count(*) from patient")).isEqualTo(patients).isEqualTo(23);
        assertThat(compter("select count(*) from consentement")).isEqualTo(consentements);
        assertThat(compter("select count(*) from audit_log")).isEqualTo(audit);
        assertThat(proprietaire().queryForList("select id from patient order by id", UUID.class)).isEqualTo(ids);
        proprietaire().queryForList("select id, version from patient").forEach(m -> assertThat(String.valueOf(m.get("version"))).isEqualTo(versions.get((UUID) m.get("id"))));
    }

    @Test
    void cabinet_b_a_trois_patients_dont_une_fiche_de_meme_piece_que_p08_sans_aucun_avertissement() throws Exception {
        demo.charger();
        UUID a = cabinetA();
        UUID b = cabinetB();
        assertThat(compter("select count(*) from patient where cabinet_id = ?", b)).isEqualTo(3);
        ClientHttp kineB = connecteDemo("kine-b@example.test");
        ClientHttp kineA = connecteDemo("kine@example.test");

        kineB.get("/api/v1/patients").andExpect(jsonPath("$.totalElements").value(3));
        kineB.get("/api/v1/patients?q=ben sal").andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].nom").value("Ben Salah"));
        kineB.get("/api/v1/patients?q=fictif").andExpect(jsonPath("$.totalElements").value(0)); // aucun patient du cabinet A
        kineB.get("/api/v1/patients/" + PatientDemo.idDe("B01")).andExpect(jsonPath("$.numeroPiece").value("00000008"));
        kineB.get("/api/v1/patients/" + PatientDemo.idDe("P08")).andExpect(status().isNotFound());

        kineA.get("/api/v1/patients?size=100").andExpect(jsonPath("$.totalElements").value(19)); // P19 archivé exclu
        kineA.get("/api/v1/patients?q=ben sal").andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].id").value(PatientDemo.idDe("P08").toString()));
        kineA.get("/api/v1/patients/" + PatientDemo.idDe("B01")).andExpect(status().isNotFound());
        // même pièce 00000008 des deux côtés, index aveugles différents (non corrélables en lisant la base)
        assertThat(proprietaire().queryForObject("select piece_bidx from patient where id = ?", String.class, PatientDemo.idDe("P08")))
                .isNotEqualTo(proprietaire().queryForObject("select piece_bidx from patient where id = ?", String.class, PatientDemo.idDe("B01")));
        assertThat(a).isNotEqualTo(b);
    }

    @Test
    void recherche_insensible_aux_accents_nom_arabe_et_patient_archive_absent() throws Exception {
        demo.charger();
        ClientHttp kine = connecteDemo("kine@example.test");
        kine.get("/api/v1/patients?q=hedi").andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].nom").value("Bouazza"));
        kine.get("/api/v1/patients?q=تجريبي").andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].prenom").value("سلمى"));
        kine.get("/api/v1/patients?q=rafik").andExpect(jsonPath("$.totalElements").value(0));
        kine.get("/api/v1/patients/" + PatientDemo.idDe("P01")).andExpect(jsonPath("$.nom").value("Fictif")).andExpect(jsonPath("$.numeroPiece").value("00000001"))
                .andExpect(jsonPath("$.numeroAffiliation").value("99000001")).andExpect(jsonPath("$.typeAssure").value("ASSURE_PRINCIPAL"));
        kine.get("/api/v1/patients/" + PatientDemo.idDe("P19")).andExpect(status().isNotFound());
    }

    @Test
    void toutes_les_valeurs_sont_manifestement_fictives() throws Exception {
        demo.charger();
        UUID a = cabinetA();
        for (Map<String, Object> l : proprietaire().queryForList("select nom, prenom, telephone, adresse from patient where cabinet_id = ?", a)) {
            assertThat((String) l.get("telephone")).matches("00 000 \\d{3}");
            if (l.get("adresse") != null) assertThat((String) l.get("adresse")).contains("Imaginaire");
        }
        ClientHttp kine = connecteDemo("kine@example.test");
        for (int i = 1; i <= 20; i++) {
            if (i == 19) continue;
            String code = String.format("P%02d", i);
            var r = kine.get("/api/v1/patients/" + PatientDemo.idDe(code)).andExpect(status().isOk());
            String piece = com.jayway.jsonpath.JsonPath.read(r.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8), "$.numeroPiece");
            if (piece != null) assertThat(piece).matches("0000\\d{4}|XX000\\d{3}");
            String aff = com.jayway.jsonpath.JsonPath.read(r.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8), "$.numeroAffiliation");
            if (aff != null) assertThat(aff).matches("9900\\d{4}");
        }
    }

    @Test
    void le_journal_de_demo_a_des_lignes_de_patient_sans_nom_stocke_et_le_patient_archive_est_indisponible() throws Exception {
        demo.charger();
        UUID a = cabinetA();
        assertThat(compter("select count(*) from audit_log where cabinet_id = ? and patient_id is not null and action in ('READ_PATIENT','CREATE_PATIENT')", a))
                .isGreaterThanOrEqualTo(8);
        for (String ligne : proprietaire().queryForList("select row_to_json(l)::text from audit_log l where patient_id is not null", String.class)) {
            assertThat(ligne.toLowerCase()).doesNotContain("fictif").doesNotContain("amel").doesNotContain("rafik");
        }
        ClientHttp kine = connecteDemo("kine@example.test");
        kine.get("/api/v1/audit-logs?patientId=" + PatientDemo.idDe("P19")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.content[0].ressourceLibelle").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.content[0].patientId").value(PatientDemo.idDe("P19").toString()));
        kine.get("/api/v1/audit-logs?patientId=" + PatientDemo.idDe("P01")).andExpect(jsonPath("$.content[0].ressourceLibelle").value("Fictif Amel"));
    }

    @Test
    void pourPec_de_p01_porte_l_affiliation_par_defaut_et_celle_d_un_patient_hors_cnam_est_nulle() {
        demo.charger();
        PatientPourPec p01 = TenantContext.executerPour(cabinetA(), () -> lecture.pourPec(PatientDemo.idDe("P01"))).orElseThrow();
        PatientPourPec p08 = TenantContext.executerPour(cabinetA(), () -> lecture.pourPec(PatientDemo.idDe("P08"))).orElseThrow();
        assertThat(p01.affiliationParDefaut()).isEqualTo("99000001");
        assertThat(p08.affiliationParDefaut()).isNull();
        assertThat(p08.typeAssure()).isNull();
    }

    private ClientHttp connecteDemo(String email) throws Exception {
        ClientHttp c = client();
        c.login(email, MDP_DEMO).andExpect(status().isOk());
        return c;
    }
}
