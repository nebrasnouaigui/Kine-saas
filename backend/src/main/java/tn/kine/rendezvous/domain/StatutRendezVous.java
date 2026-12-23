package tn.kine.rendezvous.domain;

import java.util.Arrays;
import java.util.List;

/** Statut d'un rendez-vous (contrat : PLANIFIE, EFFECTUE, ABSENT, ANNULE). ABSENT et ANNULE libèrent le créneau (ADR-012, ADR-022). */
public enum StatutRendezVous {
    PLANIFIE(true), EFFECTUE(true), ABSENT(false), ANNULE(false);

    /** Statuts qui occupent le créneau : le prédicat de la contrainte d'exclusion de la base ({@code statut IN ('PLANIFIE','EFFECTUE')}). */
    public static final List<StatutRendezVous> ACTIFS = Arrays.stream(values()).filter(StatutRendezVous::occupeLeCreneau).toList();

    private final boolean occupeLeCreneau;

    StatutRendezVous(boolean occupeLeCreneau) {
        this.occupeLeCreneau = occupeLeCreneau;
    }

    public boolean occupeLeCreneau() {
        return occupeLeCreneau;
    }
}
