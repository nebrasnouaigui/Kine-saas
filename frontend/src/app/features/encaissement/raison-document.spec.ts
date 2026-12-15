import { describe, expect, it } from 'vitest';
import { encaissement } from '../../testing/encaissement.fixtures';
import { raisonDocumentNonFacturable } from './raison-document';

/** U3a.4 / U3a.5 (trou 4) : le serveur ne dit pas POURQUOI il refuse la facture ; le front le déduit de l'encaissement DÉJÀ chargé, sans changement d'API. */
describe('raisonDocumentNonFacturable', () => {
  it('reste à charge nul : « rien à facturer au patient, la CNAM prend toute la séance »', () => {
    expect(raisonDocumentNonFacturable(encaissement({ resteAChargeMillimes: 0 }))).toBe('RESTE_A_CHARGE_NUL');
  });

  it('document de type reçu (patient avec PEC) : « cette séance donne droit à un reçu »', () => {
    expect(raisonDocumentNonFacturable(encaissement({ typeDocument: 'RECU', resteAChargeMillimes: 5000 }))).toBe('RECU');
  });

  it('le reste à charge nul prime sur le type de document', () => {
    expect(raisonDocumentNonFacturable(encaissement({ typeDocument: 'RECU', resteAChargeMillimes: 0 }))).toBe('RESTE_A_CHARGE_NUL');
  });

  it('données qui ne l’expliquent pas (écran périmé) : aucune raison, le message neutre est affiché plutôt qu’un message faux', () => {
    expect(raisonDocumentNonFacturable(encaissement({ typeDocument: 'FACTURE', resteAChargeMillimes: 5000 }))).toBeUndefined();
  });
});
