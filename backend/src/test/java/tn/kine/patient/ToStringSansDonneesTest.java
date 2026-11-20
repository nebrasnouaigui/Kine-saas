package tn.kine.patient;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tn.kine.patient.api.PatientController.ConsentementDto;
import tn.kine.patient.api.PatientController.PatientDto;
import tn.kine.patient.api.PatientController.PatientEcriture;
import tn.kine.patient.api.PatientController.PatientModification;
import tn.kine.patient.api.PatientController.PatientResumeDto;
import tn.kine.patient.domain.Consentement;
import tn.kine.patient.domain.NomPrenom;
import tn.kine.patient.domain.Patient;
import tn.kine.patient.domain.ValeursPatient;
import tn.kine.patient.service.ConsentementVue;
import tn.kine.patient.service.DonneesPatient;
import tn.kine.patient.service.FichePatient;
import tn.kine.patient.service.PatientPourPec;
import tn.kine.patient.service.PatientResume;

/** Les entités, DTO et records du module patient ne montrent jamais de donnée dans toString() (les logs peuvent les imprimer). FICTIF. */
class ToStringSansDonneesTest {

    private static final String[] SECRETS = {"Zorglub", "Quenelle", "00000101", "00000001", "99000001", "Rue-Imaginaire", "lombalgie-fictive"};
    private static final UUID ID = UUID.randomUUID();

    private static void rien(Object o) {
        assertThat(o.toString()).doesNotContain(SECRETS);
    }

    @Test
    void aucun_toString_ne_revele_de_donnee() {
        ValeursPatient v = new ValeursPatient("Zorglub", "Quenelle", LocalDate.of(1990, 1, 1), "00000101", "Rue-Imaginaire", TypePiece.CIN, "00000001", "b1",
                "99000001", "b2", TypeAssure.ASSURE_PRINCIPAL, "Dr", "lombalgie-fictive", "zorglub quenelle");
        Patient p = Patient.creer(v, Instant.now());
        rien(v);
        rien(p);
        rien(Consentement.recueillir(p.getId(), "2026-11-BROUILLON", ID, Instant.now()));
        rien(new NomPrenom(ID, "Zorglub", "Quenelle"));
        rien(new DonneesPatient("Zorglub", "Quenelle", null, "00000101", "Rue-Imaginaire", TypePiece.CIN, "00000001", "99000001", null, "lombalgie-fictive", "Dr"));
        rien(new PatientEcriture("Zorglub", "Quenelle", null, "00000101", "Rue-Imaginaire", TypePiece.CIN, "00000001", "99000001", null, "lombalgie-fictive", "Dr"));
        rien(new PatientModification("Zorglub", "Quenelle", null, "00000101", "Rue-Imaginaire", TypePiece.CIN, "00000001", "99000001", null, "lombalgie-fictive", "Dr", 0L));
        PatientResume r = new PatientResume(ID, "Zorglub", "Quenelle", "00000101", null, false, List.of());
        rien(r);
        rien(PatientResumeDto.de(r));
        ConsentementVue cv = new ConsentementVue(ID, "2026-11-BROUILLON", Instant.now(), ID, "Zorglub Quenelle", null);
        rien(cv);
        rien(ConsentementDto.de(cv));
        FichePatient f = new FichePatient(ID, "Zorglub", "Quenelle", null, "00000101", "Rue-Imaginaire", TypePiece.CIN, "00000001", "99000001", null,
                "lombalgie-fictive", "Dr", 0, Instant.now(), false, null, List.of());
        rien(f);
        rien(PatientDto.de(f));
        rien(new PatientPourPec(ID, "Zorglub", "Quenelle", null, "99000001", false));
    }
}
