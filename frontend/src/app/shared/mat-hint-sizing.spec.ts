import { readFileSync, readdirSync, statSync } from 'node:fs';
import { join, resolve } from 'node:path';

const fichiers = (dir: string): string[] =>
  readdirSync(dir).flatMap((n) => {
    const p = join(dir, n);
    return statSync(p).isDirectory() ? fichiers(p) : [p];
  });
const composants = fichiers(resolve(process.cwd(), 'src/app')).filter((f) => f.endsWith('.component.ts'));

/** Les `<mat-form-field>` d'un gabarit : [balise ouvrante, contenu]. */
const champs = (source: string): { ouvrante: string; contenu: string }[] =>
  Array.from(source.matchAll(/(<mat-form-field\b[^>]*>)([\s\S]*?)<\/mat-form-field>/g)).map((m) => ({ ouvrante: m[1], contenu: m[2] }));

describe('D-78 : un champ Material avec une aide (mat-hint) ne déborde pas sur le champ suivant (subscriptSizing="dynamic")', () => {
  it('des composants à balayer existent', () => {
    expect(composants.length).toBeGreaterThan(20);
    expect(composants.some((f) => champs(readFileSync(f, 'utf8')).some((c) => c.contenu.includes('<mat-hint')))).toBe(true);
  });

  it('tous les <mat-form-field> qui contiennent un <mat-hint> déclarent subscriptSizing="dynamic" (formulaires de paiement, encaissement, correction, agenda, patients, utilisateurs, PEC)', () => {
    const fautifs = composants.flatMap((f) =>
      champs(readFileSync(f, 'utf8'))
        .filter((c) => c.contenu.includes('<mat-hint') && !/subscriptSizing="dynamic"/.test(c.ouvrante))
        .map(() => f.split(/[\\/]/).slice(-2).join('/')),
    );
    expect(fautifs).toEqual([]);
  });
});
