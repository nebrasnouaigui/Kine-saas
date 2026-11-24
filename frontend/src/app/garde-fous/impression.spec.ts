import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { SRC } from '../../../scripts/garde-fous-lib.mjs';

/** T-print (plan S-UI, ADR-023) : à l'impression, ni la barre haute, ni la barre basse, ni les éléments `.no-print` ne sortent ; fond et texte viennent des jetons d'impression. */
describe('garde-fou impression (ADR-023)', () => {
  const css = readFileSync(join(SRC, 'styles.scss'), 'utf8');
  const bloc = /@media print\s*\{([\s\S]*)\}\s*$/.exec(css)?.[1] ?? '';

  it('le bloc @media print masque mat-toolbar, nav.barre-basse et .no-print', () => {
    expect(bloc).not.toBe('');
    expect(bloc).toMatch(/mat-toolbar/);
    expect(bloc).toMatch(/nav\.barre-basse/);
    expect(bloc).toMatch(/\.no-print/);
    expect(bloc).toMatch(/display:\s*none\s*!important/);
  });

  it('le fond et le texte imprimés viennent des jetons --kine-imprime-*', () => {
    expect(bloc).toContain('var(--kine-imprime-fond)');
    expect(bloc).toContain('var(--kine-imprime-texte)');
  });

  it('la barre basse et la barre haute mobile portent .no-print / barre-basse dans leur gabarit', () => {
    const basse = readFileSync(join(SRC, 'app/core/layout/navigation-basse.component.ts'), 'utf8');
    const shell = readFileSync(join(SRC, 'app/core/layout/shell.component.ts'), 'utf8');
    expect(basse).toMatch(/<nav[^>]*class="barre-basse/);
    expect(shell).toMatch(/class="barre-fine no-print"/);
  });
});
