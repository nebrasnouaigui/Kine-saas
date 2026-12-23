package tn.kine.priseencharge.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import tn.kine.priseencharge.domain.AvertissementPec;
import tn.kine.priseencharge.domain.QualitePec;
import tn.kine.priseencharge.domain.StatutAccord;
import tn.kine.priseencharge.domain.StatutCycle;
import tn.kine.utilisateur.service.PraticienResume;

/** Vues publiques du module PEC (aucune entité exposée, ADR-001). Tous les {@code toString()} sont sans donnée d'assuré. */
public final class VuesPec {

    private VuesPec() {}

    /** Référence minimale du patient (D-26) : ni téléphone ni date de naissance. */
    public record PatientRefVue(UUID id, String nom, String prenom, boolean consentementRecueilli) {
        @Override public String toString() { return "PatientRefVue[" + id + "]"; }
    }

    /** Détail d'une PEC : porte le n° d'assuré (racine, clé) et le nom de l'assuré, déchiffrés. */
    public record PecVue(UUID id, long version, PatientRefVue patient, PraticienResume responsable, String bureauCnam, String bureauCnamNom, int annee,
                         int numeroOrdre, String code, QualitePec qualite, String affiliationRacine, String affiliationCle, String nomAssure,
                         int nbPrescrites, int nbAutorisees, StatutAccord statutAccord, StatutCycle statutCycle, Long tarifCnamMillimes,
                         Short frequenceParSemaine, String referenceOrdonnance, Compteurs compteurs, LocalDate premiereSeance, LocalDate derniereSeance,
                         List<String> champsManquantsPourConfirmer, List<AvertissementPec> avertissements, Instant createdAt) {
        @Override public String toString() { return "PecVue[" + id + "]"; }
    }

    /** Résumé d'une PEC pour les listes : sans n° d'assuré, racine, clé ni nom de l'assuré. */
    public record PecResumeVue(UUID id, UUID patientId, String code, String bureauCnam, String bureauCnamNom, StatutAccord statutAccord,
                               StatutCycle statutCycle, Compteurs compteurs) {
        @Override public String toString() { return "PecResumeVue[" + id + "]"; }
    }

    public record PagePec(List<PecResumeVue> content, int page, int size, long totalElements) {}

    /** Valeurs proposées à la création (pré-saisie) ; aucune écriture sur le patient. */
    public record PreSaisieVue(PatientRefVue patient, tn.kine.patient.TypeAssure typeAssure, QualitePec qualiteSuggeree, String affiliationRacine,
                               String affiliationCle, PraticienResume responsableParDefaut) {
        @Override public String toString() { return "PreSaisieVue[" + patient.id() + "]"; }
    }
}
