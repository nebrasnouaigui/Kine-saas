import { Encaissement } from '../../core/api/encaissement.models';

/**
 * Raison d'un 409 DOCUMENT_NON_FACTURABLE, déduite de l'encaissement chargé (U3a.5, trou 4) : le serveur envoie le même code pour « cette séance donne
 * droit à un reçu » et pour « reste à charge nul ». Les données de l'écran suffisent ; aucune raison n'est ajoutée au contrat. Si elles ne l'expliquent
 * pas (écran périmé), on ne devine pas : le message neutre du catalogue est affiché.
 */
export function raisonDocumentNonFacturable(e: Pick<Encaissement, 'resteAChargeMillimes' | 'typeDocument'>): 'RESTE_A_CHARGE_NUL' | 'RECU' | undefined {
  if (e.resteAChargeMillimes <= 0) return 'RESTE_A_CHARGE_NUL';
  return e.typeDocument === 'RECU' ? 'RECU' : undefined;
}
