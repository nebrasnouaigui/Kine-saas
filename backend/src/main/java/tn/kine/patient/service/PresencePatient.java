package tn.kine.patient.service;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.patient.domain.PatientRepository;

/** Question booléenne posée par les premiers pas (S-UI-4a) : le cabinet a-t-il au moins un patient non archivé ? Aucun patient n'est chargé ni renvoyé ; aucun audit. */
@Service
public class PresencePatient {

    private final PatientRepository patients;

    public PresencePatient(PatientRepository patients) {
        this.patients = patients;
    }

    @Transactional(readOnly = true)
    public boolean auMoinsUnNonArchive(UUID cabinetId) {
        return patients.existsByCabinetIdAndArchiveLeIsNull(cabinetId);
    }
}
