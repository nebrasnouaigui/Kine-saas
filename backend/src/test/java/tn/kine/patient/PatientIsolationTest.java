package tn.kine.patient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.ClientHttp;

/**
 * Matrice d'isolation entre cabinets (plan S2 section 5), DANS LES DEUX SENS (A vers B puis B vers A), pour la secrétaire ET le kiné
 * de l'intrus. La réponse à l'identifiant d'un patient d'un autre cabinet doit être IDENTIQUE à celle d'un identifiant inexistant
 * (même statut, même corps). Aucun comptage, aucun doublon, aucune ligne de journal ne traverse la frontière. Données FICTIVES.
 */
class PatientIsolationTest extends PatientTestBase {

    private static final Map<String, Object> TEXTE = Map.of("versionTexte", "2026-11-BROUILLON");

    private record Cote(String secretaire, String kine) {}

    private static final Cote A = new Cote("secretaire.a@a.example.test", "kine.a@a.example.test");
    private static final Cote B = new Cote("secretaire.b@b.example.test", "kine.b@b.example.test");

    private static Cote proprietaire(boolean aVersB) { return aVersB ? A : B; }

    private static Cote intrus(boolean aVersB) { return aVersB ? B : A; }

    private UUID cabinetDe(Cote c) { return c == A ? cabinetA.id() : cabinetB.id(); }

    private UUID patientDuProprietaire(Cote proprio) throws Exception {
        ClientHttp s = connecte(proprio.secretaire());
        UUID id = creer(s, avec(corps("Fictif", "Amel", "00 000 777"), "typePiece", "CIN", "numeroPiece", "00000001",
                "numeroAffiliation", "99000001", "typeAssure", "ASSURE_PRINCIPAL"));
        s.post(API + "/" + id + "/consentements", TEXTE).andExpect(status().isCreated());
        s.get(API + "/" + id).andExpect(status().isOk()); // une ligne READ_PATIENT dans le journal du propriétaire
        return id;
    }

    /** Corps de la réponse, l'identifiant demandé (reflété dans « instance ») étant neutralisé : tout le reste doit être identique. */
    private static String corpsReponse(ResultActions r, int statut) throws Exception {
        r.andExpect(status().is(statut));
        return texte(r).replaceAll("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}", "<id>");
    }

    @ParameterizedTest(name = "A vers B = {0}")
    @ValueSource(booleans = {true, false})
    void lecture_modification_et_consentements_donnent_404_identique_a_un_identifiant_inexistant(boolean aVersB) throws Exception {
        Cote proprio = proprietaire(aVersB);
        UUID id = patientDuProprietaire(proprio);
        for (String email : List.of(intrus(aVersB).secretaire(), intrus(aVersB).kine())) {
            ClientHttp intrus = connecte(email);
            UUID inconnu = UUID.randomUUID();
            Map<String, Object> modif = avec(corps("Pirate", "Intrus"), "version", 0);

            assertThat(corpsReponse(intrus.get(API + "/" + id), 404)).isEqualTo(corpsReponse(intrus.get(API + "/" + inconnu), 404));
            assertThat(corpsReponse(intrus.put(API + "/" + id, modif), 404)).isEqualTo(corpsReponse(intrus.put(API + "/" + inconnu, modif), 404));
            assertThat(corpsReponse(intrus.post(API + "/" + id + "/consentements", TEXTE), 404))
                    .isEqualTo(corpsReponse(intrus.post(API + "/" + inconnu + "/consentements", TEXTE), 404));
            assertThat(corpsReponse(intrus.delete(API + "/" + id + "/consentements/courant"), 404))
                    .isEqualTo(corpsReponse(intrus.delete(API + "/" + inconnu + "/consentements/courant"), 404));
            intrus.get(API + "/" + id).andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE"));
        }
        // rien n'a bougé chez le propriétaire
        assertThat(proprietaire().queryForObject("select nom from patient where id = ?", String.class, id)).isEqualTo("Fictif");
        assertThat(proprietaire().queryForObject("select version from patient where id = ?", Long.class, id)).isZero();
        assertThat(compter("select count(*) from consentement where patient_id = ?", id)).isEqualTo(1);
        assertThat(compter("select count(*) from consentement where patient_id = ? and retire_le is null", id)).isEqualTo(1);
        assertThat(compter("select count(*) from patient where cabinet_id = ?", cabinetDe(intrus(aVersB)))).isZero();
    }

    @ParameterizedTest(name = "A vers B = {0}")
    @ValueSource(booleans = {true, false})
    void les_recherches_ne_revelent_aucun_indice_d_existence_ni_comptage(boolean aVersB) throws Exception {
        Cote proprio = proprietaire(aVersB);
        patientDuProprietaire(proprio);
        for (String email : List.of(intrus(aVersB).secretaire(), intrus(aVersB).kine())) {
            ClientHttp intrus = connecte(email);
            String videReference = corpsReponse(intrus.get(API + "?q=aucunpatientdecenom"), 200);
            for (String url : List.of("?q=Fictif", "?q=amel", "?q=00000777", "?numeroPiece=00000001", "?numeroPiece=00000001&typePiece=CIN",
                    "?numeroAffiliation=99000001", "?numeroAffiliation=99 000 001", "")) {
                intrus.get(API + url).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0)).andExpect(jsonPath("$.content", hasSize(0)));
            }
            assertThat(corpsReponse(intrus.get(API + "?q=Fictif"), 200)).isEqualTo(videReference);
            assertThat(corpsReponse(intrus.get(API + "?numeroAffiliation=99000001"), 200))
                    .isEqualTo(corpsReponse(intrus.get(API + "?numeroAffiliation=99000099"), 200));
        }
    }

    @ParameterizedTest(name = "A vers B = {0}")
    @ValueSource(booleans = {true, false})
    void creer_avec_la_piece_ou_l_affiliation_d_un_autre_cabinet_reussit_sans_jamais_reveler_un_doublon(boolean aVersB) throws Exception {
        Cote proprio = proprietaire(aVersB);
        patientDuProprietaire(proprio);
        ClientHttp intrus = connecte(intrus(aVersB).secretaire());

        ResultActions r = intrus.post(API, avec(corps("Fictif", "Amel", "00 000 777"), "typePiece", "CIN", "numeroPiece", "00000001",
                "numeroAffiliation", "99000001", "typeAssure", "ASSURE_PRINCIPAL")).andExpect(status().isCreated());
        assertThat(texte(r)).doesNotContain("patientsExistants").doesNotContain("champsEnDoublon").doesNotContain("DOUBLON");
        assertThat(compter("select count(*) from patient where cabinet_id = ?", cabinetDe(intrus(aVersB)))).isEqualTo(1);
        assertThat(compter("select count(*) from patient where cabinet_id = ?", cabinetDe(proprio))).isEqualTo(1);
    }

    @ParameterizedTest(name = "A vers B = {0}")
    @ValueSource(booleans = {true, false})
    void le_journal_de_l_intrus_ne_contient_ni_ligne_ni_libelle_du_proprietaire(boolean aVersB) throws Exception {
        Cote proprio = proprietaire(aVersB);
        UUID id = patientDuProprietaire(proprio);
        ClientHttp kineIntrus = connecte(intrus(aVersB).kine());

        kineIntrus.get("/api/v1/audit-logs?patientId=" + id).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.content", hasSize(0)));
        ResultActions tout = kineIntrus.get("/api/v1/audit-logs?size=100").andExpect(status().isOk());
        assertThat(texte(tout)).doesNotContain(id.toString()).doesNotContain("Fictif").doesNotContain("Amel").doesNotContain("PATIENT");
        // et le propriétaire, lui, voit sa ligne avec le nom
        connecte(proprio.kine()).get("/api/v1/audit-logs?patientId=" + id).andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].ressourceLibelle").value("Fictif Amel"));
    }

    @Test
    void le_journal_reste_etanche_meme_si_une_ligne_de_a_designe_un_patient_de_b() throws Exception {
        UUID idB = patientDuProprietaire(B);
        proprietaire().update("insert into audit_log (id, cabinet_id, utilisateur_id, action, ressource_type, ressource_id, patient_id, occurred_at)"
                + " values (?,?,?,?,?,?,?, now())", UUID.randomUUID(), cabinetA.id(), kineA.id(), "READ_PATIENT", "PATIENT", idB, idB);

        ResultActions r = connecte(A.kine()).get("/api/v1/audit-logs?patientId=" + idB).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].ressourceLibelle").value(org.hamcrest.Matchers.nullValue()));
        assertThat(texte(r)).doesNotContain("Fictif").doesNotContain("Amel");
    }

    @Test
    void sans_authentification_tous_les_endpoints_patient_repondent_401() throws Exception {
        UUID id = patientDuProprietaire(A);
        ClientHttp anonyme = client();
        anonyme.get("/api/v1/config"); // pose le cookie CSRF, comme le navigateur
        anonyme.get(API).andExpect(status().isUnauthorized());
        anonyme.get(API + "/" + id).andExpect(status().isUnauthorized());
        anonyme.post(API, corps("Fictif", "Amel")).andExpect(status().isUnauthorized());
        anonyme.put(API + "/" + id, avec(corps("Fictif", "Amel"), "version", 0)).andExpect(status().isUnauthorized());
        anonyme.post(API + "/" + id + "/consentements", TEXTE).andExpect(status().isUnauthorized());
        anonyme.delete(API + "/" + id + "/consentements/courant").andExpect(status().isUnauthorized());
        anonyme.get("/api/v1/audit-logs?patientId=" + id).andExpect(status().isUnauthorized());
        assertThat(compter("select count(*) from patient")).isEqualTo(1);
    }
}
