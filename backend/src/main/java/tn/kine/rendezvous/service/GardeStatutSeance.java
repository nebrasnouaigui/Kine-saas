package tn.kine.rendezvous.service;

import java.util.UUID;

/**
 * Port défini par {@code rendezvous}, implémenté par {@code facturation} (S6a T8, plan 3.7) : {@code rendezvous} ne connaît pas l'encaissement. Une seule
 * implémentation (règle ArchUnit R9). Appelé DANS la transaction de {@code changerStatut}, quand la séance QUITTE le statut EFFECTUE, APRÈS le verrou de la PEC et
 * le verrou {@code FOR UPDATE} du rendez-vous (ordre global : praticien, PEC, rendez-vous, encaissement, compteur).
 */
public interface GardeStatutSeance {

    /**
     * Refuse la sortie d'EFFECTUE d'une séance facturée (facture CNAM active, MÊME sans créance : S6b), encaissée ou facturée (S6a) ; abandonne la créance (même
     * transaction) sinon.
     *
     * @throws tn.kine.commun.erreur.Exceptions.Conflit 409 SEANCE_FACTUREE (facture CNAM ou de séance active) ou SEANCE_ENCAISSEE (paiement non annulé) ; rien n'est écrit
     */
    void verifierQuitterEffectue(UUID rendezVousId);

    /**
     * Refuse de DÉTACHER d'une PEC une séance qui figure sur une facture CNAM active (S6b, ADR-029 point 6). Appelée par le rattachement avec {@code pecId} nul,
     * APRÈS le verrou de la PEC.
     *
     * @throws tn.kine.commun.erreur.Exceptions.Conflit 409 SEANCE_FACTUREE ; rien n'est écrit
     */
    void verifierDetacherDePec(UUID rendezVousId);
}
