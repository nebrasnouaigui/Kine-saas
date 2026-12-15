package tn.kine.utilisateur.service;

import java.util.UUID;

/** Vue publique d'un praticien (utilisateur KINE) pour les sélecteurs et l'agenda : jamais d'e-mail ni de haché. */
public record PraticienResume(UUID id, String nom, String prenom) {
    @Override public String toString() { return "PraticienResume[" + id + "]"; }
}
