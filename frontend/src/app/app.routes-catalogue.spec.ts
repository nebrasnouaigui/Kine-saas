import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { Route, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { routes } from './app.routes';
import { ConfigService } from './core/config/config.service';
import { ECRAN_MOBILE } from './core/layout/utilisation-mobile';
import { PLANIFIER_IDLE, PrechargementParPermission } from './core/routing/precharge-par-permission';
import { CatalogueComponent } from './features/ui/catalogue.component';
import { catalogueGuard } from './features/ui/catalogue.guard';
import { UI_ROUTES } from './features/ui/ui.routes';
import { KINE, connecterEn, providersTest } from './testing/fixtures';

const route = (): Route => routes.find((r) => r.path === '')!.children!.find((r) => r.path === 'ui')!;

describe('route /ui : catalogue des composants (U1b.8, T9)', () => {
  it('existe sous le shell, chargée à la demande (routes, garde et composant dans UN chunk paresseux), titrée, sans permission, jamais préchargée', async () => {
    const r = route();
    expect(r).toBeTruthy();
    expect(r.component).toBeUndefined();
    expect(r.loadComponent).toBeUndefined();
    expect(r.canActivate).toBeUndefined();
    expect(r.title).toBe('titre.ui');
    expect(r.data).toEqual({ preload: false });
    const enfants = await (r.loadChildren as () => Promise<Route[]>)();
    expect(enfants).toBe(UI_ROUTES);
    expect(enfants.length).toBe(1);
    expect(enfants[0].path).toBe('');
    expect(enfants[0].canActivate).toEqual([catalogueGuard]);
    expect(enfants[0].component).toBe(CatalogueComponent);
  });

  it('n’est jamais préchargée : en production elle ne doit coûter aucun octet de téléchargement', async () => {
    TestBed.configureTestingModule({ providers: [...providersTest(), PrechargementParPermission, { provide: PLANIFIER_IDLE, useValue: (t: () => void) => t() }] });
    connecterEn(KINE);
    const load = vi.fn(() => of('ok'));
    TestBed.inject(PrechargementParPermission).preload(route(), load).subscribe();
    await new Promise((fin) => setTimeout(fin));
    expect(load).not.toHaveBeenCalled();
  });

  describe('navigation réelle (routes de l’application, shell et catalogue chargés paresseusement)', () => {
    @Component({ template: '' })
    class Vide {}
    async function naviguer(environnement: 'DEV' | 'DEMO' | 'PROD' | 'ECHEC') {
      TestBed.configureTestingModule({
        providers: [...providersTest(routes), { provide: ECRAN_MOBILE, useValue: signal(false) }],
      });
      TestBed.inject(ConfigService).charger().subscribe();
      const r = TestBed.inject(HttpTestingController).expectOne('/api/v1/config');
      if (environnement === 'ECHEC') r.flush('', { status: 500, statusText: 'E' });
      else r.flush({ environnement, donneesFictives: environnement !== 'PROD' });
      connecterEn(KINE);
      const h = await RouterTestingHarness.create();
      await h.navigateByUrl('/ui');
      return { h, url: () => TestBed.inject(Router).url };
    }
    void Vide;

    it.each(['DEV', 'DEMO'] as const)('%s : /ui affiche le catalogue', async (env) => {
      const { h, url } = await naviguer(env);
      await vi.waitFor(() => expect(h.routeNativeElement?.querySelector('[data-testid="catalogue"]')).toBeTruthy());
      expect(url()).toBe('/ui');
    });

    it('/config en échec : /ui est refusée (le repli n’ouvre jamais le catalogue)', async () => {
      const { url } = await naviguer('ECHEC');
      expect(url()).not.toBe('/ui');
      expect(document.body.querySelector('[data-testid="catalogue"]')).toBeNull();
    });

    it('PROD : /ui est refusée comme une route inconnue (retour à la racine), le catalogue n’est jamais affiché', async () => {
      const { h, url } = await naviguer('PROD');
      expect(url()).not.toBe('/ui');
      expect(document.body.querySelector('[data-testid="catalogue"]')).toBeNull();
      expect(h.routeNativeElement?.querySelector('[data-testid="catalogue"]') ?? null).toBeNull();
    });
  });
});
