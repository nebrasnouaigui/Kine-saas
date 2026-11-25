import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { providersTest } from '../../testing/fixtures';
import { ConfigService } from './config.service';

describe('ConfigService', () => {
  let ctrl: HttpTestingController;
  let service: ConfigService;
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: providersTest() });
    ctrl = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ConfigService);
  });
  afterEach(() => ctrl.verify());

  it('appelle GET /api/v1/config et expose donneesFictives', () => {
    service.charger().subscribe();
    const r = ctrl.expectOne('/api/v1/config');
    expect(r.request.method).toBe('GET');
    r.flush({ environnement: 'PROD', donneesFictives: false });
    expect(service.donneesFictives()).toBe(false);
    expect(service.config()?.environnement).toBe('PROD');
  });

  it("avant chargement ou en cas d'échec : suppose des données fictives (échec visible)", () => {
    expect(service.donneesFictives()).toBe(true);
    service.charger().subscribe();
    ctrl.expectOne('/api/v1/config').flush('', { status: 500, statusText: 'E' });
    expect(service.donneesFictives()).toBe(true);
  });

  it("en cas d'échec : l'environnement vaut N/A (inconnu), jamais DEV (une garde ne doit pas s'ouvrir sur un repli)", () => {
    service.charger().subscribe();
    ctrl.expectOne('/api/v1/config').flush('', { status: 500, statusText: 'E' });
    expect(service.config()?.environnement).toBe('N/A');
  });
});
