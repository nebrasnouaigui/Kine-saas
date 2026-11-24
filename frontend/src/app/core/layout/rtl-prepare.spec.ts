import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { KINE, providersTest } from '../../testing/fixtures';
import { AuthService } from '../auth/auth.service';
import { ConnexionComponent } from '../../features/auth/connexion.component';
import { ARABE_ACTIF } from '../i18n/langue.config';
import { ShellComponent } from './shell.component';
import { ECRAN_MOBILE } from './utilisation-mobile';

@Component({ template: '' })
class Vide {}

/**
 * T17, U1a.3 : RTL PRÉPARÉ, pas livré. Shell et connexion montés avec dir="rtl" posé à la main (texte français, sans traduction) : aucune erreur de rendu.
 * jsdom ne calcule pas la mise en page : le débordement horizontal réel est contrôlé par l'e2e mobile (Chrome, dir=rtl injecté). arabeActif reste faux.
 */
describe('RTL préparé (U1a.3) : aucune erreur de rendu avec dir="rtl"', () => {
  beforeEach(() => document.documentElement.setAttribute('dir', 'rtl'));
  afterEach(() => document.documentElement.setAttribute('dir', 'ltr'));

  it.each([true, false])('shell (mobile=%s) : barre, entrées et contenu sont rendus, aucun bouton de langue', async (mobile) => {
    await TestBed.configureTestingModule({
      imports: [ShellComponent],
      providers: [...providersTest([{ path: 'agenda', component: Vide }]), { provide: ECRAN_MOBILE, useValue: signal(mobile) }, { provide: ARABE_ACTIF, useValue: false }],
    }).compileComponents();
    TestBed.inject(AuthService).login('a@example.test', 'b').subscribe();
    TestBed.inject(HttpTestingController).expectOne('/api/v1/auth/login').flush(KINE);
    const f = TestBed.createComponent(ShellComponent);
    await f.whenStable();
    f.detectChanges();
    const el = f.nativeElement as HTMLElement;
    expect(el.querySelector('[data-testid="menu-agenda"]')).toBeTruthy();
    expect(el.querySelector('main')).toBeTruthy();
    expect(el.querySelector('[data-testid="langue-bascule"]')).toBeNull();
    expect(document.documentElement.getAttribute('dir')).toBe('rtl');
  });

  it('connexion : formulaire rendu, aucun bouton de langue (drapeau arabe faux)', async () => {
    await TestBed.configureTestingModule({ imports: [ConnexionComponent], providers: providersTest() }).compileComponents();
    const f = TestBed.createComponent(ConnexionComponent);
    await f.whenStable();
    const el = f.nativeElement as HTMLElement;
    expect(el.querySelector('[data-testid="connexion-form"]')).toBeTruthy();
    expect(el.querySelector('[data-testid="langue-ar"]')).toBeNull();
    expect(el.querySelector('[data-testid="langue-fr"]')).toBeNull();
  });

  it('l’icône directionnelle porte la classe d’inversion (le style :dir(rtl) fait le reste)', async () => {
    const { IconeComponent } = await import('../../shared/ui/icone.component');
    TestBed.configureTestingModule({ imports: [IconeComponent] });
    const f = TestBed.createComponent(IconeComponent);
    f.componentRef.setInput('nom', 'chevron');
    f.componentRef.setInput('reflechir', true);
    f.detectChanges();
    expect(f.nativeElement.querySelector('svg').classList.contains('reflechir')).toBe(true);
  });
});
