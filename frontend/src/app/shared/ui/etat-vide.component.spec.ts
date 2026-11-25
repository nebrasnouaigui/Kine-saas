import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { SECRETAIRE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { ActionUi } from './action-ui';
import { EtatVideComponent } from './etat-vide.component';

@Component({
  imports: [EtatVideComponent],
  template: `<app-etat-vide titreCle="common.annuler" texteCle="common.chargement" [action]="action()" [positif]="positif()" />`,
})
class Hote {
  action = signal<ActionUi | null>(null);
  positif = signal(false);
}

const ajouter = (declencher = vi.fn(), extra: Partial<ActionUi> = {}): ActionUi => ({ id: 'ajouter', libelleCle: 'common.creer', testid: 'etat-vide-ajouter', declencher, ...extra });

describe('EtatVideComponent (T5)', () => {
  function monter() {
    TestBed.configureTestingModule({ imports: [Hote], providers: providersTest() });
    chargerTraductionsFr();
    const f = TestBed.createComponent(Hote);
    f.detectChanges();
    const el = f.nativeElement as HTMLElement;
    return { f, hote: f.componentInstance, el, q: (id: string) => el.querySelector(`[data-testid="${id}"]`) as HTMLElement | null };
  }

  it('rend un titre (h2) et une phrase, via i18n', () => {
    const { q, el } = monter();
    expect(el.querySelector('h2')?.textContent?.trim()).toBe('Annuler');
    expect(q('etat-vide-titre')?.tagName).toBe('H2');
    expect(q('etat-vide-texte')?.textContent?.trim()).toBe('Chargement...');
  });

  it('avec une action : un seul bouton principal qui déclenche l’action', () => {
    const { f, hote, q, el } = monter();
    const declencher = vi.fn();
    hote.action.set(ajouter(declencher));
    f.detectChanges();
    expect(el.querySelectorAll('button').length).toBe(1);
    q('etat-vide-ajouter')!.click();
    expect(declencher).toHaveBeenCalledTimes(1);
  });

  it('droit manquant : « À faire par le kiné : ... » à la place du bouton', () => {
    const { f, hote, q, el } = monter();
    connecterEn(SECRETAIRE);
    hote.action.set(ajouter(vi.fn(), { permission: 'PRISE_EN_CHARGE_ECRIRE' }));
    f.detectChanges();
    expect(el.querySelector('button')).toBeNull();
    expect(q('action-reservee')?.textContent?.trim()).toBe('À faire par le kiné : créer');
  });

  it('variante positive (ex. « Aucun impayé ») : aucun bouton même si une action est donnée', () => {
    const { f, hote, q, el } = monter();
    hote.action.set(ajouter());
    hote.positif.set(true);
    f.detectChanges();
    expect(el.querySelector('button')).toBeNull();
    expect(q('etat-vide')?.getAttribute('data-variante')).toBe('positif');
  });

  it('sans action : pas de bouton ; la forme géométrique est décorative (aria-hidden)', () => {
    const { el, q } = monter();
    expect(el.querySelector('button')).toBeNull();
    expect(q('etat-vide')?.getAttribute('data-variante')).toBe('neutre');
    expect(el.querySelector('svg')?.getAttribute('aria-hidden')).toBe('true');
  });
});
