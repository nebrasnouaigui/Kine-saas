import { TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { afterEach, beforeEach, vi } from 'vitest';
import { PagePatientResume } from '../../core/api/patient.models';
import { providersTest } from '../../testing/fixtures';
import { ID_P2, resume } from '../../testing/patients.fixtures';
import { PatientsService } from './patients.service';
import { DELAI_RECHERCHE_MS, PatientsStore } from './patients.store';

const page = (content = [resume()], total = content.length): PagePatientResume => ({ content, page: 0, size: 10, totalElements: total });
const url = (r: { url: string }) => r.url === '/api/v1/patients';

describe('PatientsStore', () => {
  let store: PatientsStore;
  let http: HttpTestingController;

  beforeEach(() => {
    vi.useFakeTimers();
    TestBed.configureTestingModule({ providers: [...providersTest(), PatientsStore] });
    store = TestBed.inject(PatientsStore);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => {
    http.verify();
    vi.useRealTimers();
  });

  it('charge la première page (10) sans terme de recherche', () => {
    store.recharger();
    const r = http.expectOne(url);
    expect(r.request.params.get('page')).toBe('0');
    expect(r.request.params.get('size')).toBe('10');
    expect(r.request.params.has('q')).toBe(false);
    expect(store.chargement()).toBe(true);
    r.flush(page([resume(), resume({ id: ID_P2 })], 2));
    expect(store.resultats().length).toBe(2);
    expect(store.total()).toBe(2);
    expect(store.chargement()).toBe(false);
    expect(store.charge()).toBe(true);
  });

  it('attend 300 ms sans frappe puis interroge une seule fois avec le dernier terme', () => {
    store.rechercher('b');
    vi.advanceTimersByTime(DELAI_RECHERCHE_MS - 50);
    store.rechercher('ben');
    vi.advanceTimersByTime(DELAI_RECHERCHE_MS - 50);
    http.expectNone(url);
    store.rechercher('ben sal');
    vi.advanceTimersByTime(DELAI_RECHERCHE_MS);
    const r = http.expectOne(url);
    expect(r.request.params.get('q')).toBe('ben sal');
    expect(r.request.params.get('page')).toBe('0');
    r.flush(page());
  });

  it('une nouvelle recherche revient à la page 0', () => {
    store.allerPage(2, 10);
    http.expectOne(url).flush(page([], 0));
    store.rechercher('x');
    vi.advanceTimersByTime(DELAI_RECHERCHE_MS);
    expect(http.expectOne(url).request.params.get('page')).toBe('0');
  });

  it('Entrée lance la recherche sans attendre', () => {
    store.rechercher('ben');
    store.rechercherMaintenant();
    http.expectOne(url).flush(page());
    vi.advanceTimersByTime(DELAI_RECHERCHE_MS * 2);
    http.expectNone(url);
  });

  it('0 résultat : liste vide, total 0, état chargé', () => {
    store.rechercher('zzz');
    vi.advanceTimersByTime(DELAI_RECHERCHE_MS);
    http.expectOne(url).flush(page([], 0));
    expect(store.resultats()).toEqual([]);
    expect(store.total()).toBe(0);
    expect(store.charge()).toBe(true);
    expect(store.erreur()).toBeNull();
  });

  it('pagination : envoie page et taille', () => {
    store.allerPage(1, 20);
    const r = http.expectOne(url);
    expect(r.request.params.get('page')).toBe('1');
    expect(r.request.params.get('size')).toBe('20');
    r.flush(page());
  });

  it('une réponse tardive d’une recherche abandonnée est ignorée (dernier appel gagnant)', () => {
    store.rechercherMaintenant();
    const premiere = http.expectOne(url);
    store.rechercherMaintenant();
    const seconde = http.expectOne(url);
    expect(premiere.cancelled).toBe(true);
    seconde.flush(page([resume({ id: ID_P2 })]));
    expect(store.resultats()[0].id).toBe(ID_P2);
  });

  it('erreur serveur : clé i18n, liste vidée', () => {
    store.recharger();
    http.expectOne(url).flush({ status: 403, code: 'ACCES_REFUSE' }, { status: 403, statusText: 'Forbidden' });
    expect(store.erreur()).toBe('error.ACCES_REFUSE');
    expect(store.resultats()).toEqual([]);
    expect(store.chargement()).toBe(false);
  });

  it('timer annulé à la destruction (aucun appel après)', () => {
    store.rechercher('abc');
    TestBed.resetTestingModule();
    vi.advanceTimersByTime(DELAI_RECHERCHE_MS * 2);
    http.expectNone(url);
  });
});

describe('PatientsService', () => {
  let service: PatientsService;
  let http: HttpTestingController;
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: providersTest() });
    service = TestBed.inject(PatientsService);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  it('rechercher : GET /patients?q&page&size (terme vide omis)', () => {
    service.rechercher({ q: ' ben ', page: 1, size: 20 }).subscribe();
    const r = http.expectOne(url);
    expect(r.request.method).toBe('GET');
    expect(r.request.params.get('q')).toBe('ben');
    r.flush(page());
    service.rechercher({ q: '  ', page: 0, size: 10 }).subscribe();
    expect(http.expectOne(url).request.params.has('q')).toBe(false);
  });

  it('creer : POST, confirmerDoublon seulement si vrai', () => {
    const corps = {
      nom: 'Fictif', prenom: 'Amel', telephone: '00 000 101', dateNaissance: null, adresse: null, typePiece: null, numeroPiece: null,
      numeroAffiliation: null, typeAssure: null, pathologie: null, medecinPrescripteur: null,
    };
    service.creer(corps).subscribe();
    const a = http.expectOne((r) => r.url === '/api/v1/patients' && r.method === 'POST');
    expect(a.request.params.has('confirmerDoublon')).toBe(false);
    expect(a.request.body).toEqual(corps);
    a.flush({});
    service.creer(corps, true).subscribe();
    const b = http.expectOne((r) => r.url === '/api/v1/patients' && r.method === 'POST');
    expect(b.request.params.get('confirmerDoublon')).toBe('true');
    b.flush({});
  });

  it('modifier, lire et consentements : chemins du contrat', () => {
    service.lire('abc').subscribe();
    http.expectOne('/api/v1/patients/abc').flush({});
    service.modifier('abc', { version: 1 } as never, true).subscribe();
    const m = http.expectOne((r) => r.url === '/api/v1/patients/abc' && r.method === 'PUT');
    expect(m.request.params.get('confirmerDoublon')).toBe('true');
    m.flush({});
    service.donnerConsentement('abc').subscribe();
    const d = http.expectOne('/api/v1/patients/abc/consentements');
    expect(d.request.method).toBe('POST');
    expect(d.request.body).toEqual({ versionTexte: '2026-11-BROUILLON' });
    d.flush({});
    service.retirerConsentement('abc').subscribe();
    const r = http.expectOne('/api/v1/patients/abc/consentements/courant');
    expect(r.request.method).toBe('DELETE');
    r.flush(null, { status: 204, statusText: 'No Content' });
  });
});
