import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { SRC } from '../../../scripts/garde-fous-lib.mjs';

/**
 * U3b.8 (D-C5), T8 : le filigrane (« Facture d'essai », « Annulée ») ne recouvre plus les dates ni le lien d'origine. Seuls la POSITION et l'OPACITÉ changent, jamais un texte.
 * Un navigateur sans mise en page (jsdom) ne mesure rien : on contrôle donc les règles CSS elles-mêmes, dans les quatre documents imprimables.
 * Règle : le filigrane est calé EN BAS du document, derrière le contenu (z-index), très pâle, sans souris ; tout le reste du document passe au-dessus.
 */
const DOCUMENTS = [
  'app/features/facture/facture-imprimable.component.ts',
  'app/features/facture-pec/facture-pec-document.component.ts', // le document (extrait de la facture imprimable en S7a lot 2, partagé avec l'impression en lot)
  'app/features/encaissement/recu-imprimable.component.ts',
];

const styles = (f: string): string => /styles:\s*`([\s\S]*?)`,?\s*\}\)/.exec(readFileSync(join(SRC, f), 'utf8'))?.[1] ?? '';
/** Corps de la première règle dont le sélecteur est exactement `selecteur` (hors `@media`). */
const regle = (css: string, selecteur: string): string => {
  const hors = css.replace(/@media[^{]*\{[\s\S]*?\n {4}\}\n/g, '');
  const m = new RegExp(`(?:^|\\n)\\s*${selecteur.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}\\s*\\{([^}]*)\\}`).exec(hors);
  return m?.[1] ?? '';
};
const nombre = (corps: string, propriete: string): number | null => {
  const m = new RegExp(`${propriete}:\\s*([0-9.]+)`).exec(corps);
  return m ? Number(m[1]) : null;
};

describe('filigrane des documents : ni sur les dates ni sur le lien d’origine (D-C5)', () => {
  it.each(DOCUMENTS)('%s : le filigrane est en bas du document, pas au milieu', (f) => {
    const css = styles(f);
    const f1 = regle(css, '.filigrane');
    expect(f1, `règle .filigrane absente de ${f}`).not.toBe('');
    expect(f1).toMatch(/inset-block-end:\s*\d/);
    expect(f1, 'ancien calage au milieu (inset-block-start en pourcentage)').not.toMatch(/inset-block-start:\s*\d+%/);
    expect(css, 'la variante « annulée » ne remonte pas au milieu').not.toMatch(/\.filigrane\.annulee\s*\{[^}]*inset-block-start/);
  });

  it.each(DOCUMENTS)('%s : opacité très faible à l’écran (<= 0,15) et à l’impression (<= 0,2), derrière le contenu, sans interaction', (f) => {
    const css = styles(f);
    const f1 = regle(css, '.filigrane');
    expect(nombre(f1, 'opacity')).not.toBeNull();
    expect(nombre(f1, 'opacity')!).toBeLessThanOrEqual(0.15);
    expect(f1).toMatch(/z-index:\s*0/);
    expect(f1).toMatch(/pointer-events:\s*none/);
    const impression = /@media print\s*\{([\s\S]*)\n {4}\}/.exec(css)?.[1] ?? '';
    const op = /\.filigrane\s*\{[^}]*opacity:\s*([0-9.]+)/.exec(impression)?.[1];
    expect(op, 'opacité d’impression du filigrane').toBeDefined();
    expect(Number(op)).toBeLessThanOrEqual(0.2);
  });

  it.each(DOCUMENTS)('%s : tout le contenu du document (dates, lien d’origine) est AU-DESSUS du filigrane', (f) => {
    const css = styles(f);
    expect(css).toMatch(/\.document-imprimable\s*>\s*:not\(\.filigrane\)\s*\{[^}]*position:\s*relative;[^}]*z-index:\s*1/);
  });

  it.each(DOCUMENTS)('%s : la couleur du filigrane vient d’un jeton, pas d’une valeur littérale', (f) => {
    const css = styles(f);
    expect(css).not.toMatch(/#[0-9a-fA-F]{3,8}\b/);
  });
});
