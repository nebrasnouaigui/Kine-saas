import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { fichiers, lire, SRC } from '../../../scripts/garde-fous-lib.mjs';

/** T6 (ADR-030 décision 4) : icônes en SVG inline seulement. Ni `mat-icon`, ni police d'icônes, ni appel à un CDN de polices (ADR-003, ADR-010). */
const INTERDITS = [/<mat-icon\b/, /MatIconModule|MatIcon\b/, /material-icons/i, /material symbols/i, /fonts\.googleapis/, /fonts\.gstatic/, /font-awesome|fontawesome/i];
const sources = fichiers(SRC, (n) => /\.(ts|scss|css|html)$/.test(n) && !n.endsWith('.spec.ts'));

describe("garde-fou pas de police d'icônes", () => {
  it('aucun fichier source ne référence mat-icon, material-icons ou un CDN de polices', () => {
    const fautifs = sources.flatMap((f) => INTERDITS.filter((re) => re.test(lire(f))).map((re) => `${f} (${re})`));
    expect(fautifs).toEqual([]);
  });

  it('index.html et angular.json ne chargent aucune police externe', () => {
    expect(lire('index.html')).not.toMatch(/fonts\.googleapis|material-icons/i);
    expect(readFileSync(join(SRC, '..', 'angular.json'), 'utf8')).not.toMatch(/fonts\.googleapis|material-icons/i);
  });
});
