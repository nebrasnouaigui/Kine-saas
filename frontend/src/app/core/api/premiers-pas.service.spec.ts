import { HttpErrorResponse } from '@angular/common/http';
import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthService } from '../auth/auth.service';
import { KINE, SECRETAIRE, connecterEn, providersTest } from '../../testing/fixtures';
import { PremiersPas } from './premiers-pas.models';
import { PremiersPasService } from './premiers-pas.service';

const URL = '/api/v1/moi/premiers-pas';
const ZERO: PremiersPas = {
  etapes: [
    { code: 'TARIF_DUREE', fait: false, droitRequis: 'CABINET_PARAMETRER', lienFront: '/parametres' },
    { code: 'PREMIER_PATIENT', fait: false, droitRequis: 'PATIENT_ECRIRE', lienFront: '/patients/nouveau' },
  ],
  faites: 0, total: 2, masquee: false,
};

describe('PremiersPasService (F1, contrat S-UI-4a)', () => {
  let service: PremiersPasService;
  let ctrl: HttpTestingController;
  beforeEach(() => {
    document.cookie = 'XSRF-TOKEN=jeton-fictif; path=/';
    TestBed.configureTestingModule({ providers: providersTest([], true) });
    ctrl = TestBed.inject(HttpTestingController);
    connecterEn(KINE);
    service = TestBed.inject(PremiersPasService);
  });
  afterEach(() => {
    document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/';
    ctrl.verify();
  });

  it('charger : GET /moi/premiers-pas puis l’état est lisible (étapes, faites, total, masquee)', () => {
    expect(service.etat()).toBeNull();
    service.charger();
    const r = ctrl.expectOne(URL);
    expect(r.request.method).toBe('GET');
    r.flush(ZERO);
    expect(service.etat()).toEqual(ZERO);
    expect(service.erreur()).toBe(false);
  });

  it('charger en erreur : pas d’état, `erreur` vrai (l’accueil reste utilisable)', () => {
    service.charger();
    ctrl.expectOne(URL).flush({ code: 'X' }, { status: 500, statusText: 'KO' });
    expect(service.etat()).toBeNull();
    expect(service.erreur()).toBe(true);
  });

  it('réponse mal formée (pas de liste d’étapes) : traitée comme un échec, jamais affichée', () => {
    service.charger();
    ctrl.expectOne(URL).flush([]);
    expect(service.etat()).toBeNull();
    expect(service.erreur()).toBe(true);
  });

  it('deux lectures rapprochées : seule la dernière réponse compte', () => {
    service.charger();
    service.charger();
    const [premiere, seconde] = ctrl.match(URL);
    seconde.flush({ ...ZERO, faites: 1 });
    premiere.flush(ZERO);
    expect(service.etat()?.faites).toBe(1);
  });

  it('masquer : PUT /moi/premiers-pas/masquage {masquee:true} avec le jeton CSRF, puis l’état est masqué', () => {
    service.charger();
    ctrl.expectOne(URL).flush(ZERO);
    let fini = false;
    service.masquage(true).subscribe(() => (fini = true));
    const r = ctrl.expectOne(`${URL}/masquage`);
    expect(r.request.method).toBe('PUT');
    expect(r.request.body).toEqual({ masquee: true });
    expect(r.request.headers.get('X-XSRF-TOKEN')).toBe('jeton-fictif');
    r.flush({ masquee: true });
    expect(fini).toBe(true);
    expect(service.etat()?.masquee).toBe(true);
  });

  it('réafficher : PUT {masquee:false} et l’état n’est plus masqué', () => {
    service.charger();
    ctrl.expectOne(URL).flush({ ...ZERO, masquee: true });
    service.masquage(false).subscribe();
    const r = ctrl.expectOne(`${URL}/masquage`);
    expect(r.request.body).toEqual({ masquee: false });
    r.flush({ masquee: false });
    expect(service.etat()?.masquee).toBe(false);
  });

  it('PUT en erreur : l’état reste inchangé et l’erreur est transmise', () => {
    service.charger();
    ctrl.expectOne(URL).flush(ZERO);
    let erreur: unknown = null;
    service.masquage(true).subscribe({ error: (e: unknown) => (erreur = e) });
    ctrl.expectOne(`${URL}/masquage`).flush({ code: 'ERREUR' }, { status: 500, statusText: 'KO' });
    expect(erreur).toBeInstanceOf(HttpErrorResponse);
    expect(service.etat()?.masquee).toBe(false);
  });

  it('l’état d’un autre utilisateur n’est jamais montré à celui qui se connecte ensuite', () => {
    service.charger();
    ctrl.expectOne(URL).flush(ZERO);
    expect(service.etat()).not.toBeNull();
    TestBed.inject(AuthService).logout().subscribe();
    ctrl.expectOne('/api/v1/auth/logout').flush(null, { status: 204, statusText: 'No Content' });
    connecterEn(SECRETAIRE);
    expect(service.etat()).toBeNull();
  });
});
