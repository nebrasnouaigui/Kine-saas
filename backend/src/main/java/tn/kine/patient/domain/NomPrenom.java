package tn.kine.patient.domain;

import java.util.UUID;

/** Projection nom/prénom : aucune colonne chiffrée n'est chargée (journal d'audit). */
public record NomPrenom(UUID id, String nom, String prenom) {
    @Override public String toString() { return "NomPrenom[" + id + "]"; }
}
