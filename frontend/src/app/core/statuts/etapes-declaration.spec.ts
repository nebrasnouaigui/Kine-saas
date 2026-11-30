import { describe, expect, it } from 'vitest';
import { etapesDeclaration } from './etapes-declaration';
import { actionDeclaration } from './statut-declaration';

/**
 * S7a lot 2, stepper de la déclaration : UNE table de décision (statut, nombre de factures), UN seul bouton principal. Attentes écrites à la main.
 * Le stepper dit où en est la déclaration ; il ne décide d'aucune règle (le serveur reste l'autorité, 409 TRANSITION_INTERDITE).
 */
const etats = (v: ReturnType<typeof etapesDeclaration>) => v.etapes.map((e) => `${e.code}:${e.etat}`);

describe('etapesDeclaration : quatre étapes, table de décision', () => {
  it.each([
    ['brouillon vide', { statut: 'BROUILLON', nbFactures: 0 }, ['BROUILLON:en_cours', 'CONFIRMEE:a_venir', 'DEPOSEE:a_venir', 'TERMINEE:a_venir'], 'AJOUTER_FACTURES'],
    ['brouillon rempli', { statut: 'BROUILLON', nbFactures: 2 }, ['BROUILLON:en_cours', 'CONFIRMEE:a_venir', 'DEPOSEE:a_venir', 'TERMINEE:a_venir'], 'CONFIRMER'],
    ['confirmée', { statut: 'CONFIRMEE', nbFactures: 2 }, ['BROUILLON:fait', 'CONFIRMEE:en_cours', 'DEPOSEE:a_venir', 'TERMINEE:a_venir'], 'DEPOSER'],
    ['déposée', { statut: 'DEPOSEE', nbFactures: 2, dateDepot: '2026-11-27' }, ['BROUILLON:fait', 'CONFIRMEE:fait', 'DEPOSEE:fait', 'TERMINEE:en_cours'], 'TERMINER'],
    ['terminée', { statut: 'TERMINEE', nbFactures: 2, dateDepot: '2026-11-27' }, ['BROUILLON:fait', 'CONFIRMEE:fait', 'DEPOSEE:fait', 'TERMINEE:fait'], 'AUCUNE'],
    ['statut inconnu (futur serveur)', { statut: 'ARCHIVEE', nbFactures: 2 }, ['BROUILLON:a_venir', 'CONFIRMEE:a_venir', 'DEPOSEE:a_venir', 'TERMINEE:a_venir'], 'AUCUNE'],
  ])('%s : étapes et UNE action principale', (_nom, entree, attendu, action) => {
    const v = etapesDeclaration(entree);
    expect(etats(v)).toEqual(attendu);
    expect(v.action).toBe(action);
  });

  it('chaque étape a une clé de libellé `declaration.etapes.<CODE>` ; une seule étape est courante au plus', () => {
    for (const statut of ['BROUILLON', 'CONFIRMEE', 'DEPOSEE', 'TERMINEE']) {
      const v = etapesDeclaration({ statut, nbFactures: 1, dateDepot: '2026-11-27' });
      expect(v.etapes.map((e) => e.libelleCle)).toEqual(['BROUILLON', 'CONFIRMEE', 'DEPOSEE', 'TERMINEE'].map((c) => `declaration.etapes.${c}`));
      expect(v.etapes.filter((e) => e.etat === 'en_cours').length).toBeLessThanOrEqual(1);
    }
  });

  it('« Déposée le jj/mm/aaaa » : la date de dépôt est donnée à l’étape Déposée (déposée ET terminée) ; jamais « acceptée »', () => {
    for (const statut of ['DEPOSEE', 'TERMINEE']) {
      const e = etapesDeclaration({ statut, nbFactures: 2, dateDepot: '2026-11-27' }).etapes[2];
      expect(e.detailCle).toBe('declaration.etapes.deposeeLe');
      expect(e.parametres).toEqual({ date: '27/11/2026' });
    }
    expect(etapesDeclaration({ statut: 'DEPOSEE', nbFactures: 2 }).etapes[2].detailCle).toBe('declaration.etapes.deposeeSansDate');
  });

  it('textes d’appoint : brouillon vide, brouillon prêt, confirmée prête, terminée « clôturée par vous »', () => {
    expect(etapesDeclaration({ statut: 'BROUILLON', nbFactures: 0 }).etapes[0].detailCle).toBe('declaration.etapes.brouillonVide');
    expect(etapesDeclaration({ statut: 'BROUILLON', nbFactures: 2 }).etapes[0].detailCle).toBe('declaration.etapes.brouillonPret');
    expect(etapesDeclaration({ statut: 'CONFIRMEE', nbFactures: 2 }).etapes[1].detailCle).toBe('declaration.etapes.confirmeePrete');
    expect(etapesDeclaration({ statut: 'TERMINEE', nbFactures: 2, dateDepot: '2026-11-27' }).etapes[3].detailCle).toBe('declaration.etapes.terminee');
  });

  it('la source unique : l’action du stepper est celle de statut-declaration (aucune règle dupliquée)', () => {
    for (const [statut, nb] of [['BROUILLON', 0], ['BROUILLON', 3], ['CONFIRMEE', 3], ['DEPOSEE', 3], ['TERMINEE', 3], ['INCONNU', 3]] as const) {
      expect(etapesDeclaration({ statut, nbFactures: nb }).action, `${statut} ${nb}`).toBe(actionDeclaration(statut, nb));
    }
  });
});
