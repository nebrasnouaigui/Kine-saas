import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { OverlayContainer } from '@angular/cdk/overlay';
import { CENTRES, URL_CENTRES } from '../../testing/pec.fixtures';
import { chargerTraductionsFr, providersTest } from '../../testing/fixtures';
import { BureauCnamPipe } from './bureau-cnam.pipe';
import { BureauCnamSelectComponent } from './bureau-cnam-select.component';

@Component({
  imports: [BureauCnamSelectComponent, ReactiveFormsModule],
  template: `<app-bureau-cnam-select [formControl]="ctrl" />`,
})
class HoteComponent {
  ctrl = new FormControl<string>('', { nonNullable: true });
}

@Component({ imports: [BureauCnamPipe], template: `<span data-testid="a">{{ '13' | bureauCnam: 'Ben Arous' }}</span><span data-testid="b">{{ '99' | bureauCnam: null }}</span>` })
class PipeHoteComponent {}

describe('BureauCnamSelectComponent (S4-18)', () => {
  let fixture: ComponentFixture<HoteComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  let overlay: HTMLElement;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const options = () => Array.from(overlay.querySelectorAll('[data-testid^="bureau-cnam-option-"]')).map((o) => o.getAttribute('data-testid')!.replace('bureau-cnam-option-', ''));
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
    await fixture.whenStable();
  };
  const saisir = async (texte: string) => {
    const i = q<HTMLInputElement>('bureau-cnam-input')!;
    i.focus();
    i.value = texte;
    i.dispatchEvent(new Event('input'));
    await maj();
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [HoteComponent], providers: providersTest() }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    chargerTraductionsFr();
    overlay = TestBed.inject(OverlayContainer).getContainerElement();
    fixture = TestBed.createComponent(HoteComponent);
    el = fixture.nativeElement;
    fixture.detectChanges();
    http.expectOne(URL_CENTRES).flush(CENTRES);
    await maj();
  });
  afterEach(() => http.verify());

  it('« ben » propose « 13 – Ben Arous » ; le choix donne le code et affiche le libellé', async () => {
    await saisir('ben');
    expect(options()).toEqual(['13']);
    expect(overlay.querySelector('[data-testid="bureau-cnam-option-13"]')?.textContent).toContain('13 – Ben Arous');
    (overlay.querySelector('[data-testid="bureau-cnam-option-13"]') as HTMLElement).click();
    await maj();
    expect(fixture.componentInstance.ctrl.value).toBe('13');
    expect(q<HTMLInputElement>('bureau-cnam-input')!.value).toBe('13 – Ben Arous');
    expect(q('bureau-cnam-avertissement')).toBeNull();
  });

  it('insensible à la casse et aux accents (« BEJA » trouve Béja) ; par le code (« 13 ») ; un bureau désactivé n’est pas proposé', async () => {
    await saisir('BEJA');
    expect(options()).toEqual(['25']);
    await saisir('13');
    expect(options()).toEqual(['13']);
    await saisir('med');
    expect(options()).toEqual([]);
  });

  it('un code absent de la liste est ACCEPTÉ avec un avertissement non bloquant, jamais une erreur de formulaire', async () => {
    await saisir('99');
    expect(fixture.componentInstance.ctrl.value).toBe('99');
    expect(fixture.componentInstance.ctrl.valid).toBe(true);
    expect(q('bureau-cnam-avertissement')?.textContent).toContain('liste non officielle');
    await saisir('13');
    expect(q('bureau-cnam-avertissement')).toBeNull();
  });

  it('une valeur écrite par le formulaire s’affiche en libellé, y compris pour un bureau désactivé (sans avertissement)', async () => {
    fixture.componentInstance.ctrl.setValue('70');
    await maj();
    expect(q<HTMLInputElement>('bureau-cnam-input')!.value).toBe('70 – Médenine');
    expect(q('bureau-cnam-avertissement')).toBeNull();
    fixture.componentInstance.ctrl.setValue('99');
    await maj();
    expect(q<HTMLInputElement>('bureau-cnam-input')!.value).toBe('99');
    expect(q('bureau-cnam-avertissement')).toBeTruthy();
  });

  it('désactivé par le formulaire (PEC confirmée) : le champ n’est plus modifiable', async () => {
    fixture.componentInstance.ctrl.disable();
    await maj();
    expect(q<HTMLInputElement>('bureau-cnam-input')!.disabled).toBe(true);
  });
});

describe('BureauCnamPipe : « 13 (Ben Arous) » partout', () => {
  it('nom connu : « 13 (Ben Arous) » ; nom nul : « 99 (bureau inconnu) »', async () => {
    await TestBed.configureTestingModule({ imports: [PipeHoteComponent], providers: providersTest() }).compileComponents();
    chargerTraductionsFr();
    const f = TestBed.createComponent(PipeHoteComponent);
    f.detectChanges();
    const t = (id: string) => (f.nativeElement as HTMLElement).querySelector(`[data-testid="${id}"]`)!.textContent;
    expect(t('a')).toBe('13 (Ben Arous)');
    expect(t('b')).toBe('99 (bureau inconnu)');
  });
});
