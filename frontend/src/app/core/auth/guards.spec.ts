import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { Router } from '@angular/router';
import { KINE, SECRETAIRE, providersTest } from '../../testing/fixtures';
import { authGuard } from './auth.guard';
import { accueilParDefautGuard, permissionGuard } from './permission.guard';

@Component({ template: '' })
class Vide {}

// Même structure que app.routes.ts : authGuard sur le parent, permissionGuard sur l'enfant
// (les guards d'une même route s'exécutent en parallèle, pas ceux d'un parent et de son enfant).
const routes = [
  { path: 'connexion', component: Vide },
  {
    path: '',
    canActivate: [authGuard],
    children: [
      { path: 'changer-mot-de-passe', component: Vide },
      { path: 'prive', component: Vide },
      { path: 'audit', component: Vide, canActivate: [permissionGuard], data: { permission: 'AUDIT_LIRE' } },
      { path: 'agenda', component: Vide, canActivate: [permissionGuard], data: { permission: 'AGENDA_LIRE' } },
      { path: 'parametres', component: Vide, canActivate: [permissionGuard], data: { permission: 'CABINET_PARAMETRER' } },
      { path: '', pathMatch: 'full' as const, component: Vide, canActivate: [accueilParDefautGuard] },
    ],
  },
];

describe('guards', () => {
  let router: Router;
  let http: HttpTestingController;
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: providersTest(routes) });
    router = TestBed.inject(Router);
    http = TestBed.inject(HttpTestingController);
  });

  async function aller(url: string, me: object | null, statut = 200): Promise<string> {
    const p = router.navigateByUrl(url);
    await new Promise((r) => setTimeout(r, 0));
    for (const r of http.match('/api/v1/auth/me')) {
      if (me) r.flush(me);
      else r.flush({}, { status: statut, statusText: 'x' });
    }
    await p;
    return router.url;
  }

  it('sans session : redirige vers /connexion', async () => {
    expect(await aller('/prive', null, 401)).toBe('/connexion');
  });

  it('avec session : laisse passer', async () => {
    expect(await aller('/prive', KINE)).toBe('/prive');
  });

  it('mot de passe temporaire : force /changer-mot-de-passe', async () => {
    expect(await aller('/prive', { ...KINE, doitChangerMotDePasse: true })).toBe('/changer-mot-de-passe');
  });

  it('permissionGuard : kiné accède à /audit', async () => {
    expect(await aller('/audit', KINE)).toBe('/audit');
  });

  it("permissionGuard : secrétaire refusée, redirigée vers l'accueil (qui mène à l'agenda depuis S3)", async () => {
    expect(await aller('/audit', SECRETAIRE)).toBe('/agenda');
  });

  it("permissionGuard : sans AGENDA_LIRE, le refus reste sur l'accueil", async () => {
    expect(await aller('/audit', { ...SECRETAIRE, permissions: ['PATIENT_LIRE'] })).toBe('/');
  });

  it("S3 : après connexion, la page d’arrivée est /agenda pour qui a AGENDA_LIRE", async () => {
    expect(await aller('/', KINE)).toBe('/agenda');
  });

  it("S3 : la secrétaire arrive aussi sur l’agenda", async () => {
    expect(await aller('/', SECRETAIRE)).toBe('/agenda');
  });

  it("S3 : sans AGENDA_LIRE, l’accueil reste la page d’arrivée et /agenda est refusé", async () => {
    const sansAgenda = { ...SECRETAIRE, permissions: ['PATIENT_LIRE'] };
    expect(await aller('/agenda', sansAgenda)).toBe('/');
  });

  it('S3 : /parametres exige CABINET_PARAMETRER : le kiné y accède', async () => {
    expect(await aller('/parametres', KINE)).toBe('/parametres');
  });

  it('S3 : /parametres est refusé à la secrétaire', async () => {
    expect(await aller('/parametres', SECRETAIRE)).toBe('/agenda');
  });
});
