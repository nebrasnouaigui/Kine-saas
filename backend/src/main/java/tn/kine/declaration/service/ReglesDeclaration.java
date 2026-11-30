package tn.kine.declaration.service;

import java.time.LocalDate;
import tn.kine.declaration.domain.StatutDeclaration;

/**
 * La table des transitions d'une déclaration (plan S7a 4), UNE seule classe pure : aucun {@code if} de statut ailleurs. Trois transitions, aucune autre (ni saut, ni retour, ni
 * répétition, ni sortie de TERMINEE) : BROUILLON vers CONFIRMEE (confirmation), CONFIRMEE vers DEPOSEE (dépôt), DEPOSEE vers TERMINEE (clôture manuelle). Les hypothèses du
 * CEO (ADR-032) sont isolées ici et dans les ports : « Terminée » ({@link #peutTerminer}), « Déposée » ({@code PecPourDeclaration.marquerDeposees}). Fonctions pures.
 */
public final class ReglesDeclaration {

    private ReglesDeclaration() {}

    /** Les jours acceptés pour la date de dépôt (jours du cabinet, bornes comprises). */
    public record FenetreDepot(LocalDate min, LocalDate max) {}

    public static boolean transitionAutorisee(StatutDeclaration de, StatutDeclaration vers) {
        return switch (de) {
            case BROUILLON -> vers == StatutDeclaration.CONFIRMEE;
            case CONFIRMEE -> vers == StatutDeclaration.DEPOSEE;
            case DEPOSEE -> vers == StatutDeclaration.TERMINEE;
            case TERMINEE -> false;
        };
    }

    /**
     * « Terminée » = clôture manuelle d'une déclaration DÉPOSÉE (H7a-3, À CONFIRMER, QO-60). Si la sœur répond « terminée quand tout est remboursé », ou quand le lot 3 arrive,
     * C'EST CETTE MÉTHODE QUI CHANGE (par exemple : toutes les PEC REMBOURSEE) ; le schéma et la table des transitions ne changent pas.
     */
    public static boolean peutTerminer(StatutDeclaration statut) {
        return transitionAutorisee(statut, StatutDeclaration.TERMINEE);
    }

    /** Du jour de la confirmation (jour du cabinet) à aujourd'hui (jour du cabinet) : jamais dans le futur, jamais avant la confirmation. */
    public static FenetreDepot fenetreDepot(LocalDate jourConfirmation, LocalDate aujourdhui) {
        return new FenetreDepot(jourConfirmation, aujourdhui);
    }

    public static boolean dateDepotAcceptable(LocalDate date, FenetreDepot fenetre) {
        return !date.isBefore(fenetre.min()) && !date.isAfter(fenetre.max());
    }
}
