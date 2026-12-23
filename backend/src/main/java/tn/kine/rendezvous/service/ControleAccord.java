package tn.kine.rendezvous.service;

import java.util.UUID;

/**
 * Port défini par {@code rendezvous}, implémenté par {@code priseencharge} (ADR-024 amendé) : {@code rendezvous} ne connaît pas la PEC.
 * Une seule implémentation (règle ArchUnit R9). Appelé DANS la transaction de l'appelant, APRÈS son éventuel verrou praticien (ordre
 * global des verrous : praticien, PEC, rendez-vous).
 */
public interface ControleAccord {

    /**
     * Verrouille la PEC ({@code FOR UPDATE}) puis lit les places restantes, APRÈS le verrou (requête fraîche : une saisie concurrente validée
     * entre-temps est vue). Même appel pour rattacher, détacher, entrer ou quitter EFFECTUE et créer une série avec {@code pecId}.
     *
     * @throws tn.kine.commun.erreur.Exceptions.RessourceIntrouvable 404 : la PEC n'est pas du cabinet
     * @throws tn.kine.commun.erreur.Exceptions.ValidationMetier     400 {@code pecId} INVALID : la PEC est d'un autre patient
     * @throws tn.kine.commun.erreur.Exceptions.Conflit              409 PEC_VERROUILLEE : la PEC est déposée ou remboursée
     */
    PlacesPec verrouillerEtLire(UUID pecId, UUID patientId);
}
