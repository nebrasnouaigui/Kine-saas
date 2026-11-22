package tn.kine.rendezvous.service;

import java.util.UUID;

/**
 * Port défini par {@code rendezvous}, implémenté par {@code facturation} (S6a T8, plan 3.7) : {@code rendezvous} ne connaît pas l'encaissement. Une seule
 * implémentation (règle ArchUnit R9). Appelé DANS la transaction de {@code changerStatut}, quand la séance QUITTE le statut EFFECTUE, APRÈS le verrou de la PEC et
 * le verrou {@code FOR UPDATE} du rendez-vous (ordre global : praticien, PEC, rendez-vous, encaissement, compteur).
 */
public interface GardeStatutSeance {

    /**
     * Refuse la sortie d'EFFECTUE d'une séance encaissée ou facturée ; abandonne la créance (même transaction) sinon.
     *
     * @throws tn.kine.commun.erreur.Exceptions.Conflit 409 SEANCE_ENCAISSEE (paiement non annulé) ou SEANCE_FACTUREE (facture active) ; rien n'est écrit
     */
    void verifierQuitterEffectue(UUID rendezVousId);
}
