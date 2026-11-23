import { TestBed } from '@angular/core/testing';
import { Route, Router, UrlTree, provideRouter } from '@angular/router';
import { runInInjectionContext, EnvironmentInjector } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { KINE, LECTEUR, SECRETAIRE, connecterEn } from './testing/fixtures';
import { routes } from './app.routes';
import { permissionGuard } from './core/auth/permission.guard';
import { FactureImprimableComponent } from './features/facture/facture-imprimable.component';

const enfants = (): Route[] => routes.find((r) => r.path === '')!.children!;
const route = (chemin: string): Route | undefined => enfants().find((r) => r.path === chemin);

describe('routes S6a : facture imprimable', () => {
  it('/factures/:id est protégée par la permission ENCAISSER (confort ; le serveur reste l\'autorité)', () => {
    const r = route('factures/:id');
    expect(r).toBeTruthy();
    expect(r!.canActivate).toContain(permissionGuard);
    expect(r!.data).toEqual({ permission: 'ENCAISSER' });
  });

  it('/factures/:id est chargée À LA DEMANDE (aucun poids ajouté au bundle initial)', async () => {
    const r = route('factures/:id')!;
    expect(r.component).toBeUndefined();
    expect(typeof r.loadComponent).toBe('function');
    const c = await (r.loadComponent as () => Promise<unknown>)();
    expect(c).toBe(FactureImprimableComponent);
  });

  it('le garde laisse passer le KINE et la secrétaire (ENCAISSER), renvoie vers l\'accueil sinon', () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    const r = route('factures/:id')!;
    const evaluer = (): boolean | UrlTree =>
      runInInjectionContext(TestBed.inject(EnvironmentInjector), () => permissionGuard({ data: r.data } as never, {} as never)) as boolean | UrlTree;
    connecterEn(KINE);
    expect(evaluer()).toBe(true);
    TestBed.inject(Router);
    connecterEn(SECRETAIRE);
    expect(evaluer()).toBe(true);
    connecterEn(LECTEUR);
    expect(evaluer()).toBeInstanceOf(UrlTree);
  });
});

describe('routes S6a T4 à T7 : reçu, détail d encaissement, caisse, impayés', () => {
  const chemins = ['recus/:id', 'encaissements/:id', 'caisse', 'impayes'];

  it.each(chemins)('/%s est protégée par ENCAISSER et chargée À LA DEMANDE (aucun poids ajouté au bundle initial)', (chemin) => {
    const r = route(chemin);
    expect(r, chemin).toBeTruthy();
    expect(r!.canActivate).toContain(permissionGuard);
    expect(r!.data).toEqual({ permission: 'ENCAISSER' });
    expect(r!.component).toBeUndefined();
    expect(typeof r!.loadComponent).toBe('function');
  });

  it.each(chemins)('/%s : le garde laisse passer le KINE et la secrétaire, renvoie vers l accueil sans ENCAISSER', (chemin) => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    const r = route(chemin)!;
    const evaluer = (): boolean | UrlTree =>
      runInInjectionContext(TestBed.inject(EnvironmentInjector), () => permissionGuard({ data: r.data } as never, {} as never)) as boolean | UrlTree;
    connecterEn(KINE);
    expect(evaluer()).toBe(true);
    connecterEn(SECRETAIRE);
    expect(evaluer()).toBe(true);
    connecterEn(LECTEUR);
    expect(evaluer()).toBeInstanceOf(UrlTree);
  });

  it('chaque chemin charge le bon composant', async () => {
    const noms = await Promise.all(chemins.map(async (c) => ((await (route(c)!.loadComponent as () => Promise<{ name: string }>)()) as { name: string }).name));
    expect(noms.map((n) => n.replace(/^_/, ''))).toEqual(['RecuImprimableComponent', 'EncaissementDetailComponent', 'CaisseJourComponent', 'ImpayesListeComponent']);
  });
});

describe('routes S6b lot 1 : mémoire de séances imprimable', () => {
  it('/pec/:id/memoire est protégée par MEMOIRE_SEANCES_LIRE (confort ; le serveur reste l’autorité), chargée à la demande', async () => {
    const r = route('pec/:id/memoire');
    expect(r).toBeTruthy();
    expect(r!.canActivate).toContain(permissionGuard);
    expect(r!.data).toEqual({ permission: 'MEMOIRE_SEANCES_LIRE' });
    expect(r!.component).toBeUndefined();
    const c = (await (r!.loadComponent as () => Promise<{ name: string }>)()) as { name: string };
    expect(c.name.replace(/^_/, '')).toBe('MemoireSeancesImprimableComponent');
  });

  it('le garde laisse passer le KINE, renvoie vers l’accueil pour la secrétaire (sans MEMOIRE_SEANCES_LIRE)', () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    const r = route('pec/:id/memoire')!;
    const evaluer = (): boolean | UrlTree =>
      runInInjectionContext(TestBed.inject(EnvironmentInjector), () => permissionGuard({ data: r.data } as never, {} as never)) as boolean | UrlTree;
    connecterEn(KINE);
    expect(evaluer()).toBe(true);
    connecterEn(SECRETAIRE);
    expect(evaluer()).toBeInstanceOf(UrlTree);
  });
});
describe('routes S6b lot 2 : facture CNAM imprimable', () => {
  it('/factures-pec/:id est protégée par FACTURE_PEC_GERER (confort ; le serveur reste l’autorité), chargée à la demande ; /factures/:id reste ENCAISSER', async () => {
    const r = route('factures-pec/:id');
    expect(r).toBeTruthy();
    expect(r!.canActivate).toContain(permissionGuard);
    expect(r!.data).toEqual({ permission: 'FACTURE_PEC_GERER' });
    expect(r!.component).toBeUndefined();
    const c = (await (r!.loadComponent as () => Promise<{ name: string }>)()) as { name: string };
    expect(c.name.replace(/^_/, '')).toBe('FacturePecImprimableComponent');
    expect(route('factures/:id')!.data).toEqual({ permission: 'ENCAISSER' });
  });

  it('le garde laisse passer le KINE, renvoie vers l’accueil pour la secrétaire (sans FACTURE_PEC_GERER : elle encaisse mais ne lit pas la facture CNAM)', () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    const r = route('factures-pec/:id')!;
    const evaluer = (): boolean | UrlTree =>
      runInInjectionContext(TestBed.inject(EnvironmentInjector), () => permissionGuard({ data: r.data } as never, {} as never)) as boolean | UrlTree;
    connecterEn(KINE);
    expect(evaluer()).toBe(true);
    connecterEn(SECRETAIRE);
    expect(evaluer()).toBeInstanceOf(UrlTree);
  });

  it('aucune route de modification ni de suppression d’une facture CNAM : un seul chemin /factures-pec/:id', () => {
    expect(routes.flatMap((x) => x.children ?? []).filter((x) => (x.path ?? '').startsWith('factures-pec')).map((x) => x.path)).toEqual(['factures-pec/:id']);
  });
});
