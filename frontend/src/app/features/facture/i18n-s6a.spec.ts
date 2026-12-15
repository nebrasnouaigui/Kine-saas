import { readFileSync, readdirSync, statSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { MOTIFS_AVOIR } from '../../core/api/facture.models';
import { AUDIT_ACTIONS, TYPES_RESSOURCE } from '../../core/api/models';
import { CODES_ERREUR_ENCAISSEMENT } from '../encaissement/encaissement.service';
import { MENTIONS_FACTURE_PROVISOIRES } from './facture-mentions';

const charger = (l: string) => JSON.parse(readFileSync(resolve(process.cwd(), `public/i18n/${l}.json`), 'utf8')) as Record<string, unknown>;
const existe = (o: Record<string, unknown>, cle: string): boolean =>
  cle.split('.').reduce<unknown>((x, k) => (x && typeof x === 'object' ? (x as Record<string, unknown>)[k] : undefined), o) !== undefined;
const fr = charger('fr');
const ar = charger('ar');

describe('i18n S6a (lot 1 : paramètres, encaissement, facture, avoir)', () => {
  const cles = [
    'devise.dt', 'common.fermer', 'agenda.action.encaisser', 'agenda.actionLabel.encaisser', 'encaissement.message.ouvert',
    'encaissement.avertissement.TARIF_PEC_MANQUANT', 'facture.essai', 'facture.annulee', 'facture.type.FACTURE', 'facture.type.AVOIR',
    'facture.mention.provisoires', 'parametres.bandeauEssai', 'parametres.tva.aide',
    ...MOTIFS_AVOIR.map((m) => `avoir.motif.${m}`),
    ...CODES_ERREUR_ENCAISSEMENT.map((c) => `error.${c}`),
    ...MENTIONS_FACTURE_PROVISOIRES({ type: 'FACTURE' }), ...MENTIONS_FACTURE_PROVISOIRES({ type: 'AVOIR' }),
    ...AUDIT_ACTIONS.map((a) => `audit.actions.${a}`), ...TYPES_RESSOURCE.map((t) => `audit.ressource.${t}`),
  ];

  it('chaque clé dynamique ou connue existe en français', () => {
    expect(cles.filter((c) => !existe(fr, c))).toEqual([]);
  });

  it('parité FR/AR : les mêmes clés existent en arabe (TODO_AR tant que l\'arabe est masqué)', () => {
    expect(cles.filter((c) => !existe(ar, c))).toEqual([]);
    const brut = JSON.stringify(ar);
    expect(brut).toContain('TODO_AR');
  });

  it('libellés clés du mode essai : « Facture d\'essai, sans valeur fiscale » et filigrane « Annulée »', () => {
    expect((fr['facture'] as Record<string, string>)['essai']).toBe('Facture d\'essai, sans valeur fiscale');
    expect((fr['facture'] as Record<string, string>)['annulee']).toBe('Annulée');
  });
});

/** Fichiers sources S6a du lot 1 (hors specs). */
const fichiers = (dir: string): string[] =>
  readdirSync(dir).flatMap((n) => {
    const p = join(dir, n);
    return statSync(p).isDirectory() ? fichiers(p) : [p];
  });
const racine = resolve(process.cwd(), 'src/app');
const composantsS6a = [
  ...fichiers(join(racine, 'features/encaissement')), ...fichiers(join(racine, 'features/facture')),
  ...fichiers(join(racine, 'shared/numero-document')), ...fichiers(join(racine, 'shared/montant')),
  join(racine, 'features/cabinet/parametres.component.ts'),
].filter((f) => f.endsWith('.component.ts'));

describe('hygiène S6a : aucune chaîne en dur dans les gabarits, CSS logique, aucun accès Node hors tests', () => {
  /** Gabarit d'un composant sans les expressions {{ }}, les balises et la syntaxe de flux de contrôle : ne reste que le texte brut. */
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

  it('les composants S6a existent', () => {
    expect(composantsS6a.length).toBeGreaterThanOrEqual(5);
  });

  it.each(composantsS6a.map((f) => [f.split(/[\\/]/).slice(-2).join('/'), f]))('%s : le gabarit ne contient que des clés i18n et des expressions', (_nom, f) => {
    const brut = texteBrut(readFileSync(f, 'utf8')).replace(/[\s():,.;/%-]+/g, ' ').trim();
    expect(brut).toBe('');
  });

  it.each(composantsS6a.map((f) => [f.split(/[\\/]/).slice(-2).join('/'), f]))('%s : propriétés CSS logiques seulement (ni left ni right)', (_nom, f) => {
    const s = readFileSync(f, 'utf8');
    expect(s).not.toMatch(/\b(margin|padding|border)-(left|right)\b|text-align:\s*(left|right)|[^-\w](left|right)\s*:\s*[\d.]/);
  });

  it('aucun import node:fs ou process dans le code applicatif S6a (autorisés dans les specs et testing/ seulement)', () => {
    const sources = [...composantsS6a, ...fichiers(join(racine, 'features/encaissement')), ...fichiers(join(racine, 'features/facture')), ...fichiers(join(racine, 'shared/montant'))]
      .filter((f) => f.endsWith('.ts') && !f.endsWith('.spec.ts'));
    for (const f of new Set(sources)) {
      const s = readFileSync(f, 'utf8');
      expect(s, f).not.toMatch(/node:fs|node:path|\bprocess\./);
      expect(s, f).not.toMatch(/\b(localStorage|sessionStorage|console)\b/);
    }
  });
});
