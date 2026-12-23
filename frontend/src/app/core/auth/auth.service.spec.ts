import { TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { KINE, providersTest } from '../../testing/fixtures';
import { AuthService } from './auth.service';

describe('AuthService', () => {
  let auth: AuthService;
  let http: HttpTestingController;
  beforeEach(() => {
    // Isolation : d'autres specs du même environnement (i18n, agenda) écrivent dans le stockage ; on part d'un stockage vide.
    localStorage.clear();
    sessionStorage.clear();
    TestBed.configureTestingModule({ providers: providersTest() });
    auth = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  it('login met à jour le signal moi et poste les identifiants', () => {
    auth.login('kine@example.test', 'secret').subscribe();
    const r = http.expectOne('/api/v1/auth/login');
    expect(r.request.method).toBe('POST');
    expect(r.request.body).toEqual({ email: 'kine@example.test', motDePasse: 'secret' });
    r.flush(KINE);
    expect(auth.moi()).toEqual(KINE);
    expect(auth.connecte()).toBe(true);
    expect(auth.a('AUDIT_LIRE')).toBe(true);
    expect(auth.a('AUTRE')).toBe(false);
  });

  it("login en 401 laisse moi vide et propage l'erreur", () => {
    let status = 0;
    auth.login('x@example.test', 'mauvais').subscribe({ error: (e) => (status = e.status) });
    http.expectOne('/api/v1/auth/login').flush({ status: 401, code: 'X' }, { status: 401, statusText: 'Unauthorized' });
    expect(status).toBe(401);
    expect(auth.moi()).toBeNull();
  });

  it('logout vide le signal', () => {
    auth.login('a@example.test', 'b').subscribe();
    http.expectOne('/api/v1/auth/login').flush(KINE);
    auth.logout().subscribe();
    const r = http.expectOne('/api/v1/auth/logout');
    expect(r.request.method).toBe('POST');
    r.flush(null, { status: 204, statusText: 'No Content' });
    expect(auth.moi()).toBeNull();
  });

  it('logout vide le signal même si le serveur échoue', () => {
    auth.login('a@example.test', 'b').subscribe();
    http.expectOne('/api/v1/auth/login').flush(KINE);
    auth.logout().subscribe({ error: () => undefined });
    http.expectOne('/api/v1/auth/logout').flush('', { status: 500, statusText: 'KO' });
    expect(auth.moi()).toBeNull();
  });

  it('chargerMoi renseigne le signal, et renvoie null sur 401', () => {
    auth.chargerMoi().subscribe();
    http.expectOne('/api/v1/auth/me').flush(KINE);
    expect(auth.moi()).toEqual(KINE);
    let res: unknown = 'init';
    auth.chargerMoi().subscribe((m) => (res = m));
    http.expectOne('/api/v1/auth/me').flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(res).toBeNull();
    expect(auth.moi()).toBeNull();
  });

  it('changerMotDePasse appelle PUT et lève doitChangerMotDePasse', () => {
    auth.login('a@example.test', 'b').subscribe();
    http.expectOne('/api/v1/auth/login').flush({ ...KINE, doitChangerMotDePasse: true });
    auth.changerMotDePasse({ ancien: 'a', nouveau: 'nouveau-mdp-12345' }).subscribe();
    const r = http.expectOne('/api/v1/auth/mot-de-passe');
    expect(r.request.method).toBe('PUT');
    r.flush(null, { status: 204, statusText: 'No Content' });
    expect(auth.moi()?.doitChangerMotDePasse).toBe(false);
  });

  it('ne stocke aucun jeton dans localStorage/sessionStorage', () => {
    auth.login('a@example.test', 'b').subscribe();
    http.expectOne('/api/v1/auth/login').flush(KINE);
    expect(localStorage.length).toBe(0);
    expect(sessionStorage.length).toBe(0);
  });
});
