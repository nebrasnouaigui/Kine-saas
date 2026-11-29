import { describe, expect, it } from 'vitest';
import { actionDeclaration, bureauModifiable, declarationModifiable, statutDeclaration } from './statut-declaration';

/** S7a, source unique des statuts de déclaration (D-23) : UNE table, un cas de test par ligne. Les attentes sont écrites à la main. */
describe('statut-declaration : libellé, nuance, modifiable (une ligne par statut)', () => {
  it.each([
    ['BROUILLON', 'statut.declaration.BROUILLON', 'neutre', true],
    ['CONFIRMEE', 'statut.declaration.CONFIRMEE', 'cours', false],
    ['DEPOSEE', 'statut.declaration.DEPOSEE', 'cours', false],
    ['TERMINEE', 'statut.declaration.TERMINEE', 'succes', false],
    ['INCONNU', 'statut.declaration.INCONNU', 'neutre', false],
  ])('%s : libellé %s, nuance %s, modifiable %s', (code, libelleCle, nuance, modifiable) => {
    const l = statutDeclaration(code);
    expect(l).toMatchObject({ code, libelleCle, nuance });
    expect(declarationModifiable(code)).toBe(modifiable);
  });

  it('un statut futur ou absent du serveur devient « inconnu » : jamais modifiable, jamais une pastille vide', () => {
    expect(statutDeclaration('ARCHIVEE')).toMatchObject({ code: 'INCONNU', nuance: 'neutre' });
    expect(declarationModifiable('ARCHIVEE')).toBe(false);
    expect(declarationModifiable('')).toBe(false);
  });

  it('seul le brouillon ajoute et retire des factures ; confirmée, déposée, terminée sont figées (état brouillon contre confirmé)', () => {
    expect(declarationModifiable('BROUILLON')).toBe(true);
    for (const figee of ['CONFIRMEE', 'DEPOSEE', 'TERMINEE']) expect(declarationModifiable(figee), figee).toBe(false);
  });

  it('le bureau ne change que pour un brouillon VIDE (L1.4)', () => {
    expect(bureauModifiable('BROUILLON', 0)).toBe(true);
    expect(bureauModifiable('BROUILLON', 1)).toBe(false);
    expect(bureauModifiable('CONFIRMEE', 0)).toBe(false);
  });
});

describe('statut-declaration : prochaine action (un seul principal)', () => {
  it('brouillon : « Ajouter des factures » ; les autres statuts : aucune action au lot 1 (Confirmer, Déposer, Terminer sont du lot 2)', () => {
    expect(actionDeclaration('BROUILLON')).toBe('AJOUTER_FACTURES');
    for (const s of ['CONFIRMEE', 'DEPOSEE', 'TERMINEE', 'INCONNU']) expect(actionDeclaration(s), s).toBe('AUCUNE');
  });
});
