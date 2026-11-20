package tn.kine.patient.service;

import tn.kine.patient.domain.Patient;

/** Construction du résumé public d'un patient (fonction pure : partagée sans passer par un bean proxifié). */
final class Resumes {

    private Resumes() {}

    static PatientResume de(Patient p, boolean consentementRecueilli, PolitiquePatient politique) {
        return new PatientResume(p.getId(), p.getNom(), p.getPrenom(), p.getTelephone(), p.getDateNaissance(), consentementRecueilli,
                FicheCompletude.champsManquants(p, politique));
    }
}
