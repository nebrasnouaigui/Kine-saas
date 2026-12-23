package tn.kine.declaration.service;

import java.util.Optional;
import tn.kine.facturation.service.FacturesPourDeclaration.FactureDeclarable;

/**
 * UNE seule définition de « déclarable » (ADR-031 point 3) : une facture se déclare si c'est une FACTURE (pas un avoir), non annulée, liée à une PEC (CNAM) et RÉELLE (pas
 * d'essai) ; reste qu'elle ne figure dans aucune déclaration active (vérifié par le service avec les liens). L'ordre des raisons de refus est FIXÉ : HORS_CNAM, AVOIR,
 * ANNULEE, ESSAI. Le caractère d'essai est celui de la FACTURE ({@code E-}, immuable), jamais l'état courant du cabinet : une facture d'essai le reste après la levée du mode
 * essai. La requête de proposition ({@code FactureRepository}) applique le MÊME prédicat en JPQL ; {@code ProposablesCoherenceTest} compare les deux sur une matrice.
 * Fonctions pures.
 */
public final class ReglesDeclarabilite {

    private ReglesDeclarabilite() {}

    /** Raisons de refus, dans l'ordre d'évaluation. */
    public enum RaisonRefus { HORS_CNAM, AVOIR, ANNULEE, ESSAI }

    public static Optional<RaisonRefus> raisonRefus(FactureDeclarable f) {
        if (f.pecId() == null) return Optional.of(RaisonRefus.HORS_CNAM);
        if (f.avoir()) return Optional.of(RaisonRefus.AVOIR);
        if (f.annulee()) return Optional.of(RaisonRefus.ANNULEE);
        if (f.essai()) return Optional.of(RaisonRefus.ESSAI);
        return Optional.empty();
    }

    /**
     * Le bureau de la facture (celui de sa PEC) est celui de la déclaration (H7a-1, QO-64 À CONFIRMER). Si la sœur répond « bureau de dépôt du cabinet » (QO-31), c'est CETTE
     * méthode qui change.
     */
    public static boolean bureauCompatible(String bureauDeclaration, String bureauFacture) {
        return bureauDeclaration != null && bureauFacture != null && bureauDeclaration.strip().equals(bureauFacture.strip());
    }
}
