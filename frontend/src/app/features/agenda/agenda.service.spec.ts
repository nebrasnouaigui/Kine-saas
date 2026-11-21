import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { HttpTestingController } from '@angular/common/http/testing';
import { PraticiensService, nomPraticien } from '../../core/api/praticiens.service';
import { providersTest } from '../../testing/fixtures';
import { AgendaService, conflitsDe } from './agenda.service';

describe('AgendaService (contrat openapi v0.5.0)', () => {
  let service: AgendaService;
  let http: HttpTestingController;
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: providersTest() });
    service = TestBed.inject(AgendaService);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  it('lister : GET /rendez-vous?from&to, praticienId seulement s\'il est fourni', () => {
    service.lister({ from: '2026-12-07', to: '2026-12-13' }).subscribe();
    const r = http.expectOne((x) => x.url === '/api/v1/rendez-vous');
    expect(r.request.method).toBe('GET');
    expect(r.request.params.get('from')).toBe('2026-12-07');
    expect(r.request.params.get('to')).toBe('2026-12-13');
    expect(r.request.params.has('praticienId')).toBe(false);
    r.flush([]);
    service.lister({ from: '2026-12-07', to: '2026-12-07', praticienId: 'p1' }).subscribe();
    const r2 = http.expectOne((x) => x.url === '/api/v1/rendez-vous');
    expect(r2.request.params.get('praticienId')).toBe('p1');
    r2.flush([]);
  });

  it('S4-6 : changerStatut sans confirmation n’envoie pas confirmerHorsAccord ; avec confirmation, l’envoie à vrai', () => {
    service.changerStatut('r1', 'EFFECTUE', 3).subscribe();
    const r = http.expectOne('/api/v1/rendez-vous/r1/statut');
    expect(r.request.method).toBe('PUT');
    expect(r.request.body).toEqual({ statut: 'EFFECTUE', version: 3 });
    r.flush({});
    service.changerStatut('r1', 'EFFECTUE', 3, true).subscribe();
    const r2 = http.expectOne('/api/v1/rendez-vous/r1/statut');
    expect(r2.request.body).toEqual({ statut: 'EFFECTUE', confirmerHorsAccord: true, version: 3 });
    r2.flush({});
  });

  it('S4-19 : rattacherRendezVous = PUT /rendez-vous/{id}/pec ; détacher envoie pecId nul', () => {
    service.rattacherRendezVous('r1', 'pec-1', 4).subscribe();
    const r = http.expectOne('/api/v1/rendez-vous/r1/pec');
    expect(r.request.method).toBe('PUT');
    expect(r.request.body).toEqual({ pecId: 'pec-1', version: 4 });
    r.flush({});
    service.rattacherRendezVous('r1', null, 5).subscribe();
    const r2 = http.expectOne('/api/v1/rendez-vous/r1/pec');
    expect(r2.request.body).toEqual({ pecId: null, version: 5 });
    r2.flush({});
    service.rattacherRendezVous('r1', 'pec-1', 6, true).subscribe();
    const r3 = http.expectOne('/api/v1/rendez-vous/r1/pec');
    expect(r3.request.body).toEqual({ pecId: 'pec-1', confirmerHorsAccord: true, version: 6 });
    r3.flush({});
  });

  it('S4-19 : listerSeries = GET /series?patientId=', () => {
    service.listerSeries('p1').subscribe();
    const r = http.expectOne((x) => x.url === '/api/v1/series');
    expect(r.request.method).toBe('GET');
    expect(r.request.params.get('patientId')).toBe('p1');
    r.flush([]);
  });

  it('simuler : POST /series/simulation avec le corps tel quel (durée facultative)', () => {
    const body = { patientId: 'p', nombre: 10, joursSemaine: ['MONDAY' as const], heureDebut: '09:00', dateDebut: '2026-12-07' };
    service.simuler(body).subscribe();
    const r = http.expectOne('/api/v1/series/simulation');
    expect(r.request.method).toBe('POST');
    expect(r.request.body).toEqual(body);
    expect('dureeMinutes' in r.request.body).toBe(false);
    r.flush({ dureeMinutes: 30, occurrences: [], nombreConflits: 0 });
  });

  it('creerSerie : POST /series avec surConflit', () => {
    service
      .creerSerie({ patientId: 'p', nombre: 3, joursSemaine: ['MONDAY'], heureDebut: '09:00', dateDebut: '2026-12-07', dureeMinutes: 45, surConflit: 'SAUTER' })
      .subscribe();
    const r = http.expectOne('/api/v1/series');
    expect(r.request.method).toBe('POST');
    expect(r.request.body.surConflit).toBe('SAUTER');
    expect(r.request.body.dureeMinutes).toBe(45);
    r.flush({ serieId: 's', dureeMinutes: 45, rendezVous: [] }, { status: 201, statusText: 'Created' });
  });

  it('durée seule d\'une séance (S3-13) : PATCH sans debut', () => {
    service.modifier('r1', { dureeMinutes: 60, version: 2 }).subscribe();
    const r = http.expectOne('/api/v1/rendez-vous/r1');
    expect(r.request.method).toBe('PATCH');
    expect(r.request.body).toEqual({ dureeMinutes: 60, version: 2 });
    expect('debut' in r.request.body).toBe(false);
    r.flush({});
  });

  it('changerStatut : PUT /rendez-vous/{id}/statut {statut, version}', () => {
    service.changerStatut('r1', 'ABSENT', 3).subscribe();
    const r = http.expectOne('/api/v1/rendez-vous/r1/statut');
    expect(r.request.method).toBe('PUT');
    expect(r.request.body).toEqual({ statut: 'ABSENT', version: 3 });
    r.flush({});
  });

  it('conflitsDe reconnaît le 409 CRENEAU_OCCUPE et ses conflits', () => {
    const err = new HttpErrorResponse({ status: 409, error: { status: 409, code: 'CRENEAU_OCCUPE', conflits: [{ debut: 'a', fin: 'b' }] } });
    expect(conflitsDe(err)?.conflits?.length).toBe(1);
    expect(conflitsDe(new HttpErrorResponse({ status: 409, error: { status: 409, code: 'VERSION_CONFLICT' } }))).toBeNull();
  });
});

describe('PraticiensService (cache de session)', () => {
  let service: PraticiensService;
  let http: HttpTestingController;
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: providersTest() });
    service = TestBed.inject(PraticiensService);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  it('charge une seule fois (cache) ; un seul praticien : pas de sélecteur', () => {
    service.charger();
    service.charger();
    http.expectOne('/api/v1/praticiens').flush([{ id: 'p1', nom: 'Démo', prenom: 'Kiné' }]);
    service.charger();
    http.expectNone('/api/v1/praticiens');
    expect(service.liste().length).toBe(1);
    expect(service.plusieurs()).toBe(false);
  });

  it('deux praticiens : plusieurs() vrai ; vider remet à zéro', () => {
    service.charger();
    http.expectOne('/api/v1/praticiens').flush([{ id: 'p1', nom: 'A', prenom: null }, { id: 'p2', nom: 'B', prenom: null }]);
    expect(service.plusieurs()).toBe(true);
    service.vider();
    expect(service.liste()).toEqual([]);
    expect(service.charge()).toBe(false);
  });

  it('nomPraticien : prénom facultatif', () => {
    expect(nomPraticien({ nom: 'Démo', prenom: 'Kiné' })).toBe('Kiné Démo');
    expect(nomPraticien({ nom: 'Démo', prenom: null })).toBe('Démo');
  });
});
