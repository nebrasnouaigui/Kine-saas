import { HttpErrorResponse } from '@angular/common/http';
import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { providersTest } from '../../testing/fixtures';
import { ID_PEC, page, pec, preSaisie, resumePec } from '../../testing/pec.fixtures';
import { ID_P1 } from '../../testing/patients.fixtures';
import { alerteDe, champsDe, horsAccordDe } from './erreurs-pec';
import { PecService } from './pec.service';

describe('PecService (contrat openapi v0.6.0, tag pec)', () => {
  let service: PecService;
  let http: HttpTestingController;
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: providersTest() });
    service = TestBed.inject(PecService);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  it('lister : GET /pec?patientId=… renvoie les résumés (page vide pour un patient hors CNAM)', () => {
    let res: unknown;
    service.lister(ID_P1).subscribe((l) => (res = l));
    const r = http.expectOne((x) => x.url === '/api/v1/pec');
    expect(r.request.method).toBe('GET');
    expect(r.request.params.get('patientId')).toBe(ID_P1);
    r.flush(page([resumePec()]));
    expect(res).toEqual([resumePec()]);
  });

  it('preSaisie : GET /pec/pre-saisie?patientId=', () => {
    service.preSaisie(ID_P1).subscribe();
    const r = http.expectOne((x) => x.url === '/api/v1/pec/pre-saisie');
    expect(r.request.params.get('patientId')).toBe(ID_P1);
    r.flush(preSaisie());
  });

  it('lire, creer, modifier : GET, POST /pec, PUT /pec/{id} avec le corps tel quel', () => {
    service.lire(ID_PEC).subscribe();
    http.expectOne(`/api/v1/pec/${ID_PEC}`).flush(pec());
    const corps = { patientId: ID_P1, bureauCnam: '13', annee: 2026, numeroOrdre: 1, nbPrescrites: 10 };
    service.creer(corps).subscribe();
    const c = http.expectOne('/api/v1/pec');
    expect(c.request.method).toBe('POST');
    expect(c.request.body).toEqual(corps);
    c.flush(pec(), { status: 201, statusText: 'Created' });
    service.modifier(ID_PEC, { frequenceParSemaine: 2, version: 2 }).subscribe();
    const m = http.expectOne(`/api/v1/pec/${ID_PEC}`);
    expect(m.request.method).toBe('PUT');
    expect(m.request.body).toEqual({ frequenceParSemaine: 2, version: 2 });
    m.flush(pec());
  });

  it('accord, confirmation, réouverture : POST avec la version ; nbAutorisees seulement pour ACCORDEE', () => {
    service.enregistrerAccord(ID_PEC, 'ACCORDEE', 8, 2).subscribe();
    const a = http.expectOne(`/api/v1/pec/${ID_PEC}/accord`);
    expect(a.request.method).toBe('POST');
    expect(a.request.body).toEqual({ decision: 'ACCORDEE', nbAutorisees: 8, version: 2 });
    a.flush(pec());
    service.enregistrerAccord(ID_PEC, 'REFUSEE', 8, 2).subscribe();
    const b = http.expectOne(`/api/v1/pec/${ID_PEC}/accord`);
    expect(b.request.body).toEqual({ decision: 'REFUSEE', version: 2 });
    b.flush(pec());
    service.confirmer(ID_PEC, 2).subscribe();
    const c = http.expectOne(`/api/v1/pec/${ID_PEC}/confirmation`);
    expect(c.request.body).toEqual({ version: 2 });
    c.flush(pec());
    service.rouvrir(ID_PEC, 3).subscribe();
    const d = http.expectOne(`/api/v1/pec/${ID_PEC}/reouverture`);
    expect(d.request.body).toEqual({ version: 3 });
    d.flush(pec());
  });

  it('S4-19 : rattacherSerie = POST /pec/{id}/rattachements ; confirmerHorsAccord seulement si vrai', () => {
    service.rattacherSerie(ID_PEC, 's1').subscribe();
    const a = http.expectOne(`/api/v1/pec/${ID_PEC}/rattachements`);
    expect(a.request.body).toEqual({ serieId: 's1' });
    a.flush(pec());
    service.rattacherSerie(ID_PEC, 's1', true).subscribe();
    const b = http.expectOne(`/api/v1/pec/${ID_PEC}/rattachements`);
    expect(b.request.body).toEqual({ serieId: 's1', confirmerHorsAccord: true });
    b.flush(pec());
  });
});

describe('aides d’erreur PEC', () => {
  const erreur = (corps: object, status = 409) => new HttpErrorResponse({ status, error: { status, ...corps } });

  it('horsAccordDe : seulement pour HORS_ACCORD_CONFIRMATION_REQUISE, avec nbHorsAccord', () => {
    expect(horsAccordDe(erreur({ code: 'HORS_ACCORD_CONFIRMATION_REQUISE', nbHorsAccord: 2 }))?.nbHorsAccord).toBe(2);
    expect(horsAccordDe(erreur({ code: 'PEC_FIGEE' }))).toBeNull();
    expect(horsAccordDe(new Error('x'))).toBeNull();
  });

  it('champsDe : champsManquants de PEC_INCOMPLETE ou PEC_FIGEE, vide sinon', () => {
    expect(champsDe(erreur({ code: 'PEC_INCOMPLETE', champsManquants: ['affiliationCle', 'tarifCnamMillimes'] }))).toEqual(['affiliationCle', 'tarifCnamMillimes']);
    expect(champsDe(erreur({ code: 'VERSION_CONFLICT' }))).toEqual([]);
  });

  it('alerteDe : « N séances restantes » à 2 et à 0, rien à 3, rien sans accord reçu (restantes nul)', () => {
    expect(alerteDe({ alerte: true, restantes: 2 })).toEqual({ cle: 'ui.comptage.seanceRestante.plusieurs', n: 2 });
    expect(alerteDe({ alerte: true, restantes: 1 })).toEqual({ cle: 'ui.comptage.seanceRestante.une', n: 1 });
    expect(alerteDe({ alerte: true, restantes: 0 })).toEqual({ cle: 'pec.alerteZero', n: 0 });
    expect(alerteDe({ alerte: false, restantes: 3 })).toBeNull();
    expect(alerteDe({ alerte: false, restantes: null })).toBeNull();
    expect(alerteDe({ alerte: true, restantes: null })).toBeNull();
  });
});
