import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { SRC } from '../../../scripts/garde-fous-lib.mjs';

/**
 * U1b.6, T6 : le glossaire fixe UNE forme par notion ; les trois « hors accord » sont distincts et définis chacun en une phrase ; les termes
 * interdits (au départ « créance » affiché à l'écran) n'apparaissent pas hors glossaire. La table des choix de vocabulaire reste à relire par la
 * sœur (QO-69) avant la tranche 2.
 */
type Json = { [k: string]: string | Json };
const fr = JSON.parse(readFileSync(join(SRC, '..', 'public', 'i18n', 'fr.json'), 'utf8')) as Json;
const glossaire = fr['glossaire'] as { [notion: string]: { libelle: string; definition: string; aide: string; premierUsage?: string } };

const NOTIONS = ['pec', 'seance', 'accord', 'confirmee', 'deposee', 'horsAccord', 'sansAccord', 'auDelaAccord', 'horsCnam', 'factureCnam', 'facturePatient', 'recu', 'avoir', 'encaissement', 'memoire'];
/** Termes qui ne doivent pas s'afficher à l'écran (la valeur est une expression régulière, insensible à la casse). */
export const TERMES_INTERDITS: Record<string, RegExp> = { créance: /cr[ée]ances?\b/i };

const valeurs = (o: Json, prefixe = ''): [string, string][] =>
  Object.entries(o).flatMap(([k, v]) => (typeof v === 'string' ? [[`${prefixe}${k}`, v] as [string, string]] : valeurs(v, `${prefixe}${k}.`)));
const mots = (t: string) => t.trim().split(/\s+/).filter(Boolean).length;
const phrases = (t: string) => t.split(/[.!?]+(?:\s|$)/).filter((p) => p.trim().length > 0);

/** Clés `{ cle, terme }` où un terme interdit apparaît hors de la section `glossaire`. */
export function occurrencesInterdites(json: Json, interdits = TERMES_INTERDITS): { cle: string; terme: string }[] {
  return valeurs(json)
    .filter(([cle]) => !cle.startsWith('glossaire.'))
    .flatMap(([cle, v]) => Object.entries(interdits).filter(([, re]) => re.test(v)).map(([terme]) => ({ cle, terme })));
}

describe('glossaire (U1b.6, T6)', () => {
  it('chaque notion de la story existe, avec UNE forme (libellé), une définition et une aide', () => {
    for (const n of NOTIONS) {
      const g = glossaire[n];
      expect(g, n).toBeTruthy();
      for (const champ of ['libelle', 'definition', 'aide'] as const) expect(g[champ]?.trim().length, `${n}.${champ}`).toBeGreaterThan(0);
    }
  });

  it('aucune notion hors de la liste n’est ajoutée sans test (la liste est la table des choix de vocabulaire)', () => {
    expect(Object.keys(glossaire).sort()).toEqual([...NOTIONS].sort());
  });

  it('les libellés sont tous distincts (une forme par notion, pas deux notions sous le même mot)', () => {
    const libelles = NOTIONS.map((n) => glossaire[n].libelle.toLowerCase());
    expect(new Set(libelles).size).toBe(libelles.length);
  });

  it('PEC : « prise en charge CNAM » en aide au premier usage', () => {
    expect(glossaire['pec'].libelle).toBe('PEC');
    expect(glossaire['pec'].premierUsage).toContain('prise en charge CNAM');
    expect(glossaire['pec'].aide).toContain('prise en charge CNAM');
  });

  it('les trois cas « hors accord », « sans accord » et « au-delà de l’accord » sont définis chacun en UNE phrase, et sont distincts', () => {
    const trois = ['horsAccord', 'sansAccord', 'auDelaAccord'].map((n) => glossaire[n].definition);
    for (const d of trois) expect(phrases(d).length, d).toBe(1);
    expect(new Set(trois).size).toBe(3);
    expect(trois[0]).toContain('hors accord');
    expect(trois[1]).toContain('sans accord');
    expect(trois[2]).toContain("au-delà de l'accord");
  });

  it('chaque définition tient en une phrase', () => {
    for (const n of NOTIONS) expect(phrases(glossaire[n].definition).length, n).toBe(1);
  });

  it('chaque aide contextuelle tient en 60 mots au plus', () => {
    for (const n of NOTIONS) expect(mots(glossaire[n].aide), n).toBeLessThanOrEqual(60);
  });

  it('terme interdit « créance » : aucune occurrence hors glossaire dans fr.json', () => {
    expect(occurrencesInterdites(fr)).toEqual([]);
  });

  it('le détecteur voit bien un terme interdit (garde-fou du garde-fou)', () => {
    const faux: Json = { ecran: { titre: 'Créances du jour', autre: 'Rien' }, glossaire: { encaissement: { libelle: 'créance interdite hors écran' } } };
    expect(occurrencesInterdites(faux)).toEqual([{ cle: 'ecran.titre', terme: 'créance' }]);
  });
});
