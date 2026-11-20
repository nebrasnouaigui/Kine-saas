package tn.kine.patient.service;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.patient.domain.ConsentementRepository;
import tn.kine.patient.domain.Patient;
import tn.kine.patient.domain.PatientRepository;

/**
 * Implémentation de {@link PatientResumeLecture}. Lecture seule, sans audit : l'appelant audite son propre cas d'usage (par exemple
 * READ_PEC avec patient_id). Le cabinet est celui du contexte (principal authentifié ou {@code TenantContext.executerPour}).
 */
@Service
@Transactional(readOnly = true)
public class PatientLectureService implements PatientResumeLecture {

    private final PatientRepository patients;
    private final ConsentementRepository consentements;
    private final PolitiquePatient politique;

    public PatientLectureService(PatientRepository patients, ConsentementRepository consentements, PolitiquePatient politique) {
        this.patients = patients;
        this.consentements = consentements;
        this.politique = politique;
    }

    @Override
    public Optional<PatientResume> resume(UUID id) {
        UUID cabinetId = TenantContext.courant();
        return patients.findByIdAndCabinetIdAndArchiveLeIsNull(id, cabinetId)
                .map(p -> Resumes.de(p, !consentements.patientsAvecConsentement(cabinetId, List.of(p.getId())).isEmpty(), politique));
    }

    @Override
    public Map<UUID, PatientResume> resumes(Collection<UUID> ids) {
        if (ids.isEmpty()) return Map.of();
        UUID cabinetId = TenantContext.courant();
        List<Patient> trouves = patients.findAllByCabinetIdAndIdInAndArchiveLeIsNull(cabinetId, Set.copyOf(ids));
        if (trouves.isEmpty()) return Map.of();
        Set<UUID> avec = Set.copyOf(consentements.patientsAvecConsentement(cabinetId, trouves.stream().map(Patient::getId).collect(Collectors.toSet())));
        Map<UUID, PatientResume> resultat = new HashMap<>();
        trouves.forEach(p -> resultat.put(p.getId(), Resumes.de(p, avec.contains(p.getId()), politique)));
        return resultat;
    }

    @Override
    public Optional<PatientPourPec> pourPec(UUID id) {
        UUID cabinetId = TenantContext.courant();
        return patients.findByIdAndCabinetIdAndArchiveLeIsNull(id, cabinetId).map(p -> new PatientPourPec(p.getId(), p.getNom(), p.getPrenom(),
                p.getTypeAssure(), p.getNumeroAffiliation(), !consentements.patientsAvecConsentement(cabinetId, List.of(p.getId())).isEmpty()));
    }
}
