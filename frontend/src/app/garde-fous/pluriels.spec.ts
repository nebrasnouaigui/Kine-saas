import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { SRC } from '../../../scripts/garde-fous-lib.mjs';
import { cleComptage, formeComptage } from '../core/i18n/pluriel';

/**
 * U1b.7, T7 : pluriels propres. Deux formes `une` / `plusieurs` pour les libellés de comptage, et plus aucune clé « séance(s) » ou « (s) ».
 * Les clés EXISTANTES qui contiennent « (s) » (D-34, D-C6) sont listées ci-dessous : la liste ne peut que DIMINUER (une clé corrigée doit en
 * être retirée, une nouvelle clé fautive fait échouer le test). Leur correction touche des écrans métier : tranche 3b (note T7 du plan).
 */
type Json = { [k: string]: string | Json };
const fr = JSON.parse(readFileSync(join(SRC, '..', 'public', 'i18n', 'fr.json'), 'utf8')) as Json;

export const EXCEPTIONS_EXISTANTES = [
  'agenda.message.serieCreee',
  'agenda.message.serieCreeeSautees',
  'facturePec.restantesAvertissement',
  'horsAccord.message',
  'memoire.frequenceValeur',
  'memoire.horsAccordNonIncluses',
  'memoire.pret',
  'pec.alerte',
  'pec.depassement',
  'pec.pastilleLabel',
  'pec.sansAccord',
  'rattachement.serie.option',
  'serie.nombreConflits',
  'serie.resume',
];

const valeurs = (o: Json, prefixe = ''): [string, string][] =>
  Object.entries(o).flatMap(([k, v]) => (typeof v === 'string' ? [[`${prefixe}${k}`, v] as [string, string]] : valeurs(v, `${prefixe}${k}.`)));
const fautives = (json: Json) => valeurs(json).filter(([, v]) => /\(s\)/i.test(v)).map(([c]) => c).sort();

describe('pluriels propres (U1b.7, T7)', () => {
  it('aucune NOUVELLE clé ne contient « séance(s) » ou « (s) » : seules les clés existantes listées sont tolérées', () => {
    const nouvelles = fautives(fr).filter((c) => !EXCEPTIONS_EXISTANTES.includes(c));
    expect(nouvelles, `clés avec « (s) » à écrire en deux formes une / plusieurs : ${nouvelles.join(', ')}`).toEqual([]);
  });

  it('la liste des exceptions ne peut que diminuer : une clé corrigée doit être retirée de la liste', () => {
    const encore = fautives(fr);
    const perimees = EXCEPTIONS_EXISTANTES.filter((c) => !encore.includes(c));
    expect(perimees, `clés corrigées, à retirer de EXCEPTIONS_EXISTANTES : ${perimees.join(', ')}`).toEqual([]);
  });

  it('la section ui.comptage a, pour chaque libellé, les deux formes une et plusieurs avec {{n}}', () => {
    const comptage = (fr['ui'] as Json)['comptage'] as { [base: string]: { une: string; plusieurs: string } };
    expect(Object.keys(comptage).length).toBeGreaterThanOrEqual(3);
    for (const [base, formes] of Object.entries(comptage)) {
      expect(Object.keys(formes).sort(), base).toEqual(['plusieurs', 'une']);
      expect(formes.une, base).toContain('{{n}}');
      expect(formes.plusieurs, base).toContain('{{n}}');
      expect(formes.une, base).not.toMatch(/\(s\)/);
      expect(formes.plusieurs, base).not.toMatch(/\(s\)/);
    }
  });

  it('formeComptage : 0 et 1 au singulier (usage français), 2 et plus au pluriel', () => {
    expect([0, 1, 2, 3, 11].map(formeComptage)).toEqual(['une', 'une', 'plusieurs', 'plusieurs', 'plusieurs']);
    expect(cleComptage('ui.comptage.seance', 1)).toBe('ui.comptage.seance.une');
    expect(cleComptage('ui.comptage.seance', 5)).toBe('ui.comptage.seance.plusieurs');
  });

  it('le détecteur voit bien « séance(s) » et « (s) » (garde-fou du garde-fou)', () => {
    expect(fautives({ a: { b: '{{n}} séance(s)', c: 'ok', d: 'dates(s)' } })).toEqual(['a.b', 'a.d']);
  });
});
