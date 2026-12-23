import { TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { vi } from 'vitest';
import { Moi } from '../api/models';
import { KINE, LECTEUR, SECRETAIRE, providersTest } from '../../testing/fixtures';
import { AuthService } from '../auth/auth.service';
import { PraticiensService } from '../api/praticiens.service';
import { CabinetStore } from '../cabinet/cabinet.store';
import { ARABE_ACTIF } from '../i18n/langue.config';
import { AccueilComponent } from './accueil.component';
import { ShellComponent } from './shell.component';

describe('ShellComponent (menu selon permissions)', () => {
  let http: HttpTestingController;

  async function monter(moi: Moi, arabe = false) {
    await TestBed.configureTestingModule({
      imports: [ShellComponent],
      providers: [...providersTest(), { provide: ARABE_ACTIF, useValue: arabe }],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    TestBed.inject(AuthService).login('a@example.test', 'b').subscribe();
    http.expectOne('/api/v1/auth/login').flush(moi);
    const f = TestBed.createComponent(ShellComponent);
    await f.whenStable();
    f.detectChanges();
    return f;
  }
  const q = (el: HTMLElement, id: string) => el.querySelector(`[data-testid="${id}"]`) as HTMLElement | null;

  it('le kiné voit Utilisateurs et Journal', async () => {
    const f = await monter(KINE);
    expect(q(f.nativeElement, 'menu-utilisateurs')).toBeTruthy();
    expect(q(f.nativeElement, 'menu-audit')).toBeTruthy();
    expect(q(f.nativeElement, 'menu-patients')).toBeTruthy();
  });

  it('S3 : le kiné voit Agenda et Paramètres ; la secrétaire voit Agenda mais pas Paramètres', async () => {
    const f = await monter(KINE);
    expect(q(f.nativeElement, 'menu-agenda')).toBeTruthy();
    expect(q(f.nativeElement, 'menu-parametres')).toBeTruthy();
    TestBed.resetTestingModule();
    const g = await monter(SECRETAIRE);
    expect(q(g.nativeElement, 'menu-agenda')).toBeTruthy();
    expect(q(g.nativeElement, 'menu-parametres')).toBeNull();
  });

  it('S6a T6-T7 : Caisse et Impayés sont visibles avec ENCAISSER (kiné ET secrétaire), absents sans cette permission', async () => {
    const f = await monter(KINE);
    expect(q(f.nativeElement, 'menu-caisse')).toBeTruthy();
    expect(q(f.nativeElement, 'menu-impayes')).toBeTruthy();
    TestBed.resetTestingModule();
    const g = await monter(SECRETAIRE);
    expect(q(g.nativeElement, 'menu-caisse')).toBeTruthy();
    expect(q(g.nativeElement, 'menu-impayes')).toBeTruthy();
    TestBed.resetTestingModule();
    const h = await monter(LECTEUR);
    expect(q(h.nativeElement, 'menu-caisse')).toBeNull();
    expect(q(h.nativeElement, 'menu-impayes')).toBeNull();
  });

  it('E-7 : après connexion, charge les paramètres du cabinet (fuseau) et les praticiens ; tout est vidé à la déconnexion', async () => {
    const f = await monter(KINE);
    const cabinet = TestBed.inject(CabinetStore);
    http.expectOne('/api/v1/cabinet/parametres').flush({ fuseau: 'UTC', dureeSeanceDefautMinutes: 45 });
    http.expectOne('/api/v1/praticiens').flush([{ id: 'p1', nom: 'Démo', prenom: null }]);
    expect(cabinet.fuseau()).toBe('UTC');
    expect(cabinet.dureeSeanceDefautMinutes()).toBe(45);
    expect(TestBed.inject(PraticiensService).liste().length).toBe(1);
    TestBed.inject(AuthService).purger(); // session expirée (401) : le cache du cabinet ne doit pas survivre
    await f.whenStable();
    f.detectChanges();
    expect(cabinet.fuseau()).toBe('Africa/Tunis');
    expect(cabinet.charge()).toBe(false);
    expect(TestBed.inject(PraticiensService).liste()).toEqual([]);
  });

  it('E-7 : mot de passe temporaire non changé => aucun appel au cabinet', async () => {
    await monter({ ...KINE, doitChangerMotDePasse: true });
    http.expectNone('/api/v1/cabinet/parametres');
  });

  it('la secrétaire ne voit ni Utilisateurs ni Journal (S1 critère 3)', async () => {
    const f = await monter(SECRETAIRE);
    expect(q(f.nativeElement, 'menu-utilisateurs')).toBeNull();
    expect(q(f.nativeElement, 'menu-audit')).toBeNull();
    expect(q(f.nativeElement, 'deconnexion')).toBeTruthy();
    expect(q(f.nativeElement, 'menu-patients')).toBeTruthy(); // la secrétaire garde l'accès aux patients
    expect(f.nativeElement.querySelectorAll('main').length).toBe(1);
  });

  it('menu masqué tant que le mot de passe temporaire n\'est pas changé', async () => {
    const f = await monter({ ...KINE, doitChangerMotDePasse: true });
    expect(q(f.nativeElement, 'menu-utilisateurs')).toBeNull();
  });

  it('bascule de langue vers AR (dir=rtl)', async () => {
    const f = await monter(KINE, true);
    const b = q(f.nativeElement, 'langue-bascule')!;
    expect(b.getAttribute('lang')).toBe('ar');
    expect(b.getAttribute('aria-label')).toBeTruthy();
    b.click();
    expect(document.documentElement.getAttribute('dir')).toBe('rtl');
    document.documentElement.setAttribute('dir', 'ltr');
    localStorage.clear();
  });

  it('bouton AR absent quand le drapeau arabe est désactivé', async () => {
    const f = await monter(KINE, false);
    expect(q(f.nativeElement, 'langue-bascule')).toBeNull();
  });

  it('expose un repère <main>', async () => {
    const f = await monter(KINE);
    expect(f.nativeElement.querySelector('main')).toBeTruthy();
  });

  it('déconnexion : appelle logout puis /connexion', async () => {
    const f = await monter(KINE);
    const nav = vi.fn().mockResolvedValue(true);
    TestBed.inject(Router).navigate = nav as unknown as Router['navigate'];
    q(f.nativeElement, 'deconnexion')!.click();
    http.expectOne('/api/v1/auth/logout').flush(null, { status: 204, statusText: 'No Content' });
    expect(nav).toHaveBeenCalledWith(['/connexion']);
    expect(TestBed.inject(AuthService).moi()).toBeNull();
  });
});

describe('Shell + Accueil (N1 accessibilité)', () => {
  it('un seul <main> dans la page connectée', async () => {
    await TestBed.configureTestingModule({
      imports: [ShellComponent],
      providers: [...providersTest([{ path: '', component: ShellComponent, children: [{ path: '', component: AccueilComponent }] }])],
    }).compileComponents();
    const http = TestBed.inject(HttpTestingController);
    TestBed.inject(AuthService).login('a@example.test', 'b').subscribe();
    http.expectOne('/api/v1/auth/login').flush(KINE);
    const h = await RouterTestingHarness.create('/');
    h.detectChanges();
    const el = h.routeNativeElement as HTMLElement;
    expect(el.querySelector('[data-testid="accueil-titre"]')).toBeTruthy();
    expect((el.closest('body') ?? document.body).querySelectorAll('main').length).toBe(1);
  });
});
