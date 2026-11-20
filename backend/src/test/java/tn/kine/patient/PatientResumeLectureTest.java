package tn.kine.patient;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.patient.service.PatientPourPec;
import tn.kine.patient.service.PatientResume;
import tn.kine.patient.service.PatientResumeLecture;
import tn.kine.support.ClientHttp;

/** Interface publique du module patient pour les autres modules (S3, S4, S6a) : aucune entité exposée, 404 hors cabinet. Données FICTIVES. */
class PatientResumeLectureTest extends PatientTestBase {

    @Autowired PatientResumeLecture lecture;

    private <T> T pour(UUID cabinetId, Supplier<T> action) {
        return TenantContext.executerPour(cabinetId, action);
    }

    @Test
    void resume_donne_identite_consentement_et_champs_manquants_sans_piece_ni_affiliation() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID id = creer(secretaire, corps("Fictif", "Amel"));

        PatientResume r = pour(cabinetA.id(), () -> lecture.resume(id)).orElseThrow();
        assertThat(r.nom()).isEqualTo("Fictif");
        assertThat(r.prenom()).isEqualTo("Amel");
        assertThat(r.consentementRecueilli()).isFalse();
        assertThat(r.champsManquants()).containsExactly(ChampManquant.PIECE_IDENTITE, ChampManquant.PRESCRIPTEUR_OU_PATHOLOGIE);
        assertThat(r.toString()).doesNotContain("Fictif").doesNotContain("Amel");

        secretaire.post("/api/v1/patients/" + id + "/consentements", Map.of("versionTexte", "2026-11-BROUILLON"));
        assertThat(pour(cabinetA.id(), () -> lecture.resume(id)).orElseThrow().consentementRecueilli()).isTrue();
    }

    @Test
    void resumes_par_lot_ignore_les_inconnus_et_les_autres_cabinets() throws Exception {
        UUID a1 = creer(connecte("secretaire.a@a.example.test"), corps("Fictif", "Un"));
        UUID a2 = creer(connecte("secretaire.a@a.example.test"), corps("Fictif", "Deux"));
        UUID b1 = creer(connecte("secretaire.b@b.example.test"), corps("Fictif", "Trois"));

        Map<UUID, PatientResume> r = pour(cabinetA.id(), () -> lecture.resumes(List.of(a1, a2, b1, UUID.randomUUID())));
        assertThat(r).containsOnlyKeys(a1, a2);
        assertThat(pour(cabinetA.id(), () -> lecture.resumes(List.of()))).isEmpty();
    }

    @Test
    void pourPec_dechiffre_l_affiliation_par_defaut_et_le_type() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID id = creer(secretaire, avec(corps("Fictif", "Amel"), "numeroAffiliation", "99000001", "typeAssure", "AYANT_DROIT"));

        PatientPourPec p = pour(cabinetA.id(), () -> lecture.pourPec(id)).orElseThrow();
        assertThat(p.id()).isEqualTo(id);
        assertThat(p.nom()).isEqualTo("Fictif");
        assertThat(p.typeAssure()).isEqualTo(TypeAssure.AYANT_DROIT);
        assertThat(p.affiliationParDefaut()).isEqualTo("99000001");
        assertThat(p.consentementRecueilli()).isFalse();
        assertThat(p.toString()).doesNotContain("99000001").doesNotContain("Fictif");
    }

    @Test
    void pourPec_est_nul_pour_l_affiliation_d_un_patient_hors_cnam() throws Exception {
        UUID id = creer(connecte("secretaire.a@a.example.test"), corps("Simulé", "Mariem"));

        PatientPourPec p = pour(cabinetA.id(), () -> lecture.pourPec(id)).orElseThrow();
        assertThat(p.affiliationParDefaut()).isNull();
        assertThat(p.typeAssure()).isNull();
    }

    @Test
    void vide_pour_un_autre_cabinet_et_pour_un_patient_archive() throws Exception {
        UUID idA = creer(connecte("secretaire.a@a.example.test"), avec(corps("Fictif", "Amel"), "numeroAffiliation", "99000001"));
        UUID archive = creer(connecte("secretaire.a@a.example.test"), corps("Fictif", "Rafik"));
        proprietaire().update("update patient set archive_le = now() where id = ?", archive);

        assertThat(pour(cabinetB.id(), () -> lecture.resume(idA))).isEmpty();
        assertThat(pour(cabinetB.id(), () -> lecture.pourPec(idA))).isEmpty();
        assertThat(pour(cabinetB.id(), () -> lecture.resumes(List.of(idA)))).isEmpty();
        assertThat(pour(cabinetA.id(), () -> lecture.resume(archive))).isEmpty();
        assertThat(pour(cabinetA.id(), () -> lecture.pourPec(archive))).isEmpty();
        assertThat(pour(TenantContext.AUCUN, () -> lecture.resume(idA))).isEmpty();
    }

    @Test
    void le_consentement_suit_le_dernier_consentement_non_retire() throws Exception {
        ClientHttp secretaire = connecte("secretaire.a@a.example.test");
        UUID id = creer(secretaire, corps("Fictif", "Amel"));
        secretaire.post("/api/v1/patients/" + id + "/consentements", Map.of("versionTexte", "2026-11-BROUILLON"));
        assertThat(pour(cabinetA.id(), () -> lecture.pourPec(id)).orElseThrow().consentementRecueilli()).isTrue();

        secretaire.delete("/api/v1/patients/" + id + "/consentements/courant");
        Optional<PatientPourPec> apres = pour(cabinetA.id(), () -> lecture.pourPec(id));
        assertThat(apres.orElseThrow().consentementRecueilli()).isFalse();
    }
}
