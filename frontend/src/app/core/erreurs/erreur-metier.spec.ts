import { HttpErrorResponse } from '@angular/common/http';
import { describe, expect, it } from 'vitest';
import { resoudreAvecRepli } from './catalogue-deblocage';
import { erreurMetierDe, erreurMetierDeCode } from './erreur-metier';

const http = (status: number, corps: unknown): HttpErrorResponse => new HttpErrorResponse({ status, error: corps });

describe('erreurMetierDe : réponse d API vers erreur de déblocage', () => {
  it('un code du catalogue est conservé tel quel (409 SEANCE_FACTUREE)', () => {
    expect(erreurMetierDe(http(409, { status: 409, code: 'SEANCE_FACTUREE' }))).toMatchObject({ code: 'SEANCE_FACTUREE', raison: undefined });
  });

  it('la raison du serveur est conservée (ENCAISSEMENT_NON_CORRIGEABLE, ACCORD_REQUIS)', () => {
    expect(erreurMetierDe(http(409, { status: 409, code: 'ENCAISSEMENT_NON_CORRIGEABLE', raison: 'FACTURE_ACTIVE' }))).toMatchObject({ code: 'ENCAISSEMENT_NON_CORRIGEABLE', raison: 'FACTURE_ACTIVE' });
    expect(erreurMetierDe(http(409, { status: 409, code: 'ACCORD_REQUIS', raison: 'REFUSEE' }))).toMatchObject({ raison: 'REFUSEE' });
  });

  it('une raison fournie par l écran complète le serveur qui n en envoie pas (DOCUMENT_NON_FACTURABLE, VERSION_CONFLICT)', () => {
    expect(erreurMetierDe(http(409, { status: 409, code: 'DOCUMENT_NON_FACTURABLE' }), { raisons: { DOCUMENT_NON_FACTURABLE: 'RESTE_A_CHARGE_NUL' } }).raison).toBe('RESTE_A_CHARGE_NUL');
    expect(erreurMetierDe(http(409, { status: 409, code: 'VERSION_CONFLICT' }), { raisons: { VERSION_CONFLICT: 'PEC' } }).raison).toBe('PEC');
  });

  it('la raison du serveur prime sur celle de l écran, et la raison d un autre code n est jamais appliquée', () => {
    expect(erreurMetierDe(http(409, { status: 409, code: 'ACCORD_REQUIS', raison: 'REFUSEE' }), { raisons: { ACCORD_REQUIS: 'EN_ATTENTE' } }).raison).toBe('REFUSEE');
    expect(erreurMetierDe(http(409, { status: 409, code: 'SEANCE_FACTUREE' }), { raisons: { VERSION_CONFLICT: 'PEC' } }).raison).toBeUndefined();
  });

  it('le contexte de l écran est transmis (identifiant de l objet, action de rechargement)', () => {
    const recharger = (): void => undefined;
    expect(erreurMetierDe(http(409, { status: 409, code: 'VERSION_CONFLICT' }), { contexte: { recharger } }).contexte?.['recharger']).toBe(recharger);
  });

  it('403 et 404 ont leur message d accès', () => {
    expect(erreurMetierDe(http(403, { status: 403, code: 'ACCES_REFUSE' })).code).toBe('ACCES_REFUSE');
    expect(erreurMetierDe(http(404, { status: 404, code: 'RESSOURCE_INTROUVABLE' })).code).toBe('RESSOURCE_INTROUVABLE');
  });

  it('pas de réponse (status 0) : message réseau', () => {
    expect(erreurMetierDe(http(0, null)).code).toBe('NETWORK');
  });

  it('D-116 : un code inconnu donne le message générique ; le code brut reste pour le détail du support', () => {
    const e = erreurMetierDe(http(409, { status: 409, code: 'CODE_DU_FUTUR' }));
    expect(e.code).toBe('ERREUR_GENERIQUE');
    expect(e.codeBrut).toBe('CODE_DU_FUTUR');
  });

  it('D-116 : une erreur qui n est pas une réponse d API (corps vide, exception) donne le message générique', () => {
    expect(erreurMetierDe(http(500, null)).code).toBe('ERREUR_GENERIQUE');
    expect(erreurMetierDe(new Error('boum')).code).toBe('ERREUR_GENERIQUE');
    expect(erreurMetierDe(undefined).code).toBe('ERREUR_GENERIQUE');
  });
});

describe('resoudreAvecRepli (D-116)', () => {
  it('hors développement, un code inconnu se résout sur le message générique au lieu de clés absentes', () => {
    expect(resoudreAvecRepli('CODE_DU_FUTUR', undefined, false).cle).toBe('ERREUR_GENERIQUE');
  });

  it('en développement, un code inconnu lève une erreur (le catalogue doit être complété)', () => {
    expect(() => resoudreAvecRepli('CODE_DU_FUTUR', undefined, true)).toThrow(/CODE_DU_FUTUR/);
  });

  it('un code connu se résout de la même façon dans les deux modes', () => {
    expect(resoudreAvecRepli('PEC_REFUSEE', undefined, true).cle).toBe('PEC_REFUSEE');
    expect(resoudreAvecRepli('PEC_REFUSEE', undefined, false).cle).toBe('PEC_REFUSEE');
  });
});

describe('erreurMetierDeCode : code déjà extrait (refus renvoyé par un dialogue)', () => {
  it('un code du catalogue est conservé avec sa raison et son contexte', () => {
    const recharger = (): void => undefined;
    expect(erreurMetierDeCode('ACCORD_REQUIS', 'REFUSEE', { recharger })).toEqual({ code: 'ACCORD_REQUIS', raison: 'REFUSEE', contexte: { recharger } });
  });

  it('D-116 : un code inconnu donne le message générique et garde le code brut pour le support', () => {
    expect(erreurMetierDeCode('CODE_DU_FUTUR')).toMatchObject({ code: 'ERREUR_GENERIQUE', codeBrut: 'CODE_DU_FUTUR' });
  });
});
