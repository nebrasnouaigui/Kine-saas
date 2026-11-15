import { HttpClient } from '@angular/common/http';
import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { providersTest } from '../../testing/fixtures';
import { lireCookie } from './csrf.interceptor';

describe('csrfInterceptor', () => {
  let http: HttpClient;
  let ctrl: HttpTestingController;
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: providersTest([], true) });
    http = TestBed.inject(HttpClient);
    ctrl = TestBed.inject(HttpTestingController);
    document.cookie = 'XSRF-TOKEN=jeton%20abc; path=/';
  });
  afterEach(() => {
    document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/';
    ctrl.verify();
  });

  it('ajoute X-XSRF-TOKEN sur POST, PUT, PATCH, DELETE', () => {
    const appels = [
      () => http.post('/api/v1/x', {}),
      () => http.put('/api/v1/x', {}),
      () => http.patch('/api/v1/x', {}),
      () => http.delete('/api/v1/x'),
    ];
    for (const appel of appels) {
      appel().subscribe();
      const r = ctrl.expectOne('/api/v1/x');
      expect(r.request.headers.get('X-XSRF-TOKEN')).toBe('jeton abc');
      r.flush({});
    }
  });

  it("n'ajoute rien sur GET", () => {
    http.get('/api/v1/x').subscribe();
    const r = ctrl.expectOne('/api/v1/x');
    expect(r.request.headers.has('X-XSRF-TOKEN')).toBe(false);
    r.flush({});
  });

  it("n'envoie pas le jeton à une autre origine", () => {
    http.post('https://autre.example.test/x', {}).subscribe();
    const r = ctrl.expectOne('https://autre.example.test/x');
    expect(r.request.headers.has('X-XSRF-TOKEN')).toBe(false);
    r.flush({});
  });

  it("lireCookie gère l'absence et les valeurs multiples", () => {
    expect(lireCookie('A', 'a=1; A=2; b=3')).toBe('2');
    expect(lireCookie('Z', 'a=1')).toBeNull();
  });
});
