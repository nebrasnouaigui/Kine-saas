import { TestBed } from '@angular/core/testing';
import { Route, Router, UrlTree, provideRouter } from '@angular/router';
import { runInInjectionContext, EnvironmentInjector } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { KINE, LECTEUR, SECRETAIRE, connecterEn } from './testing/fixtures';
import { routes } from './app.routes';
import { permissionGuard } from './core/auth/permission.guard';
import { ENCAISSEMENT_ROUTES } from './features/encaissement/encaissement.routes';
import { FactureImprimableComponent } from './features/facture/facture-imprimable.component';

const enfants = (): Route[] => routes.find((r) => r.path === '')!.children!;
const routeShell = (chemin: string): Route | undefined => enfants().find((r) => r.path === chemin);

describe('routes S6a : facture imprimable', () => {
  it('/factures/:id est protégée par la permission ENCAISSER (confort ; le serveur reste l\'autorité)', () => {
    const r = routeShell('factures/:id');
    expect(r).toBeTruthy();
    expect(r!.canActivate).toContain(permissionGuard);
    expect(r!.data).toEqual({ permission: 'ENCAISSER' });
  });

  it('/factures/:id est chargée À LA DEMANDE (aucun poids ajouté au bundle initial)', async () => {
    const r = routeShell('factures/:id')!;
    expect(r.component).toBeUndefined();
    expect(typeof r.loadComponent).toBe('function');
    const c = await (r.loadComponent as () => Promise<unknown>)();
    expect(c).toBe(FactureImprimableComponent);
  });

  it('le garde laisse passer le KINE et la secrétaire (ENCAISSER), renvoie vers l\'accueil sinon', () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    const r = routeShell('factures/:id')!;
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

// S7a (D-153 : bundle à marge nulle) : ces quatre routes sont REGROUPÉES dans `encaissement.routes.ts`, chargé à la demande (une entrée au lieu de quatre dans app.routes.ts) ; URLs et gardes inchangées.
const route = (chemin: string): Route | undefined => ENCAISSEMENT_ROUTES.find((r) => r.path === chemin);

describe('routes S7a : regroupement paresseux des routes d encaissement (compensation du bundle)', () => {
  it('app.routes.ts n a plus les quatre entrées : une seule entrée sans chemin, chargée à la demande, réservée à ENCAISSER pour le préchargement', () => {
    for (const c of ['recus/:id', 'encaissements/:id', 'caisse', 'impayes']) expect(enfants().find((r) => r.path === c), c).toBeUndefined();
    const groupe = enfants().find((r) => r.path === '' && typeof r.loadChildren === 'function' && !r.pathMatch)!;
    expect(groupe).toBeTruthy();
    expect(groupe.data).toEqual({ permission: 'ENCAISSER' });
  });

  it('le groupe est la DERNIÈRE route de la coquille (sinon son chargement serait déclenché par les autres URLs) et charge exactement les quatre routes', async () => {
    const e = enfants();
    expect(e[e.length - 1].loadChildren).toBeDefined();
    const charge = await (e[e.length - 1].loadChildren as () => Promise<Route[]>)();
    expect(charge.map((r) => r.path)).toEqual(['recus/:id', 'encaissements/:id', 'caisse', 'impayes']);
  });
});

describe('routes S6a T4 à T7 : reçu, détail d encaissement, caisse, impayés', () => {
  const chemins = ['recus/:id', 'encaissements/:id', 'caisse', 'impayes'];

  it('la garde ENCAISSER est posée sur l entrée de groupe (une fois pour les quatre routes ; confort, le serveur reste l autorité)', () => {
    const groupe = enfants().find((r) => r.path === '' && typeof r.loadChildren === 'function')!;
    expect(groupe.canActivate).toEqual([permissionGuard]);
    expect(groupe.data).toEqual({ permission: 'ENCAISSER' });
    for (const c of chemins) expect(route(c)?.canActivate, c).toBeUndefined(); // jamais une seconde garde ni un import de garde dans le chunk (poids initial)
  });

  it.each(chemins)('/%s existe et est chargée À LA DEMANDE (aucun poids ajouté au bundle initial)', (chemin) => {
    const r = route(chemin);
    expect(r, chemin).toBeTruthy();
    // caisse : composant importé statiquement dans le chunk de groupe (un point d'entrée paresseux sans ngx-translate fait éclater le chunk commun initial)
    expect(Boolean(r!.component) || typeof r!.loadComponent === 'function', chemin).toBe(true);
  });

  it.each(chemins)('/%s : le garde laisse passer le KINE et la secrétaire, renvoie vers l accueil sans ENCAISSER', (chemin) => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    expect(route(chemin)).toBeTruthy();
    const groupe = enfants().find((r) => r.path === '' && typeof r.loadChildren === 'function')!;
    const evaluer = (): boolean | UrlTree =>
      runInInjectionContext(TestBed.inject(EnvironmentInjector), () => permissionGuard({ data: groupe.data } as never, {} as never)) as boolean | UrlTree;
    connecterEn(KINE);
    expect(evaluer()).toBe(true);
    connecterEn(SECRETAIRE);
    expect(evaluer()).toBe(true);
    connecterEn(LECTEUR);
    expect(evaluer()).toBeInstanceOf(UrlTree);
  });

  it('chaque chemin charge le bon composant', async () => {
    const noms = await Promise.all(
      chemins.map(async (c) => {
        const r = route(c)!;
        const composant = (r.component ?? (await (r.loadComponent as () => Promise<unknown>)())) as { name: string };
        return composant.name.replace(/^_/, '');
      }),
    );
    expect(noms).toEqual(['RecuImprimableComponent', 'EncaissementDetailComponent', 'CaisseJourComponent', 'ImpayesListeComponent']);
  });
});

describe('routes S6b lot 1 : mémoire de séances imprimable', () => {
  it('/pec/:id/memoire est protégée par MEMOIRE_SEANCES_LIRE (confort ; le serveur reste l’autorité), chargée à la demande', async () => {
    const r = routeShell('pec/:id/memoire');
    expect(r).toBeTruthy();
    expect(r!.canActivate).toContain(permissionGuard);
    expect(r!.data).toEqual({ permission: 'MEMOIRE_SEANCES_LIRE' });
    expect(r!.component).toBeUndefined();
    const c = (await (r!.loadComponent as () => Promise<{ name: string }>)()) as { name: string };
    expect(c.name.replace(/^_/, '')).toBe('MemoireSeancesImprimableComponent');
  });

  it('le garde laisse passer le KINE, renvoie vers l’accueil pour la secrétaire (sans MEMOIRE_SEANCES_LIRE)', () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    const r = routeShell('pec/:id/memoire')!;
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
    const r = routeShell('factures-pec/:id');
    expect(r).toBeTruthy();
    expect(r!.canActivate).toContain(permissionGuard);
    expect(r!.data).toEqual({ permission: 'FACTURE_PEC_GERER' });
    expect(r!.component).toBeUndefined();
    const c = (await (r!.loadComponent as () => Promise<{ name: string }>)()) as { name: string };
    expect(c.name.replace(/^_/, '')).toBe('FacturePecImprimableComponent');
    expect(routeShell('factures/:id')!.data).toEqual({ permission: 'ENCAISSER' });
  });

  it('le garde laisse passer le KINE, renvoie vers l’accueil pour la secrétaire (sans FACTURE_PEC_GERER : elle encaisse mais ne lit pas la facture CNAM)', () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    const r = routeShell('factures-pec/:id')!;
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
