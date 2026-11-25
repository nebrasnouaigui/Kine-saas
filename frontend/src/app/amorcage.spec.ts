import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { vi } from 'vitest';
import { KINE } from './testing/fixtures';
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
});
