import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { EnvironmentInjector, runInInjectionContext } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Route, Router, UrlTree, provideRouter } from '@angular/router';
import { routes } from './app.routes';
import { permissionGuard } from './core/auth/permission.guard';
import { DECLARATION_ROUTES, gardeDocumentDeclaration } from './features/declaration/declaration.routes';
import { readFileSync } from 'node:fs';
import { ENCAISSEMENT_ROUTES } from './features/encaissement/encaissement.routes';
import { KINE, LECTEUR, SECRETAIRE, connecterEn } from './testing/fixtures';

const enfants = (): Route[] => routes.find((r) => r.path === '' && r.children)!.children!;
const declarations = (): Route => enfants().find((r) => r.path === 'declarations')!;

describe('routes S7a : déclaration CNAM (une seule entrée paresseuse dans app.routes.ts)', () => {
  it('UNE entrée `declarations`, chargée à la demande (aucun composant dans le bundle initial), jamais préchargée', () => {
    expect(enfants().filter((r) => r.path === 'declarations')).toHaveLength(1);
    expect(declarations().component).toBeUndefined();
    expect(declarations().loadComponent).toBeUndefined();
    expect(typeof declarations().loadChildren).toBe('function');
    expect(declarations().data).toEqual({ permission: 'DECLARATION_GERER', preload: false });
    expect(declarations().canActivate).toEqual([permissionGuard]); // toContain sur undefined passerait en silence
  });

  it('le chunk charge les six écrans, « a-declarer » AVANT « :id » (« a-declarer » n’est pas un identifiant)', async () => {
    const charge = (await (declarations().loadChildren as () => Promise<Route[]>)()) as Route[];
    expect(charge).toBe(DECLARATION_ROUTES);
    expect(charge.map((r) => r.path)).toEqual(['', 'a-declarer', ':id', ':id/imprimer', ':id/factures-imprimables', ':id/memoires-imprimables']);
    const lot = (p: string) => charge.find((r) => r.path === p)!;
    expect(lot(':id/factures-imprimables').canActivate).toEqual([gardeDocumentDeclaration]);
    expect(lot(':id/factures-imprimables').data).toEqual({ permission: 'FACTURE_PEC_GERER' });
    expect(lot(':id/memoires-imprimables').canActivate).toEqual([gardeDocumentDeclaration]);
    expect(lot(':id/memoires-imprimables').data).toEqual({ permission: 'MEMOIRE_SEANCES_LIRE' });
    expect(charge.map((r) => r.title)).toEqual(['titre.declarations', 'titre.aDeclarer', 'titre.declaration', 'titre.declarationImprimer', 'titre.facturesDeclaration', 'titre.memoiresDeclaration']);
  });

  it('le garde laisse passer le kiné (DECLARATION_GERER) et renvoie la secrétaire et le lecteur vers la page « accès réservé » (le serveur reste l’autorité)', () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    const evaluer = (): boolean | UrlTree =>
      runInInjectionContext(TestBed.inject(EnvironmentInjector), () => permissionGuard({ data: declarations().data } as never, {} as never)) as boolean | UrlTree;
    TestBed.inject(Router);
    connecterEn(KINE);
    expect(evaluer()).toBe(true);
    connecterEn(SECRETAIRE);
    expect(evaluer()).toBeInstanceOf(UrlTree);
    connecterEn(LECTEUR);
    expect(evaluer()).toBeInstanceOf(UrlTree);
  });

  it('garde des lots d’impression : la permission du document (FACTURE_PEC_GERER, MEMOIRE_SEANCES_LIRE) ; le kiné passe, la secrétaire est renvoyée vers « accès réservé »', () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    TestBed.inject(Router);
    const evaluer = (permission: string): boolean | UrlTree =>
      runInInjectionContext(TestBed.inject(EnvironmentInjector), () => gardeDocumentDeclaration({ data: { permission } } as never, {} as never)) as boolean | UrlTree;
    connecterEn(KINE);
    expect(evaluer('FACTURE_PEC_GERER')).toBe(true);
    expect(evaluer('MEMOIRE_SEANCES_LIRE')).toBe(true);
    connecterEn(SECRETAIRE);
    expect(evaluer('FACTURE_PEC_GERER')).toBeInstanceOf(UrlTree);
  });

  it('le regroupement des routes d’encaissement est la dernière route de la coquille', () => {
    expect(enfants()[enfants().length - 1].path).toBe('');
  });

  it('les titres des routes des deux chunks paresseux existent en fr ET en ar (parité ADR-010)', () => {
    for (const l of ['fr', 'ar']) {
      const j = JSON.parse(readFileSync(`public/i18n/${l}.json`, 'utf8')) as { titre: Record<string, string> };
      for (const r of [...DECLARATION_ROUTES, ...ENCAISSEMENT_ROUTES]) expect(j.titre[(r.title as string).slice('titre.'.length)], `${l} ${r.title}`).toBeTruthy();
    }
  });
});
