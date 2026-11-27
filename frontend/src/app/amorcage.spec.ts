import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { vi } from 'vitest';
import { KINE, SECRETAIRE } from './testing/fixtures';
import { App } from './app';
import { appConfig } from './app.config';

/**
 * Amorçage réel (BUG-1 de S-UI-1a) : les providers de `app.config.ts` sont utilisés TELS QUELS (routeur, stratégie de titre, traducteur,
 * intercepteurs). Seul le réseau est remplacé par le faux backend HTTP. L'application doit démarrer sans dépendance circulaire (NG0200)
 * et afficher le formulaire sur /connexion. Un test qui court-circuite les providers ne voit pas ce genre de défaut.
 */
describe('amorçage de l’application (app.config.ts réel)', () => {
  it('démarre sans NG0200 et rend connexion-form sur /connexion', async () => {
    TestBed.configureTestingModule({ providers: [...appConfig.providers, provideHttpClientTesting()] });
    const ctrl = TestBed.inject(HttpTestingController);
    const erreurs: unknown[] = [];
    const espion = vi.spyOn(console, 'error').mockImplementation((...a) => void erreurs.push(a));

    // Résolution des services du démarrage : c'est ici que NG0200 était levé.
    const router = TestBed.inject(Router);
    TestBed.inject(TranslateService);
    const f = TestBed.createComponent(App);

    await router.navigateByUrl('/connexion');
    // Réseau factice : traductions, /config puis /auth/me (401 = pas de session).
    for (let i = 0; i < 20; i++) {
      await new Promise((r) => setTimeout(r, 0));
      for (const r of ctrl.match(() => true)) {
        if (r.request.url.includes('/i18n/')) r.flush({ auth: { connexion: { titre: 'Connexion' } } });
        else if (r.request.url.endsWith('/config')) r.flush({ environnement: 'DEMO', donneesFictives: true });
        else r.flush({}, { status: 401, statusText: 'U' });
      }
      f.detectChanges();
      if (f.nativeElement.querySelector('[data-testid="connexion-form"]')) break;
    }
    espion.mockRestore();
    expect(JSON.stringify(erreurs)).not.toContain('NG0200');
    await vi.waitFor(() => expect(f.nativeElement.querySelector('[data-testid="connexion-form"]')).toBeTruthy());
  });
  // S-UI-1b : le catalogue /ui (chargé à la demande, garde, composants communs, feuille d'aide) traverse lui aussi les providers RÉELS.
  it('session ouverte, environnement DEMO : /ui s’affiche avec les providers réels, sans NG0200 ni erreur console', async () => {
    TestBed.configureTestingModule({ providers: [...appConfig.providers, provideHttpClientTesting()] });
    const ctrl = TestBed.inject(HttpTestingController);
    const erreurs: unknown[] = [];
    const espion = vi.spyOn(console, 'error').mockImplementation((...a) => void erreurs.push(a));
    const router = TestBed.inject(Router);
    TestBed.inject(TranslateService);
    const f = TestBed.createComponent(App);

    const fr = { ui: { catalogue: { titre: 'Catalogue des composants' } }, titre: { ui: 'Catalogue' } };
    const repondre = () => {
      for (const r of ctrl.match(() => true)) {
        if (r.request.url.includes('/i18n/')) r.flush(fr);
        else if (r.request.url.endsWith('/config')) r.flush({ environnement: 'DEMO', donneesFictives: true });
        else if (r.request.url.endsWith('/auth/me')) r.flush(KINE);
        else r.flush([]);
      }
    };
    const navigation = router.navigateByUrl('/ui');
    for (let i = 0; i < 40; i++) {
      await new Promise((r) => setTimeout(r, 0));
      repondre();
      f.detectChanges();
      if (f.nativeElement.querySelector('[data-testid="catalogue"]')) break;
    }
    await navigation;
    espion.mockRestore();
    expect(erreurs).toEqual([]);
    expect(JSON.stringify(erreurs)).not.toContain('NG0200');
    await vi.waitFor(() => {
      repondre();
      f.detectChanges();
      expect(f.nativeElement.querySelector('[data-testid="catalogue"]')).toBeTruthy();
    });
    expect(router.url).toBe('/ui');
  });

  /**
   * S-UI-3a et S-UI-2 : les écrans touchés (page « réservée au kiné », agenda avec son magasin et le jeton ECRAN_MOBILE, liste des patients en cartes ou tableau)
   * traversent les providers RÉELS (routeur, garde de permission, traducteur, intercepteurs) : aucun NG0200, aucune erreur console.
   */
  async function ouvrirAvecProvidersReels(moi: typeof KINE, url: string, testid: string): Promise<{ erreurs: unknown[]; url: string }> {
    TestBed.configureTestingModule({ providers: [...appConfig.providers, provideHttpClientTesting()] });
    const ctrl = TestBed.inject(HttpTestingController);
    const erreurs: unknown[] = [];
    const espion = vi.spyOn(console, 'error').mockImplementation((...a) => void erreurs.push(a));
    const router = TestBed.inject(Router);
    TestBed.inject(TranslateService);
    const f = TestBed.createComponent(App);
    const repondre = () => {
      for (const r of ctrl.match(() => true)) {
        const u = r.request.url;
        if (u.includes('/i18n/')) r.flush({});
        else if (u.endsWith('/config')) r.flush({ environnement: 'DEMO', donneesFictives: true });
        else if (u.endsWith('/auth/me')) r.flush(moi);
        else if (u.endsWith('/cabinet/parametres')) r.flush({ fuseau: 'Africa/Tunis', dureeSeanceDefautMinutes: 30 });
        else if (u.includes('/patients') && !u.includes('/patients/')) r.flush({ content: [], page: 0, size: 10, totalElements: 0 });
        else if (/\/(pec|recus|encaissements)\/[0-9a-f-]{36}/.test(u)) r.flush({ status: 404, code: 'RESSOURCE_INTROUVABLE' }, { status: 404, statusText: 'Not Found' });
        else r.flush([]);
      }
    };
    const navigation = router.navigateByUrl(url);
    for (let i = 0; i < 60; i++) {
      await new Promise((r) => setTimeout(r, 0));
      repondre();
      f.detectChanges();
      if (f.nativeElement.querySelector(`[data-testid="${testid}"]`)) break;
    }
    await navigation;
    espion.mockRestore();
    await vi.waitFor(() => {
      repondre();
      f.detectChanges();
      expect(f.nativeElement.querySelector(`[data-testid="${testid}"]`), `${testid} sur ${url}`).toBeTruthy();
    });
    return { erreurs, url: router.url };
  }

  it('U3a.7 : une secrétaire qui ouvre /parametres voit la page « réservée au kiné » (providers réels, plus de redirection silencieuse)', async () => {
    const r = await ouvrirAvecProvidersReels(SECRETAIRE, '/parametres', 'acces-refuse');
    expect(r.url).toBe('/acces-refuse');
    expect(r.erreurs).toEqual([]);
  });

  it('S-UI-2 : l’agenda (magasin, cartes, jeton ECRAN_MOBILE réel) s’affiche avec les providers réels, sans NG0200 ni erreur console', async () => {
    const r = await ouvrirAvecProvidersReels(KINE, '/agenda', 'agenda-titre');
    expect(JSON.stringify(r.erreurs)).not.toContain('NG0200');
    expect(r.erreurs).toEqual([]);
  });

  it('S-UI-2 : la liste des patients s’affiche avec les providers réels, sans NG0200 ni erreur console', async () => {
    const r = await ouvrirAvecProvidersReels(SECRETAIRE, '/patients', 'patients-recherche-form');
    expect(JSON.stringify(r.erreurs)).not.toContain('NG0200');
    expect(r.erreurs).toEqual([]);
  });

  /**
   * S-UI-3b : les écrans touchés (fiche PEC avec stepper et bouton principal, détail d'encaissement, reçu avec cabinet et PEC) traversent les providers RÉELS.
   * Le serveur factice répond 404 : la fiche, le détail et le reçu s'affichent avec leur message sans NG0200 ni erreur console.
   */
  it.each([
    ['/pec/50000000-0000-4000-8000-000000000001', 'pec-introuvable'],
    ['/encaissements/60000000-0000-4000-8000-000000000001', 'detail-enc-titre'],
    ['/recus/63000000-0000-4000-8000-000000000001', 'recu-actions'],
  ])('S-UI-3b : %s s’affiche avec les providers réels, sans NG0200 ni erreur console', async (url, testid) => {
    const r = await ouvrirAvecProvidersReels(KINE, url, testid);
    expect(JSON.stringify(r.erreurs)).not.toContain('NG0200');
    expect(r.erreurs).toEqual([]);
  });
});
