import { HttpErrorResponse } from '@angular/common/http';
import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { providersTest } from '../../testing/fixtures';
import { problemeDe } from './erreur.util';
import { JoursFeriesService } from './jours-feries.service';

describe('JoursFeriesService (contrat openapi v0.7.0, tag cabinet)', () => {
  let service: JoursFeriesService;
  let http: HttpTestingController;
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: providersTest() });
    service = TestBed.inject(JoursFeriesService);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  it('lister : GET /cabinet/jours-feries?from&to', () => {
    let res: unknown;
    service.lister('2026-12-01', '2026-12-31').subscribe((l) => (res = l));
    const r = http.expectOne((x) => x.url === '/api/v1/cabinet/jours-feries');
    expect(r.request.method).toBe('GET');
    expect(r.request.params.get('from')).toBe('2026-12-01');
    expect(r.request.params.get('to')).toBe('2026-12-31');
    r.flush([{ id: 'a', jour: '2026-12-09', libelle: 'Férié de test' }]);
    expect(res).toEqual([{ id: 'a', jour: '2026-12-09', libelle: 'Férié de test' }]);
  });

  it('creer : POST /cabinet/jours-feries avec le corps tel quel', () => {
    service.creer({ jour: '2026-12-16', libelle: 'Test' }).subscribe();
    const r = http.expectOne('/api/v1/cabinet/jours-feries');
    expect(r.request.method).toBe('POST');
    expect(r.request.body).toEqual({ jour: '2026-12-16', libelle: 'Test' });
    r.flush({ id: 'b', jour: '2026-12-16', libelle: 'Test' }, { status: 201, statusText: 'Created' });
  });

  it('supprimer : DELETE /cabinet/jours-feries/{id}', () => {
    service.supprimer('abc').subscribe();
    const r = http.expectOne('/api/v1/cabinet/jours-feries/abc');
    expect(r.request.method).toBe('DELETE');
    r.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('409 JOUR_FERIE_DEJA_EXISTANT et 400 par champ sont relayés tels quels (problem+json)', () => {
    const erreurs: unknown[] = [];
    service.creer({ jour: '2026-12-16', libelle: 'T' }).subscribe({ error: (e: unknown) => erreurs.push(e) });
    http.expectOne('/api/v1/cabinet/jours-feries').flush({ status: 409, code: 'JOUR_FERIE_DEJA_EXISTANT' }, { status: 409, statusText: 'KO' });
    service.creer({ jour: '2026-12-16', libelle: '' }).subscribe({ error: (e: unknown) => erreurs.push(e) });
    http.expectOne('/api/v1/cabinet/jours-feries').flush(
      { status: 400, code: 'VALIDATION_ERROR', errors: [{ field: 'libelle', code: 'REQUIRED' }] }, { status: 400, statusText: 'KO' });
    expect(erreurs[0] instanceof HttpErrorResponse).toBe(true);
    expect(problemeDe(erreurs[0])?.code).toBe('JOUR_FERIE_DEJA_EXISTANT');
    expect(problemeDe(erreurs[1])?.errors?.[0]).toEqual({ field: 'libelle', code: 'REQUIRED' });
  });
});
