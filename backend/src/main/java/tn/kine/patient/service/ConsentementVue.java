package tn.kine.patient.service;

import java.time.Instant;
import java.util.UUID;

/** Consentement tel que montré à l'API : qui l'a recueilli (nom résolu à la lecture) et quand. */
public record ConsentementVue(UUID id, String versionTexte, Instant recueilliLe, UUID recueilliParId, String recueilliParNom, Instant retireLe) {
    @Override public String toString() { return "ConsentementVue[" + id + "]"; }
}
