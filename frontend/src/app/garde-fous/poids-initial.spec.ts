import { mkdirSync, mkdtempSync, readFileSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { RACINE, lire, poidsInitial } from '../../../scripts/garde-fous-lib.mjs';

/**
 * T7 (U1a.8) : le script de mesure du poids initial lit index.html puis suit les imports statiques ; il est testé ici sur un faux dossier de build.
 * La comparaison au chiffre consigné se lance avec `npm run build:poids -- <dossier>` après un `ng build --output-path <dossier>`.
 */
function fauxBuild(): string {
  const d = mkdtempSync(join(tmpdir(), 'kine-poids-'));
  writeFileSync(join(d, 'index.html'), '<html><link rel="stylesheet" href="styles-A.css"><link rel="modulepreload" href="chunk-B.js"><script src="main-C.js" type="module"></script></html>');
  writeFileSync(join(d, 'styles-A.css'), 'x'.repeat(100));
  writeFileSync(join(d, 'main-C.js'), 'import{a}from"./chunk-B.js";import("./chunk-LAZY.js");' + 'y'.repeat(50));
  writeFileSync(join(d, 'chunk-B.js'), 'import"./chunk-D.js";' + 'z'.repeat(200));
  writeFileSync(join(d, 'chunk-D.js'), 'w'.repeat(300));
  writeFileSync(join(d, 'chunk-LAZY.js'), 'v'.repeat(5000));
  return d;
}

describe('mesure du poids initial (U1a.8)', () => {
  it("somme les fichiers d'index.html et leurs imports statiques, ignore les imports dynamiques", () => {
    const d = fauxBuild();
    const { total, fichiers } = poidsInitial(d);
    const attendu = 100 + (readFileSync(join(d, 'main-C.js')).length) + readFileSync(join(d, 'chunk-B.js')).length + 300;
    expect(total).toBe(attendu);
    expect(fichiers.map((f) => f.ref).sort()).toEqual(['chunk-B.js', 'chunk-D.js', 'main-C.js', 'styles-A.css']);
  });

  it('le chiffre consigné existe, en octets, et vaut la mesure de départ (654,24 kB) ou moins', () => {
    const ref = JSON.parse(readFileSync(join(RACINE, 'poids-initial.json'), 'utf8')) as { octets: number };
    expect(ref.octets).toBeGreaterThan(300_000);
    expect(ref.octets).toBeLessThanOrEqual(654_237);
  });

  it('un dossier de build vide ne se confond pas avec un poids nul', () => {
    const d = mkdtempSync(join(tmpdir(), 'kine-poids-'));
    mkdirSync(d, { recursive: true });
    writeFileSync(join(d, 'index.html'), '<html></html>');
    expect(poidsInitial(d).total).toBe(0);
  });

  it('le démarrage (app.config.ts) n’importe aucun composant Material : le paginateur (avec son sélecteur et son champ) alourdissait l’initial de plus de 300 kB (mesure du 2026-11-24)', () => {
    expect(lire('app/app.config.ts')).not.toMatch(/@angular\/material\/(paginator|select|form-field|tooltip)/);
    expect(lire('app/app.config.ts')).not.toContain('PaginatorIntlI18n');
  });

  it.each(['app/features/patients/patients-liste.component.ts', 'app/features/audit/audit-journal.component.ts', 'app/features/encaissement/impayes-liste.component.ts'])(
    '%s fournit lui-même les libellés traduits du paginateur (fournis par composant, plus au démarrage)',
    (f) => {
      expect(lire(f)).toMatch(/provide:\s*MatPaginatorIntl,\s*useClass:\s*PaginatorIntlI18n/);
    },
  );
});
