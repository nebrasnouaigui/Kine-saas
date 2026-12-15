import { TranslateService } from '@ngx-translate/core';
import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { NUANCES, Nuance } from '../../core/statuts/nuances';
import { chargerTraductionsFr, providersTest } from '../../testing/fixtures';
import { NomIcone } from './icones';
import { StatutBadgeComponent } from './statut-badge.component';

@Component({
  imports: [StatutBadgeComponent],
  template: `<app-statut-badge [libelleCle]="cle()" [nuance]="nuance()" [code]="code()" [icone]="icone()" [parametres]="parametres()" />`,
})
class Hote {
  cle = signal('statut.PLANIFIE');
  nuance = signal<Nuance>('neutre');
  code = signal('PLANIFIE');
  icone = signal<NomIcone | undefined>(undefined);
  parametres = signal<Record<string, unknown> | undefined>(undefined);
}

describe('StatutBadgeComponent (U1b.3, T1)', () => {
  beforeEach(() => TestBed.configureTestingModule({ imports: [Hote], providers: providersTest() }));

  function monter() {
    const f = TestBed.createComponent(Hote);
    f.detectChanges();
    return { f, hote: f.componentInstance, el: f.nativeElement as HTMLElement, badge: () => (f.nativeElement as HTMLElement).querySelector('app-statut-badge span.badge') as HTMLElement };
  }

  it.each(NUANCES)('nuance %s : rend le MOT et l\'ICÔNE ensemble, avec la classe de nuance et data-code', (n) => {
    chargerTraductionsFr();
    const { f, hote, badge } = monter();
    hote.nuance.set(n);
    f.detectChanges();
    expect(badge().querySelector('.mot')?.textContent?.trim()).toBe('Planifié');
    expect(badge().querySelector('app-icone svg')).toBeTruthy();
    expect(badge().getAttribute('data-nuance')).toBe(n);
    expect(badge().getAttribute('data-code')).toBe('PLANIFIE');
  });

  it("l'icône par défaut dérive de la nuance et peut être remplacée", () => {
    const { f, hote, el } = monter();
    const paths = () => el.querySelector('app-icone svg')?.innerHTML;
    hote.nuance.set('succes');
    f.detectChanges();
    const coche = paths();
    hote.nuance.set('erreur');
    f.detectChanges();
    expect(paths()).not.toBe(coche);
    hote.icone.set('horloge');
    hote.nuance.set('succes');
    f.detectChanges();
    expect(paths()).not.toBe(coche);
  });

  it('le libellé accepte des paramètres (comptage)', () => {
    TestBed.inject(TranslateService).setTranslation('fr', { x: { reste: '{{n}} restantes' } });
    const { f, hote, el } = monter();
    hote.cle.set('x.reste');
    hote.parametres.set({ n: 4 });
    f.detectChanges();
    expect(el.querySelector('.mot')?.textContent?.trim()).toBe('4 restantes');
  });

  it('une nuance sans libellé fait échouer le rendu (jamais une pastille muette)', () => {
    const { f, hote } = monter();
    hote.cle.set('');
    expect(() => f.detectChanges()).toThrow(/libell/i);
  });

  it('une nuance hors des 5 fait échouer le rendu', () => {
    const { f, hote } = monter();
    hote.nuance.set('rouge' as Nuance);
    expect(() => f.detectChanges()).toThrow(/nuance/i);
  });

  it('un code vide fait échouer le rendu (les e2e lisent data-code)', () => {
    const { f, hote } = monter();
    hote.code.set('');
    expect(() => f.detectChanges()).toThrow(/code/i);
  });
});

