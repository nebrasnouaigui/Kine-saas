import { EnvironmentInjector, runInInjectionContext } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { UrlTree } from '@angular/router';
import { ConfigService } from '../../core/config/config.service';
import { providersTest } from '../../testing/fixtures';
import { catalogueGuard } from './catalogue.guard';

/** U1b.8 : la route `/ui` n'existe pas en production (drapeau d'environnement du serveur, pas `donneesFictives`). */
describe('catalogueGuard (U1b.8, T9)', () => {
  let ctrl: HttpTestingController;
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: providersTest() });
    ctrl = TestBed.inject(HttpTestingController);
  });

  const charger = (environnement: string, donneesFictives: boolean) => {
    TestBed.inject(ConfigService).charger().subscribe();
    ctrl.expectOne('/api/v1/config').flush({ environnement, donneesFictives });
  };
  const evaluer = () => runInInjectionContext(TestBed.inject(EnvironmentInjector), () => catalogueGuard());

  it.each(['DEV', 'DEMO'])('accepte en %s', (env) => {
    charger(env, true);
    expect(evaluer()).toBe(true);
  });

  it('refuse en production : redirection comme une route inconnue (vers la racine)', () => {
    charger('PROD', false);
    const r = evaluer();
    expect(r).toBeInstanceOf(UrlTree);
    expect(String(r)).toBe('/');
  });

  it('refuse même si donneesFictives est vrai en production (ce drapeau ne décide pas)', () => {
    charger('PROD', true);
    expect(evaluer()).toBeInstanceOf(UrlTree);
  });

  it('refuse tant que la configuration n’est pas chargée (jamais ouvert par défaut)', () => {
    expect(evaluer()).toBeInstanceOf(UrlTree);
  });

  it('refuse un environnement inconnu', () => {
    charger('STAGING', true);
    expect(evaluer()).toBeInstanceOf(UrlTree);
  });

  it('/config en échec (repli) : refusé, redirection vers la racine', () => {
    TestBed.inject(ConfigService).charger().subscribe();
    ctrl.expectOne('/api/v1/config').flush('', { status: 500, statusText: 'E' });
    const r = evaluer();
    expect(r).toBeInstanceOf(UrlTree);
    expect(String(r)).toBe('/');
  });
});
