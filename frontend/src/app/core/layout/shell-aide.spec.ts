import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { MATERIAL_ANIMATIONS } from '@angular/material/core';
import { Router } from '@angular/router';
import { vi } from 'vitest';
import { Moi } from '../api/models';
import { KINE, SECRETAIRE, chargerTraductionsFr, providersTest } from '../../testing/fixtures';
import { AuthService } from '../auth/auth.service';
import { ARABE_ACTIF } from '../i18n/langue.config';
import { ShellComponent } from './shell.component';
import { ECRAN_MOBILE } from './utilisation-mobile';

@Component({ template: '' })
class Vide {}

/** F1 / U4a.4 : l'entrée « Aide » (menu Plus ET barre haute) réaffiche la checklist des premiers pas puis ramène à l'accueil. */
describe('ShellComponent : entrée « Aide » (S-UI-4a)', () => {
  let http: HttpTestingController;
  const q = (id: string) => document.body.querySelector(`[data-testid="${id}"]`) as HTMLElement | null;
  const MASQUAGE = '/api/v1/moi/premiers-pas/masquage';

  async function monter(moi: Moi, mobile: boolean, url = '/agenda') {
    await TestBed.configureTestingModule({
      imports: [ShellComponent],
      providers: [
        ...providersTest([{ path: 'agenda', component: Vide }, { path: 'accueil', component: Vide }, { path: 'patients', component: Vide }], true),
        { provide: MATERIAL_ANIMATIONS, useValue: { animationsDisabled: true } },
        { provide: ECRAN_MOBILE, useValue: signal(mobile) },
        { provide: ARABE_ACTIF, useValue: false },
      ],
    }).compileComponents();
    chargerTraductionsFr();
    http = TestBed.inject(HttpTestingController);
    TestBed.inject(AuthService).login('a@example.test', 'b').subscribe();
    http.expectOne('/api/v1/auth/login').flush(moi);
    const f = TestBed.createComponent(ShellComponent);
    document.body.appendChild(f.nativeElement);
    await TestBed.inject(Router).navigateByUrl(url);
    await f.whenStable();
    f.detectChanges();
    return f;
  }
  const ouvrirPlus = async (f: Awaited<ReturnType<typeof monter>>) => {
    q('menu-plus')!.click();
    await vi.waitFor(() => expect(q('feuille-plus')).toBeTruthy());
    f.detectChanges();
  };
  afterEach(() => {
    document.body.innerHTML = '';
  });

  describe('barre haute à partir de 768 px', () => {
    it('« Aide » est dans la barre haute pour le kiné ET la secrétaire', async () => {
      await monter(KINE, false);
      expect(q('menu-aide')?.textContent?.trim()).toBe('Aide');
      TestBed.resetTestingModule();
      document.body.innerHTML = '';
      await monter(SECRETAIRE, false);
      expect(q('menu-aide')).toBeTruthy();
    });

    it('ailleurs que sur l’accueil : réaffiche (PUT masquee:false avec le jeton CSRF) PUIS ouvre l’accueil, sans lire elle-même la checklist', async () => {
      document.cookie = 'XSRF-TOKEN=jeton-fictif; path=/';
      const f = await monter(KINE, false);
      q('menu-aide')!.click();
      const r = http.expectOne(MASQUAGE);
      expect(r.request.method).toBe('PUT');
      expect(r.request.body).toEqual({ masquee: false });
      expect(r.request.headers.get('X-XSRF-TOKEN')).toBe('jeton-fictif');
      await new Promise((resolve) => setTimeout(resolve, 50)); // la navigation est asynchrone : on lui laisse le temps de partir si elle partait trop tôt
      expect(TestBed.inject(Router).url).toBe('/agenda'); // pas avant l'enregistrement
      r.flush({ masquee: false });
      await vi.waitFor(() => expect(TestBed.inject(Router).url).toBe('/accueil'));
      f.detectChanges();
      http.expectNone('/api/v1/moi/premiers-pas'); // la lecture appartient à l'accueil (une seule lecture)
      document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/';
    });

    it('déjà sur l’accueil : le PUT est suivi d’UNE relecture (la page ne se recharge pas d’elle-même)', async () => {
      await monter(KINE, false, '/accueil');
      q('menu-aide')!.click();
      http.expectOne(MASQUAGE).flush({ masquee: false });
      await vi.waitFor(() => http.expectOne('/api/v1/moi/premiers-pas'));
      expect(TestBed.inject(Router).url).toBe('/accueil');
    });

    it('si l’enregistrement échoue, l’utilisateur arrive quand même sur l’accueil (jamais un clic sans effet)', async () => {
      await monter(KINE, false);
      q('menu-aide')!.click();
      http.expectOne(MASQUAGE).flush({ code: 'X' }, { status: 500, statusText: 'KO' });
      await vi.waitFor(() => expect(TestBed.inject(Router).url).toBe('/accueil'));
    });

    it('mot de passe temporaire non changé : pas de menu, donc pas d’« Aide »', async () => {
      await monter({ ...KINE, doitChangerMotDePasse: true }, false);
      expect(q('menu-aide')).toBeNull();
    });
  });

  describe('mobile (barre haute fine et feuille « Plus »)', () => {
    it('la barre haute fine porte un bouton « Aide » nommé ; la feuille fermée n’a pas encore le sien', async () => {
      await monter(KINE, true);
      expect(q('barre-aide')?.getAttribute('aria-label')).toBe('Aide : revoir les premiers pas');
      expect(q('menu-aide')).toBeNull();
    });

    it('la feuille « Plus » contient « Aide » ; un clic ferme la feuille et réaffiche (PUT masquee:false) puis ouvre l’accueil', async () => {
      const f = await monter(KINE, true);
      await ouvrirPlus(f);
      expect(q('menu-aide')?.textContent?.trim()).toBe('Aide');
      q('menu-aide')!.click();
      http.expectOne(MASQUAGE).flush({ masquee: false });
      await vi.waitFor(() => expect(TestBed.inject(Router).url).toBe('/accueil'));
      await vi.waitFor(() => expect(q('feuille-plus')).toBeNull(), { timeout: 3000 });
    });

    it('le bouton de la barre haute fine fait la même chose', async () => {
      await monter(SECRETAIRE, true);
      q('barre-aide')!.click();
      expect(http.expectOne(MASQUAGE).request.body).toEqual({ masquee: false });
    });

    it('sans menu (mot de passe temporaire) : pas de bouton « Aide » dans la barre fine', async () => {
      await monter({ ...KINE, doitChangerMotDePasse: true }, true);
      expect(q('barre-aide')).toBeNull();
    });
  });
});
