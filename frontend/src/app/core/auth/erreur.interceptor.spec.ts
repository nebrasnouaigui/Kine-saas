import { HttpClient } from '@angular/common/http';
import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { vi } from 'vitest';
import { KINE, providersTest } from '../../testing/fixtures';
import { AuthService } from './auth.service';

describe('erreurInterceptor', () => {
  let http: HttpClient;
  let ctrl: HttpTestingController;
  let auth: AuthService;
  let nav: ReturnType<typeof vi.fn>;
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: providersTest([], true) });
    http = TestBed.inject(HttpClient);
    ctrl = TestBed.inject(HttpTestingController);
    auth = TestBed.inject(AuthService);
    nav = vi.fn().mockResolvedValue(true);
    TestBed.inject(Router).navigate = nav as unknown as Router['navigate'];
    auth.login('a@example.test', 'b').subscribe();
    ctrl.expectOne('/api/v1/auth/login').flush(KINE);
  });

  it('401 sur une API protégée : purge et redirection vers /connexion', () => {
    http.get('/api/v1/utilisateurs').subscribe({ error: () => undefined });
    ctrl.expectOne('/api/v1/utilisateurs').flush({ status: 401, code: 'X' }, { status: 401, statusText: 'U' });
    expect(auth.moi()).toBeNull();
    expect(nav).toHaveBeenCalledWith(['/connexion']);
  });

  it("401 sur /auth/login : pas de redirection (géré par l'écran)", () => {
    http.post('/api/v1/auth/login', {}).subscribe({ error: () => undefined });
    ctrl.expectOne('/api/v1/auth/login').flush({}, { status: 401, statusText: 'U' });
    expect(nav).not.toHaveBeenCalled();
  });

  it('403 MOT_DE_PASSE_A_CHANGER : redirige vers /changer-mot-de-passe', () => {
    http.get('/api/v1/audit-logs').subscribe({ error: () => undefined });
    ctrl.expectOne('/api/v1/audit-logs').flush({ status: 403, code: 'MOT_DE_PASSE_A_CHANGER' }, { status: 403, statusText: 'F' });
    expect(nav).toHaveBeenCalledWith(['/changer-mot-de-passe']);
    expect(auth.moi()?.doitChangerMotDePasse).toBe(true);
  });

  it("403 CSRF_INVALIDE : recharge l'état de session (GET /auth/me)", () => {
    http.post('/api/v1/utilisateurs', {}).subscribe({ error: () => undefined });
    ctrl.expectOne('/api/v1/utilisateurs').flush({ status: 403, code: 'CSRF_INVALIDE' }, { status: 403, statusText: 'F' });
    ctrl.expectOne('/api/v1/auth/me').flush(KINE);
    expect(auth.moi()).not.toBeNull();
    expect(nav).not.toHaveBeenCalled();
  });

  it('403 CSRF_INVALIDE puis session perdue (401) : retour à /connexion', () => {
    http.post('/api/v1/utilisateurs', {}).subscribe({ error: () => undefined });
    ctrl.expectOne('/api/v1/utilisateurs').flush({ status: 403, code: 'CSRF_INVALIDE' }, { status: 403, statusText: 'F' });
    ctrl.expectOne('/api/v1/auth/me').flush({ status: 401, code: 'NON_AUTHENTIFIE' }, { status: 401, statusText: 'U' });
    expect(auth.moi()).toBeNull();
    expect(nav).toHaveBeenCalledWith(['/connexion']);
  });

  it('403 ACCES_REFUSE : aucune redirection', () => {
    http.get('/api/v1/audit-logs').subscribe({ error: () => undefined });
    ctrl.expectOne('/api/v1/audit-logs').flush({ status: 403, code: 'ACCES_REFUSE' }, { status: 403, statusText: 'F' });
    expect(nav).not.toHaveBeenCalled();
  });

  it('403 : pas de purge ni de redirection', () => {
    http.get('/api/v1/audit-logs').subscribe({ error: () => undefined });
    ctrl.expectOne('/api/v1/audit-logs').flush({}, { status: 403, statusText: 'F' });
    expect(auth.moi()).not.toBeNull();
    expect(nav).not.toHaveBeenCalled();
  });
});
