package tn.kine.priseencharge.service;

import java.util.UUID;
import tn.kine.priseencharge.domain.QualitePec;

/**
 * Saisie d'une PEC (création ou modification). À la modification, une valeur NULLE signifie « inchangé » ; pour effacer un texte on envoie une
 * chaîne vide. {@code toString()} ne révèle rien (n° d'assuré, nom de l'assuré).
 */
public record DonneesPec(UUID patientId, UUID responsableId, String bureauCnam, Integer annee, Integer numeroOrdre, QualitePec qualite,
                         String affiliationRacine, String affiliationCle, String nomAssure, Integer nbPrescrites, Long tarifCnamMillimes,
                         Integer frequenceParSemaine, String referenceOrdonnance) {
    @Override public String toString() { return "DonneesPec[***]"; }
}
