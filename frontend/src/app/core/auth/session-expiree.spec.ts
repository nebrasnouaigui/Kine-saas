import { HttpClient } from '@angular/common/http';
import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { vi } from 'vitest';
import { KINE, providersTest } from '../../testing/fixtures';
import { AuthService } from './auth.service';

/** U1a.6 (cas « session expirée ») : l'intercepteur signale l'expiration ; l'écran de connexion l'explique ; la redirection reste `['/connexion']` (tests existants inchangés). */
describe('session expirée (drapeau en mémoire)', () => {
  let http: HttpClient;
  let ctrl: HttpTestingController;
  let auth: AuthService;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: providersTest([], true) });
    http = TestBed.inject(HttpClient);
    ctrl = TestBed.inject(HttpTestingController);
    auth = TestBed.inject(AuthService);
    TestBed.inject(Router).navigate = vi.fn().mockResolvedValue(true) as unknown as Router['navigate'];
    auth.login('a@example.test', 'b').subscribe();
    ctrl.expectOne('/api/v1/auth/login').flush(KINE);
  });

  it('faux au départ', () => {
    expect(auth.sessionExpiree()).toBe(false);
  });

  it('un 401 sur une API protégée lève le drapeau', () => {
    http.get('/api/v1/utilisateurs').subscribe({ error: () => undefined });
    ctrl.expectOne('/api/v1/utilisateurs').flush({}, { status: 401, statusText: 'U' });
    expect(auth.sessionExpiree()).toBe(true);
  });

  it('un 401 de /auth/login (mauvais mot de passe) ne le lève pas : ce n’est pas une expiration', () => {
    auth.login('a@example.test', 'faux').subscribe({ error: () => undefined });
    ctrl.expectOne('/api/v1/auth/login').flush({}, { status: 401, statusText: 'U' });
    expect(auth.sessionExpiree()).toBe(false);
  });

  it('une nouvelle connexion réussie le baisse', () => {
    auth.signalerSessionExpiree();
    auth.login('a@example.test', 'b').subscribe();
    ctrl.expectOne('/api/v1/auth/login').flush(KINE);
    expect(auth.sessionExpiree()).toBe(false);
  });
});
