import { describe, expect, it } from 'vitest';
import { ComptagePipe } from './comptage.pipe';

/** D-109 : une clé de comptage se choisit par le nombre (« une » pour 0 et 1, « plusieurs » dès 2), jamais « séance(s) ». */
describe('pipe comptage', () => {
  const p = new ComptagePipe();

  it('0 et 1 : forme « une » ; 2 et plus : forme « plusieurs »', () => {
    expect(p.transform('pec.sansAccord', 0)).toBe('pec.sansAccord.une');
    expect(p.transform('pec.sansAccord', 1)).toBe('pec.sansAccord.une');
    expect(p.transform('pec.sansAccord', 2)).toBe('pec.sansAccord.plusieurs');
    expect(p.transform('pec.sansAccord', 14)).toBe('pec.sansAccord.plusieurs');
  });

  it('un nombre absent ou non fini retombe sur « plusieurs » plutôt que de casser l’écran', () => {
    expect(p.transform('a', null)).toBe('a.plusieurs');
    expect(p.transform('a', undefined)).toBe('a.plusieurs');
    expect(p.transform('a', Number.NaN)).toBe('a.plusieurs');
  });

  it('deux nombres (série créée : n séances, s dates sautées) : une forme par nombre', () => {
    expect(p.transform('x', 1, 1)).toBe('x.une.une');
    expect(p.transform('x', 5, 1)).toBe('x.plusieurs.une');
    expect(p.transform('x', 1, 3)).toBe('x.une.plusieurs');
    expect(p.transform('x', 5, 3)).toBe('x.plusieurs.plusieurs');
  });
});
