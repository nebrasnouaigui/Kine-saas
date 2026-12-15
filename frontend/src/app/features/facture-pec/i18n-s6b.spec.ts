import { readFileSync, readdirSync, statSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { RAISONS_NON_FACTURABLES, REFUS_FACTURATION, SIGNAUX_FACTURATION } from '../../core/api/facture-pec.models';
import { AUDIT_ACTIONS } from '../../core/api/models';
import { CLE_MENTIONS_PROVISOIRES, MENTIONS_FACTURE_PEC_PROVISOIRES } from '../facture/facture-mentions';
import { CODES_ERREUR_FACTURE_PEC } from './facture-pec.service';

const charger = (l: string) => JSON.parse(readFileSync(resolve(process.cwd(), `public/i18n/${l}.json`), 'utf8')) as Record<string, unknown>;
const existe = (o: Record<string, unknown>, cle: string): boolean =>
  cle.split('.').reduce<unknown>((x, k) => (x && typeof x === 'object' ? (x as Record<string, unknown>)[k] : undefined), o) !== undefined;
const fr = charger('fr');
const ar = charger('ar');

describe('i18n S6b (mémoire de séances, aperçu, génération, facture et avoir CNAM, gardes)', () => {
  const cles = [
    'memoire.titre', 'memoire.imprimer', 'memoire.retour', 'memoire.ouvrir', 'memoire.vide', 'memoire.notice', 'memoire.horsAccordNonIncluses',
    'memoire.frequenceValeur', 'memoire.frequenceAbsente', 'facturePec.titre', 'facturePec.generer',
    'facturePec.actualiser', 'facturePec.ouvrirFacture', 'facturePec.generation.titre', 'facturePec.generation.pec', 'facturePec.generation.nbSeances',
    'facturePec.generation.aide', 'facturePec.generation.abandonner', 'facturePec.generation.confirmer', 'facturePec.facture.actions', 'facturePec.facture.retour',
    'facturePec.facture.imprimer', 'facturePec.facture.annulerParAvoir', 'facturePec.facture.nouvelle', 'facturePec.facture.type.FACTURE',
    'facturePec.facture.type.AVOIR', 'facturePec.facture.pec', 'facturePec.facture.praticien', 'facturePec.facture.periode', 'facturePec.facture.periodeValeur',
    'facturePec.facture.nbSeances', 'facturePec.facture.seances', 'facturePec.facture.origine', 'facturePec.facture.avoirSansLigne',
    'facturePec.mention.base.PART_CNAM', 'facturePec.mention.base.TOTAL', 'facturePec.mention.avoir', 'avoir.aidePec',
    'encaissement.factureCnam', 'encaissement.factureCnamLien', 'facturePec.modeEssai', 'facturePec.raisonAccord.EN_ATTENTE', 'facturePec.raisonAccord.REFUSEE',
    'facturePec.restantesAvertissement', 'facturePec.aucuneFacturable', 'facturePec.factureActive',
    ...RAISONS_NON_FACTURABLES.map((r) => `raisonNonFacturable.${r}`),
    ...SIGNAUX_FACTURATION.map((s) => `facturePec.signal.${s}`),
    ...REFUS_FACTURATION.map((c) => `error.${c}`),
    ...CODES_ERREUR_FACTURE_PEC.map((c) => `error.${c}`),
    'error.PEC_NON_CONFIRMEE', 'error.ACCORD_REQUIS', 'error.AUCUNE_SEANCE_FACTURABLE', 'error.LISTE_SEANCES_CHANGEE', 'error.PEC_FACTUREE', 'error.TARIF_PEC_MANQUANT',
    'error.SEANCE_FACTUREE', 'error.FACTURE_DEJA_ANNULEE', 'error.PEC_VERROUILLEE',
    ...MENTIONS_FACTURE_PEC_PROVISOIRES({ type: 'FACTURE', base: 'PART_CNAM' }), ...MENTIONS_FACTURE_PEC_PROVISOIRES({ type: 'FACTURE', base: 'TOTAL' }),
    ...MENTIONS_FACTURE_PEC_PROVISOIRES({ type: 'AVOIR', base: 'PART_CNAM' }), CLE_MENTIONS_PROVISOIRES,
    'audit.actions.READ_FACTURATION_PEC', 'audit.actions.READ_MEMOIRE_SEANCES',
    ...AUDIT_ACTIONS.map((a) => `audit.actions.${a}`),
  ];

  it('chaque clé existe en français', () => {
    expect(cles.filter((c) => !existe(fr, c))).toEqual([]);
  });

  it('parité FR/AR : les mêmes clés existent en arabe (TODO_AR tant que l’arabe est masqué) ; aucune clé de S6b ne manque d’un côté', () => {
    expect(cles.filter((c) => !existe(ar, c))).toEqual([]);
    const aplatir = (o: unknown, pre = ''): string[] =>
      o && typeof o === 'object' ? Object.entries(o).flatMap(([k, v]) => aplatir(v, pre ? `${pre}.${k}` : k)) : [pre];
    const frCles = aplatir(fr).sort();
    const arCles = aplatir(ar).sort();
    expect(frCles.filter((c) => !arCles.includes(c))).toEqual([]);
    expect(arCles.filter((c) => !frCles.includes(c))).toEqual([]);
    expect((ar['memoire'] as Record<string, string>)['titre']).toContain('TODO_AR');
  });
});

const fichiers = (dir: string): string[] =>
  readdirSync(dir).flatMap((n) => {
    const p = join(dir, n);
    return statSync(p).isDirectory() ? fichiers(p) : [p];
  });
const racine = resolve(process.cwd(), 'src/app');
const sources = [...fichiers(join(racine, 'features/memoire')), ...fichiers(join(racine, 'features/facture-pec'))].filter((f) => f.endsWith('.ts') && !f.endsWith('.spec.ts'));
const composants = sources.filter((f) => f.endsWith('.component.ts'));

describe('hygiène S6b : aucune chaîne en dur, CSS logique, aucun accès Node ni stockage navigateur', () => {
  const texteBrut = (source: string): string => {
    const m = /template:\s*`([\s\S]*?)`,\s*(?:styles|\}\))/.exec(source);
    if (!m) return '';
    return m[1]
      .replace(/\{\{[\s\S]*?\}\}/g, ' ')
      .replace(/<[^>]*>/g, ' ')
      .replace(/@(?:if|else if|for|let|switch|case)[^\n{]*\{?/g, ' ')
      .replace(/@else\s*\{/g, ' ')
      .replace(/[{}]/g, ' ');
  };

  it('les composants S6b existent (panneau, dialogue de génération, facture imprimable et son document, mémoire et son document)', () => {
    expect(composants.map((f) => f.split(/[\\/]/).pop()).sort()).toEqual([
      'facturation-pec-panneau.component.ts', 'facture-pec-document.component.ts', 'facture-pec-imprimable.component.ts', 'generer-facture-pec-dialog.component.ts',
      'memoire-seances-document.component.ts', 'memoire-seances-imprimable.component.ts', 'seances-exclues.component.ts',
    ]);
  });

  it.each(composants.map((f) => [f.split(/[\\/]/).slice(-2).join('/'), f]))('%s : le gabarit ne contient que des clés i18n et des expressions', (_n, f) => {
    expect(texteBrut(readFileSync(f, 'utf8')).replace(/[\s():,.;/%-]+/g, ' ').trim()).toBe('');
  });

  it.each(composants.map((f) => [f.split(/[\\/]/).slice(-2).join('/'), f]))('%s : propriétés CSS logiques seulement (ni left ni right)', (_n, f) => {
    expect(readFileSync(f, 'utf8')).not.toMatch(/\b(margin|padding|border)-(left|right)\b|text-align:\s*(left|right)|[^-\w](left|right)\s*:\s*[\d.]/);
  });

  it.each(composants.map((f) => [f.split(/[\\/]/).slice(-2).join('/'), f]))('%s : feuille @media print et classe no-print', (_n, f) => {
    const s = readFileSync(f, 'utf8');
    if (f.includes('memoire') || f.includes('imprimable')) expect(s).toMatch(/@media print/);
    if (!f.includes('dialog')) expect(s).toMatch(/no-print/); // un dialogue n'est jamais imprimé
  });

  it('aucun import node:fs, process, stockage navigateur ou console dans le code applicatif', () => {
    for (const f of sources) {
      const s = readFileSync(f, 'utf8');
      expect(s, f).not.toMatch(/node:fs|node:path|\bprocess\./);
      expect(s, f).not.toMatch(/\b(localStorage|sessionStorage|console)\b/);
    }
  });
});
