package tn.kine.facturation.service;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import tn.kine.facturation.service.VuesFacturation.FactureRefVue;
import tn.kine.facturation.service.VuesFacturation.PatientNomVue;

/** Vues publiques de la facture CNAM d'une PEC et du mémoire de séances (S6b). Montants en millimes ({@code long}). Aucun nom dans {@code toString()}. */
public final class VuesFacturePec {

    private VuesFacturePec() {}

    public record LigneFacturePecVue(UUID rendezVousId, LocalDate dateSeance, long montantTtcMillimes) {
        @Override public String toString() { return "LigneFacturePecVue[" + rendezVousId + "]"; }
    }

    public record SeanceNonFacturableVue(UUID rendezVousId, LocalDate dateSeance, RaisonNonFacturable raison) {
        @Override public String toString() { return "SeanceNonFacturableVue[" + rendezVousId + "]"; }
    }

    /** Aperçu : {@code refus} nul si générable ; {@code factureActive} nul tant qu'aucune facture n'existe (lot 2) ; {@code restantes} nul si l'accord est EN_ATTENTE. */
    public record FacturationPecVue(UUID pecId, PatientNomVue patient, String pecCode, String praticienNom, BaseFacturation base, Long tarifCnamMillimes,
                                    boolean generable, RefusFacturation refus, FactureRefVue factureActive, List<LigneFacturePecVue> seancesFacturables,
                                    List<SeanceNonFacturableVue> seancesNonFacturables, long totalTtcMillimes, long totalHtMillimes, long totalTvaMillimes,
                                    int tauxTvaBp, int faites, int planifiees, Integer restantes, List<SignalFacturation> signaux) {
        @Override public String toString() { return "FacturationPecVue[" + pecId + "]"; }
    }

    public record MemoireVue(PatientNomVue patient, String pecCode, String praticienNom, String cabinetNom, LocalDate dateEdition, List<LocalDate> seances,
                             int nbSeances, LocalDate premiereSeance, LocalDate derniereSeance, Integer frequenceParSemaine, int nbHorsAccordNonInclues) {
        @Override public String toString() { return "MemoireVue[" + nbSeances + "]"; }
    }
}
