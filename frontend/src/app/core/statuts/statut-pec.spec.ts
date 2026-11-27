import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';
import { CODES_ACCORD_PEC, CODES_CYCLE_PEC, statutAccordPec, statutCyclePec } from './statut-pec';

const lire = (langue: 'fr' | 'ar'): Record<string, unknown> => JSON.parse(readFileSync(resolve(process.cwd(), `public/i18n/${langue}.json`), 'utf8')) as Record<string, unknown>;
const fr = lire('fr');
const chemin = (o: unknown, cle: string): unknown => cle.split('.').reduce<unknown>((acc, p) => (acc && typeof acc === 'object' ? (acc as Record<string, unknown>)[p] : undefined), o);
/** Texte français final, paramètres interpolés comme ngx-translate. */
const mot = (cle: string, params: Record<string, unknown> = {}): string =>
  (chemin(fr, cle) as string).replace(/\{\{(\w+)\}\}/g, (_m, k: string) => String(params[k]));

/** U3b.2 : une ligne de test par ligne des tableaux « Libellés proposés » 2.1 (accord) et 2.2 (cycle) de workflows-metier.md. */
describe('statut-pec : l’accord de la CNAM en mots (tableau 2.1)', () => {
  it.each([
    ['EN_ATTENTE', { statutAccord: 'EN_ATTENTE', autorisees: 0, prescrites: 10 }, 'Réponse de la CNAM attendue', 'cours'],
    ['ACCORDEE', { statutAccord: 'ACCORDEE', autorisees: 10, prescrites: 10 }, 'Accord reçu', 'succes'],
    ['REDUITE (plusieurs)', { statutAccord: 'REDUITE', autorisees: 6, prescrites: 10 }, 'Accord réduit : 6 séances sur 10', 'attention'],
    ['REDUITE (une seule autorisée)', { statutAccord: 'REDUITE', autorisees: 1, prescrites: 10 }, 'Accord réduit : 1 séance sur 10', 'attention'],
    ['REFUSEE', { statutAccord: 'REFUSEE', autorisees: 0, prescrites: 10 }, 'Accord refusé', 'erreur'],
    ['valeur inconnue (futur serveur)', { statutAccord: 'QUELQUE_CHOSE' }, 'Accord inconnu', 'neutre'],
  ] as const)('%s', (_d, entree, libelle, nuance) => {
    const l = statutAccordPec(entree);
    expect(mot(l.libelleCle, l.parametres)).toBe(libelle);
    expect(l.nuance).toBe(nuance);
  });

  it('« Accord reçu » ajoute le nombre de séances accordées (« X séances accordées »)', () => {
    const l = statutAccordPec({ statutAccord: 'ACCORDEE', autorisees: 10, prescrites: 10 });
    expect(l.detailCle).toBeTruthy();
    expect(mot(l.detailCle!, l.parametres)).toBe('10 séances accordées');
    const une = statutAccordPec({ statutAccord: 'ACCORDEE', autorisees: 1, prescrites: 1 });
    expect(mot(une.detailCle!, une.parametres)).toBe('1 séance accordée');
  });

  it('jamais deux statuts rouges identiques : seule « refusé » est de nuance erreur', () => {
    const erreurs = CODES_ACCORD_PEC.filter((c) => statutAccordPec({ statutAccord: c, autorisees: 5, prescrites: 10 }).nuance === 'erreur');
    expect(erreurs).toEqual(['REFUSEE']);
  });

  it('un code stable par ligne (data-code lu par les e2e)', () => {
    expect(statutAccordPec({ statutAccord: 'REDUITE', autorisees: 6, prescrites: 10 }).code).toBe('REDUITE');
    expect(statutAccordPec({ statutAccord: 'zzz' }).code).toBe('INCONNU');
  });
});

describe('statut-pec : le cycle en mots (tableau 2.2)', () => {
  it.each([
    ['BROUILLON', 'Brouillon', 'neutre'],
    ['CONFIRMEE', 'Confirmée (validée par le cabinet)', 'cours'],
    ['DEPOSEE', 'Déposée à la CNAM', 'cours'],
    ['REMBOURSEE', 'Remboursée', 'succes'],
    ['QUELQUE_CHOSE', 'Statut inconnu', 'neutre'],
  ] as const)('%s', (cycle, libelle, nuance) => {
    const l = statutCyclePec(cycle);
    expect(mot(l.libelleCle)).toBe(libelle);
    expect(l.nuance).toBe(nuance);
  });

  it('aucune ligne de cycle n’est de nuance erreur', () => {
    for (const c of CODES_CYCLE_PEC) expect(statutCyclePec(c).nuance, c).not.toBe('erreur');
  });

  it('toutes les clés existent aussi dans ar.json (TODO_AR toléré tant que l’arabe est masqué)', () => {
    const ar = lire('ar');
    for (const c of CODES_CYCLE_PEC) expect(chemin(ar, statutCyclePec(c).libelleCle), c).toBeTruthy();
    for (const c of CODES_ACCORD_PEC) {
      const l = statutAccordPec({ statutAccord: c, autorisees: 5, prescrites: 10 });
      expect(chemin(ar, l.libelleCle), c).toBeTruthy();
    }
  });
});
