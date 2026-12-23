import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { SRC, compterPhysiques, mesurerTout } from '../../../scripts/garde-fous-lib.mjs';

/**
 * U1a.3, T5 : CSS logiques seulement (RTL prêt par construction). Cliquet par fichier (baseline-rtl.json) : ne peut que baisser.
 * Exceptions justifiées : aucune au départ (la baseline est vide). Les fichiers touchés par S-UI-1a sont à 0 par construction.
 */
const baseline = JSON.parse(readFileSync(join(SRC, 'styles', 'baseline-rtl.json'), 'utf8')) as Record<string, number>;
const mesure = mesurerTout(compterPhysiques);

describe('garde-fou CSS logiques / RTL (U1a.3)', () => {
  it('aucun fichier ne dépasse sa valeur de référence (margin-left, padding-right, border-left, text-align: left, float, left:, right:)', () => {
    const exces = Object.entries(mesure).filter(([f, n]) => n > (baseline[f] ?? 0)).map(([f, n]) => `${f} : ${n}`);
    expect(exces, `propriétés physiques à remplacer par des logiques : ${exces.join(' ; ')}`).toEqual([]);
  });

  it('une valeur de référence trop haute est abaissée', () => {
    const perimees = Object.entries(baseline).filter(([f, n]) => (mesure[f] ?? 0) < n).map(([f]) => f);
    expect(perimees).toEqual([]);
  });

  it.each(['styles.scss', 'app/app.ts', 'app/core/layout/shell.component.ts', 'app/core/layout/accueil.component.ts', 'app/features/auth/connexion.component.ts', 'app/features/auth/changer-mot-de-passe.component.ts'])(
    'fichier touché par S-UI-1a : %s est à 0',
    (f) => {
      expect(mesure[f] ?? 0).toBe(0);
    },
  );

  it('détecte chaque famille de propriétés physiques', () => {
    const cas = ['a{margin-left:1px}', 'a{margin-right:1px}', 'a{padding-left:1px}', 'a{padding-right:1px}', 'a{border-left:1px solid}', 'a{text-align: left}', 'a{text-align:right}', 'a{float:left}', 'a{position:absolute;left:0}', 'a{ right: 0 }'];
    for (const c of cas) expect(compterPhysiques('x.scss', c), c).toBeGreaterThanOrEqual(1);
    expect(compterPhysiques('x.scss', 'a{margin-inline:1px;padding-block:2px;inset-inline-start:0;text-align:start;border-inline-end:1px}')).toBe(0);
  });

  it('lit aussi les styles en ligne des .ts', () => {
    expect(compterPhysiques('x.ts', 'styles: `.a { margin-left: 1px }`')).toBe(1);
    expect(compterPhysiques('x.ts', '<p style="padding-left: 1rem"></p>')).toBe(1);
  });
});
