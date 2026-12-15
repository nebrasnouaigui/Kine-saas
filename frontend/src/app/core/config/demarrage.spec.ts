import { HttpClient } from '@angular/common/http';
import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { KINE, providersTest } from '../../testing/fixtures';
import { AuthService } from '../auth/auth.service';
import { ConfigService } from './config.service';
import { demarrer } from './demarrage';

const effacerCookie = () => (document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/');

describe('démarrage : /config puis /auth/me, puis écritures avec CSRF', () => {
  let ctrl: HttpTestingController;
  beforeEach(() => {
    effacerCookie();
    TestBed.configureTestingModule({ providers: providersTest([], true) });
    ctrl = TestBed.inject(HttpTestingController);
  });
  afterEach(() => {
    effacerCookie();
    ctrl.verify();
  });
  const tick = () => new Promise((r) => setTimeout(r));

  it('GET /config part AVANT /auth/me (qui attend la réponse de /config)', async () => {
    const fin = demarrer(TestBed.inject(ConfigService), TestBed.inject(AuthService));
    ctrl.expectNone('/api/v1/auth/me');
    ctrl.expectOne('/api/v1/config').flush({ environnement: 'DEMO', donneesFictives: true });
    await tick();
    ctrl.expectOne('/api/v1/auth/me').flush(KINE);
    await fin;
    expect(TestBed.inject(AuthService).moi()).not.toBeNull();
  });

  it("une écriture est précédée d'un cookie CSRF déjà posé par /config puis /auth/me (X-XSRF-TOKEN envoyé)", async () => {
    const fin = demarrer(TestBed.inject(ConfigService), TestBed.inject(AuthService));
    // Le serveur pose le cookie sur la réponse de /config (simulé).
    ctrl.expectOne('/api/v1/config').flush({ environnement: 'DEMO', donneesFictives: true });
    document.cookie = 'XSRF-TOKEN=jeton-config; path=/';
    await tick();
    ctrl.expectOne('/api/v1/auth/me').flush({ status: 401, code: 'NON_AUTHENTIFIE' }, { status: 401, statusText: 'U' });
    await fin;

    TestBed.inject(HttpClient).post('/api/v1/utilisateurs', {}).subscribe();
    const r = ctrl.expectOne('/api/v1/utilisateurs');
    expect(r.request.headers.get('X-XSRF-TOKEN')).toBe('jeton-config');
    r.flush({});
  });

  it('ne bloque pas le démarrage si /auth/me échoue (500)', async () => {
    const fin = demarrer(TestBed.inject(ConfigService), TestBed.inject(AuthService));
    ctrl.expectOne('/api/v1/config').flush('', { status: 500, statusText: 'E' });
    await tick();
    ctrl.expectOne('/api/v1/auth/me').flush('', { status: 500, statusText: 'E' });
    await expect(fin).resolves.toBeUndefined();
  });
});
