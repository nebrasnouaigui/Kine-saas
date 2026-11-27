import { describe, expect, it } from 'vitest';
import { OPTIONS_DIALOGUE_BUREAU, OPTIONS_DIALOGUE_PLEIN_ECRAN, optionsDialogue } from './options-dialogue';

/** U3b.6 : le dialogue d'encaissement s'affiche en PLEIN ÉCRAN sous 768 px (390 px de large : le pouce atteint le bouton de paiement), en boîte de 42 rem au-delà. */
describe('options-dialogue (plein écran sous 768 px)', () => {
  it('mobile : toute la largeur et toute la hauteur de la fenêtre, sans marge', () => {
    const o = optionsDialogue(true);
    expect(o).toBe(OPTIONS_DIALOGUE_PLEIN_ECRAN);
    expect(o.width).toBe('100vw');
    expect(o.maxWidth).toBe('100vw');
    expect(o.height).toBe('100dvh');
    expect(o.maxHeight).toBe('100dvh');
    expect(o.panelClass).toBe('dialogue-plein-ecran');
  });

  it('bureau : boîte de 42 rem, jamais plus large que 96 % de la fenêtre', () => {
    const o = optionsDialogue(false);
    expect(o).toBe(OPTIONS_DIALOGUE_BUREAU);
    expect(o.width).toBe('42rem');
    expect(o.maxWidth).toBe('96vw');
  });

  it('les deux jeux d’options sont distincts (aucun partage d’état)', () => {
    expect(OPTIONS_DIALOGUE_BUREAU).not.toEqual(OPTIONS_DIALOGUE_PLEIN_ECRAN);
  });
});
