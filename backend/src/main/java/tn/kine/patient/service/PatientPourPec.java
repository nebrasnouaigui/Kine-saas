package tn.kine.patient.service;

import java.util.UUID;
import tn.kine.patient.TypeAssure;

/**
 * Ce dont la PEC (S4) a besoin d'un patient pour la pré-saisie. {@code affiliationParDefaut} est déchiffrée seulement ici, nulle si le
 * patient est hors CNAM. L'appelant écrit sa propre ligne d'audit (READ_PEC, avec patient_id). {@code toString()} sans donnée.
 */
public record PatientPourPec(UUID id, String nom, String prenom, TypeAssure typeAssure, String affiliationParDefaut, boolean consentementRecueilli) {
    @Override public String toString() { return "PatientPourPec[" + id + "]"; }
}
