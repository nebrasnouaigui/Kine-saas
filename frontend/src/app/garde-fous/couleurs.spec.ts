import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { SRC, compterCouleurs, lire, mesurerTout } from '../../../scripts/garde-fous-lib.mjs';

/**
 * U1a.1, T4 : aucune couleur littérale hors de src/styles/_tokens.scss. Cliquet par fichier (baseline-couleurs.json) : le compteur ne peut que baisser.
 * Les fichiers touchés par S-UI-1a doivent être à 0 ; chaque tranche suivante ajoute les siens à AU_ZERO.
 */
const baseline = JSON.parse(readFileSync(join(SRC, 'styles', 'baseline-couleurs.json'), 'utf8')) as Record<string, number>;
const mesure = mesurerTout(compterCouleurs, (f) => f.endsWith('_tokens.scss'));

const AU_ZERO_1A = [
  'styles.scss',
  'app/app.ts',
  'app/core/layout/shell.component.ts',
  'app/core/layout/accueil.component.ts',
  'app/core/layout/navigation-basse.component.ts',
  'app/core/layout/feuille-plus.component.ts',
  'app/shared/ui/icone.component.ts',
  'app/features/auth/connexion.component.ts',
  'app/features/auth/changer-mot-de-passe.component.ts',
  'styles/_material-overrides.scss',
];

describe('garde-fou couleurs littérales (U1a.1)', () => {
  it('le cliquet ne grossit pas : aucun fichier ne dépasse sa valeur de référence', () => {
    const exces = Object.entries(mesure).filter(([f, n]) => n > (baseline[f] ?? 0)).map(([f, n]) => `${f} : ${n} > ${baseline[f] ?? 0}`);
    expect(exces, `couleurs littérales en trop : ${exces.join(' ; ')}`).toEqual([]);
  });

  it('le cliquet descend : une valeur de référence trop haute est abaissée (npm run garde-fous:baselines)', () => {
    const perimees = Object.entries(baseline).filter(([f, n]) => (mesure[f] ?? 0) < n).map(([f]) => f);
    expect(perimees, `baseline à abaisser : ${perimees.join(', ')}`).toEqual([]);
  });

  it.each(AU_ZERO_1A)('fichier touché par S-UI-1a : %s est à 0 couleur littérale', (f) => {
    expect(mesure[f] ?? 0, `${f} contient des couleurs littérales : utiliser un jeton --kine-*`).toBe(0);
  });

  it('le fichier de jetons existe et est le seul à porter des couleurs', () => {
    expect(lire('styles/_tokens.scss')).toMatch(/--kine-neutre-fond:\s*#/);
  });

  it('détecte #hex, rgb() et rgba() dans un style en ligne, un .scss et un SVG', () => {
    expect(compterCouleurs('a.scss', 'a { color: #fff; background: rgba(0,0,0,.5); }')).toBe(2);
    expect(compterCouleurs('a.ts', 'styles: `.x { color: #b71c1c }`')).toBe(1);
    expect(compterCouleurs('a.ts', '<rect fill="#E7F1FB"/>')).toBe(1);
    expect(compterCouleurs('a.ts', '<div class="x" #contenu></div> color: var(--kine-texte)')).toBe(0);
  });
});
