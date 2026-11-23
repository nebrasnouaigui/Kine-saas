package tn.kine.priseencharge.service;

import java.util.UUID;

/**
 * Port défini par {@code priseencharge}, implémenté par {@code facturation} (S6b T4, ADR-029 point 6) : la PEC ne connaît pas la facture CNAM et n'appelle
 * jamais {@code facturation}. UNE seule implémentation (règle ArchUnit R9). Appelé DANS la transaction de la réouverture, APRÈS le verrou de la PEC.
 */
public interface GardePecFacturee {

    /**
     * Refuse la réouverture d'une PEC qui a une facture CNAM ACTIVE : il faut d'abord l'annuler par un avoir. Modifier l'accord, la fréquence ou la référence
     * d'ordonnance reste permis (S4) : cela ne passe pas par ce port.
     *
     * @throws tn.kine.commun.erreur.Exceptions.Conflit 409 PEC_FACTUREE ; rien n'est écrit
     */
    void verifierReouverture(UUID pecId);
}
