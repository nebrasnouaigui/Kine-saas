import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { Nuance } from '../../core/statuts/nuances';
import { chargerTraductionsFr, providersTest } from '../../testing/fixtures';
import { ActionUi } from './action-ui';
import { CarteObjetComponent } from './carte-objet.component';

const act = (id: string): ActionUi => ({ id, libelleCle: 'common.creer', testid: `c-${id}`, declencher: vi.fn() });

@Component({
  imports: [CarteObjetComponent],
  template: `
    <app-carte-objet [titre]="titre" statutLibelleCle="common.chargement" [statutNuance]="nuance()" statutCode="CHARGE" [principale]="principale()"
      [secondaires]="secondaires()" [attenuee]="attenuee()">
      <p data-testid="corps">Corps de la carte</p>
      <p message data-testid="message">Un message</p>
    </app-carte-objet>
  `,
})
class Hote {
  titre = 'Camille Aubrac';
  nuance = signal<Nuance>('cours');
  principale = signal<ActionUi | null>(act('a'));
  secondaires = signal<ActionUi[]>([act('b')]);
  attenuee = signal(false);
}

describe('CarteObjetComponent (T5)', () => {
  function monter() {
    TestBed.configureTestingModule({ imports: [Hote], providers: providersTest() });
    chargerTraductionsFr();
    const f = TestBed.createComponent(Hote);
    f.detectChanges();
    const el = f.nativeElement as HTMLElement;
    return { f, hote: f.componentInstance, el, q: (id: string) => el.querySelector(`[data-testid="${id}"]`) as HTMLElement | null };
  }

  it('en-tête : titre (donnée) et StatutBadge ; corps projeté ; pied : ProchaineAction', () => {
    const { q, el } = monter();
    expect(q('carte-objet-titre')?.textContent?.trim()).toBe('Camille Aubrac');
    expect(el.querySelector('app-statut-badge [data-code="CHARGE"]')).toBeTruthy();
    expect(el.querySelector('app-statut-badge .mot')?.textContent?.trim()).toBe('Chargement...');
    expect(q('corps')).toBeTruthy();
    expect(q('c-a')).toBeTruthy();
    expect(q('c-b')).toBeTruthy();
    expect(q('carte-objet-pied')?.contains(q('c-a'))).toBe(true);
  });

  it('la zone [message] (erreur à côté de la cause, U2.7) est projetée dans la carte, avant le pied', () => {
    const { q } = monter();
    const zone = q('carte-objet-message')!;
    expect(zone.contains(q('message'))).toBe(true);
    expect(zone.compareDocumentPosition(q('carte-objet-pied')!) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
  });

  it('la nuance du statut colore le filet de la carte (data-nuance), jamais seule : le badge a mot et icône', () => {
    const { f, hote, q } = monter();
    expect(q('carte-objet')?.getAttribute('data-nuance')).toBe('cours');
    hote.nuance.set('succes');
    f.detectChanges();
    expect(q('carte-objet')?.getAttribute('data-nuance')).toBe('succes');
  });

  it('carte atténuée (séance annulée) : drapeau data-attenuee', () => {
    const { f, hote, q } = monter();
    expect(q('carte-objet')?.hasAttribute('data-attenuee')).toBe(false);
    hote.attenuee.set(true);
    f.detectChanges();
    expect(q('carte-objet')?.getAttribute('data-attenuee')).toBe('true');
  });

  it('sans action : pas de pied', () => {
    const { f, hote, q } = monter();
    hote.principale.set(null);
    hote.secondaires.set([]);
    f.detectChanges();
    expect(q('carte-objet-pied')).toBeNull();
  });
});
