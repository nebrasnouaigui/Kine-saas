package tn.kine.facturation.service;

import java.util.UUID;

/**
 * Quel document remettre au patient (plan S6a 3.2, QO-49 PROVISOIRE) : classe UNIQUE, pour que la réponse de la sœur ou du comptable ne change qu'ici.
 * Un patient qui paie tout (aucune PEC, ou séance hors accord donc vendue hors CNAM, part CNAM figée à 0) reçoit une FACTURE ; un patient avec PEC
 * reçoit un REÇU non fiscal pour sa part. L'unité (une facture par séance) et le moment d'émission (solde nul ou sur demande) sont aussi décidés ici.
 */
public final class PolitiqueDocumentPatient {

    private PolitiqueDocumentPatient() {}

    /** Calculé sur l'INSTANTANÉ de l'encaissement (PEC et hors accord figés à l'ouverture), jamais sur l'état courant de la séance. */
    public static TypeDocument typeDocument(UUID pecId, boolean horsAccord) {
        return pecId == null || horsAccord ? TypeDocument.FACTURE : TypeDocument.RECU;
    }
}
