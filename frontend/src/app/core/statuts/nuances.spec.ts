import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { SRC } from '../../../../scripts/garde-fous-lib.mjs';
import { ICONES } from '../../shared/ui/icones';
import { ICONE_PAR_NUANCE, NUANCES, estNuance } from './nuances';

describe('nuances (légende de workflows-metier.md section 0)', () => {
  it('exactement les 5 nuances : neutre, cours, succes, attention, erreur', () => {
    expect([...NUANCES]).toEqual(['neutre', 'cours', 'succes', 'attention', 'erreur']);
  });

  it('chaque nuance a une icône du registre (le mot ne vient jamais sans icône)', () => {
    for (const n of NUANCES) expect(Object.keys(ICONES), n).toContain(ICONE_PAR_NUANCE[n]);
  });

  it('chaque nuance a ses trois jetons fond, texte, bord dans _tokens.scss', () => {
    const jetons = readFileSync(join(SRC, 'styles', '_tokens.scss'), 'utf8');
    for (const n of NUANCES) for (const p of ['fond', 'texte', 'bord']) expect(jetons, `--kine-${n}-${p}`).toContain(`--kine-${n}-${p}:`);
  });

  it('estNuance reconnaît les 5 et refuse le reste', () => {
    expect(NUANCES.every(estNuance)).toBe(true);
    for (const x of ['', 'rouge', 'ERREUR', null, undefined, 3]) expect(estNuance(x)).toBe(false);
  });
});
