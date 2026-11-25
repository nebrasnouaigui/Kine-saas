import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { chargerTraductionsFr, providersTest } from '../../testing/fixtures';
import { TitrePageComponent } from './titre-page.component';

@Component({
  imports: [TitrePageComponent],
  template: `<app-titre-page titreCle="common.annuler" [sousTitre]="sousTitre"><button actions data-testid="mon-action" type="button">Go</button></app-titre-page>`,
})
class Hote {
  sousTitre: string | null = 'Camille Aubrac';
}

describe('TitrePageComponent (T5)', () => {
  function monter(sousTitre: string | null = 'Camille Aubrac') {
    TestBed.configureTestingModule({ imports: [Hote], providers: providersTest() });
    chargerTraductionsFr();
    const f = TestBed.createComponent(Hote);
    f.componentInstance.sousTitre = sousTitre;
    f.detectChanges();
    return f.nativeElement as HTMLElement;
  }

  it('un seul h1, titre traduit, sous-titre en donnée brute, zone d’actions projetée', () => {
    const el = monter();
    expect(el.querySelectorAll('h1').length).toBe(1);
    expect(el.querySelector('h1')?.textContent?.trim()).toBe('Annuler');
    expect(el.querySelector('[data-testid="titre-page"]')?.tagName).toBe('H1');
    expect(el.querySelector('[data-testid="titre-page-sous-titre"]')?.textContent?.trim()).toBe('Camille Aubrac');
    expect(el.querySelector('[data-testid="titre-page-actions"] [data-testid="mon-action"]')).toBeTruthy();
  });

  it('sans sous-titre : l’élément n’est pas rendu', () => {
    expect(monter(null).querySelector('[data-testid="titre-page-sous-titre"]')).toBeNull();
  });
});
