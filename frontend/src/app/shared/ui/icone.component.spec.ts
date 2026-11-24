import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { IconeComponent } from './icone.component';
import { ICONES, NOMS_ICONES, NomIcone } from './icones';

@Component({
  imports: [IconeComponent],
  template: `<app-icone [nom]="nom" [reflechir]="reflechir" [grand]="grand" />`,
})
class Hote {
  nom: NomIcone = 'agenda';
  reflechir = false;
  grand = false;
}

describe('IconeComponent (T12, ADR-030 décision 4)', () => {
  function monter(init: Partial<Hote> = {}) {
    TestBed.configureTestingModule({ imports: [Hote] });
    const f = TestBed.createComponent(Hote);
    Object.assign(f.componentInstance, init);
    f.detectChanges();
    return f;
  }

  it('rend un SVG décoratif : aria-hidden, non focalisable, viewBox 24', () => {
    const svg = monter().nativeElement.querySelector('svg') as SVGElement;
    expect(svg.getAttribute('aria-hidden')).toBe('true');
    expect(svg.getAttribute('focusable')).toBe('false');
    expect(svg.getAttribute('viewBox')).toBe('0 0 24 24');
  });

  it('dessine les formes du registre pour le nom demandé (aucune police, aucune image)', () => {
    const f = monter({ nom: 'agenda' });
    expect(f.nativeElement.querySelectorAll('svg rect, svg path, svg circle').length).toBe(ICONES['agenda'].length);
    expect(f.nativeElement.querySelector('img, mat-icon, i')).toBeNull();
  });

  it('reflechir ajoute la classe qui inverse l’icône sous dir=rtl ; absent par défaut', () => {
    expect(monter().nativeElement.querySelector('svg').classList.contains('reflechir')).toBe(false);
    TestBed.resetTestingModule();
    expect(monter({ nom: 'chevron', reflechir: true }).nativeElement.querySelector('svg').classList.contains('reflechir')).toBe(true);
  });

  it('grand agrandit l’icône (barre basse)', () => {
    expect(monter({ grand: true }).nativeElement.querySelector('svg').classList.contains('grand')).toBe(true);
  });

  it('une icône inconnue est une erreur de développement (jamais un trou silencieux)', () => {
    TestBed.configureTestingModule({ imports: [Hote] });
    const f = TestBed.createComponent(Hote);
    f.componentInstance.nom = 'inconnue' as NomIcone;
    expect(() => f.detectChanges()).toThrow(/inconnue/);
  });

  it('le registre couvre la navigation, les nuances et les actions courantes', () => {
    for (const n of ['agenda', 'patients', 'piece', 'plus', 'aide', 'deconnexion', 'impayes', 'journal', 'parametres', 'horloge', 'coche', 'alerte', 'erreur', 'info', 'chevron', 'retour', 'fermer', 'cadenas']) {
      expect(NOMS_ICONES, n).toContain(n);
    }
  });
});
