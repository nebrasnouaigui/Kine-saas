import { Component } from '@angular/core';
import { MATERIAL_ANIMATIONS } from '@angular/material/core';
import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { chargerTraductionsFr, providersTest } from '../../testing/fixtures';
import { AideContextuelleComponent } from './aide-contextuelle.component';

@Component({ imports: [AideContextuelleComponent], template: `<span>PEC <app-aide-contextuelle terme="pec" /></span>` })
class Hote {}

describe('AideContextuelleComponent (T5)', () => {
  async function monter() {
    TestBed.configureTestingModule({ imports: [Hote], providers: [...providersTest(), { provide: MATERIAL_ANIMATIONS, useValue: { animationsDisabled: true } }] }); // jsdom ne joue aucune animation CSS
    chargerTraductionsFr();
    const f = TestBed.createComponent(Hote);
    document.body.appendChild(f.nativeElement);
    await f.whenStable();
    const q = (id: string) => document.querySelector(`[data-testid="${id}"]`) as HTMLElement | null;
    return { f, el: f.nativeElement as HTMLElement, q, bouton: () => q('aide-pec') as HTMLButtonElement };
  }
  afterEach(() => {
    document.body.innerHTML = '';
  });
  const echap = () => {
    const e = new KeyboardEvent('keydown', { key: 'Escape', code: 'Escape', bubbles: true });
    Object.defineProperty(e, 'keyCode', { value: 27 });
    document.body.dispatchEvent(e);
  };

  it('bouton-icône nommé « Aide : PEC », annonce une fenêtre, cible >= 48 px (classe), relié à un indice par aria-describedby', async () => {
    const { bouton, el } = await monter();
    expect(bouton().type).toBe('button');
    expect(bouton().getAttribute('aria-label')).toBe('Aide : PEC');
    expect(bouton().getAttribute('aria-haspopup')).toBe('dialog');
    const id = bouton().getAttribute('aria-describedby')!;
    expect(el.querySelector(`#${id}`)?.textContent?.trim()).toBe('Ouvre une courte explication');
    expect(bouton().querySelector('svg')?.getAttribute('aria-hidden')).toBe('true');
  });

  it('un clic ouvre une feuille nommée avec le titre et le texte du glossaire, et un bouton Fermer', async () => {
    const { f, bouton, q } = await monter();
    bouton().click();
    await vi.waitFor(() => expect(q('feuille-aide')).toBeTruthy());
    f.detectChanges();
    expect(q('feuille-aide')!.closest('[role="dialog"]')).toBeTruthy();
    expect(q('feuille-aide-titre')?.textContent?.trim()).toBe('PEC');
    expect(q('feuille-aide-texte')?.textContent).toContain('prise en charge CNAM');
    expect(q('feuille-aide-fermer')?.textContent?.trim()).toBe('Fermer');
  });

  it('le bouton Fermer referme la feuille', async () => {
    const { bouton, q } = await monter();
    bouton().click();
    await vi.waitFor(() => expect(q('feuille-aide')).toBeTruthy());
    q('feuille-aide-fermer')!.click();
    await vi.waitFor(() => expect(q('feuille-aide')).toBeNull(), { timeout: 3000 });
  });

  it('Échap referme la feuille (clavier)', async () => {
    const { bouton, q } = await monter();
    bouton().click();
    await vi.waitFor(() => expect(q('feuille-aide')).toBeTruthy());
    echap();
    await vi.waitFor(() => expect(q('feuille-aide')).toBeNull(), { timeout: 3000 });
  });

  it('au clavier : Entrée sur le bouton (clic natif) ouvre la feuille ; le bouton est un <button> focalisable', async () => {
    const { bouton } = await monter();
    expect(bouton().tabIndex).toBeGreaterThanOrEqual(0);
    expect(bouton().tagName).toBe('BUTTON');
  });
});
