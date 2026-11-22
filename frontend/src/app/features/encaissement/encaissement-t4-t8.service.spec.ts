import { TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { afterEach, beforeEach } from 'vitest';
import {
  ID_ENC, ID_PAIEMENT, ID_PATIENT_ENC, ID_RECU, URL_ANNULATION, URL_ENCAISSEMENTS, URL_PAIEMENTS, URL_RECU, caisse, encaissement, paiementEmis, recu,
} from '../../testing/encaissement.fixtures';
import { providersTest } from '../../testing/fixtures';
import { EncaissementService } from './encaissement.service';

describe('EncaissementService T4 à T8 (contrat 0.8.0)', () => {
  let service: EncaissementService;
  let http: HttpTestingController;
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: providersTest() });
    service = TestBed.inject(EncaissementService);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  it('payer : POST /encaissements/{id}/paiements {montantMillimes, mode, version} en millimes entiers', () => {
    let e: unknown;
    service.payer(ID_ENC, 15000, 'CHEQUE', 0).subscribe((x) => (e = x));
    const r = http.expectOne(URL_PAIEMENTS(ID_ENC));
    expect(r.request.method).toBe('POST');
    expect(r.request.body).toEqual({ montantMillimes: 15000, mode: 'CHEQUE', version: 0 });
    r.flush(paiementEmis(), { status: 201, statusText: 'Created' });
    expect((e as { recu: { numeroAffiche: string } }).recu.numeroAffiche).toBe('R-0001/2026');
  });

  it('annulerPaiement : POST /paiements/{id}/annulation sans donnée métier', () => {
    service.annulerPaiement(ID_PAIEMENT).subscribe();
    const r = http.expectOne(URL_ANNULATION(ID_PAIEMENT));
    expect(r.request.method).toBe('POST');
    r.flush(paiementEmis());
  });

  it('lireRecu : GET /recus/{id}', () => {
    service.lireRecu(ID_RECU).subscribe();
    const r = http.expectOne(URL_RECU(ID_RECU));
    expect(r.request.method).toBe('GET');
    r.flush(recu());
  });

  it('caisse : GET /caisse?date= ; sans date, aucun paramètre (le serveur prend aujourd\'hui)', () => {
    service.caisse('2026-12-07').subscribe();
    const a = http.expectOne((r) => r.url === '/api/v1/caisse');
    expect(a.request.params.get('date')).toBe('2026-12-07');
    a.flush(caisse());
    service.caisse().subscribe();
    const b = http.expectOne((r) => r.url === '/api/v1/caisse');
    expect(b.request.params.has('date')).toBe(false);
    b.flush(caisse());
  });

  it('impayes : GET /encaissements?soldeRestant=true&page&size (+ patientId)', () => {
    service.impayes(1, 20, ID_PATIENT_ENC).subscribe();
    const r = http.expectOne((x) => x.url === URL_ENCAISSEMENTS);
    expect(r.request.params.get('soldeRestant')).toBe('true');
    expect(r.request.params.get('page')).toBe('1');
    expect(r.request.params.get('size')).toBe('20');
    expect(r.request.params.get('patientId')).toBe(ID_PATIENT_ENC);
    r.flush({ content: [], page: 1, size: 20, totalElements: 0 });
    service.impayes(0, 20).subscribe();
    const s = http.expectOne((x) => x.url === URL_ENCAISSEMENTS);
    expect(s.request.params.has('patientId')).toBe(false);
    s.flush({ content: [], page: 0, size: 20, totalElements: 0 });
  });

  it('solde : GET /patients/{id}/solde', () => {
    service.solde(ID_PATIENT_ENC).subscribe();
    const r = http.expectOne(`/api/v1/patients/${ID_PATIENT_ENC}/solde`);
    expect(r.request.method).toBe('GET');
    r.flush({ totalNonPayeMillimes: 0, encaissementsImpayes: 0, seancesAEncaisser: 0, encaissementsARegulariser: 0 });
  });

  it('corriger : POST /encaissements/{id}/corriger ; tarif absent = inchangé (aucun champ envoyé)', () => {
    service.corriger(ID_ENC, 2, null).subscribe();
    const a = http.expectOne(`${URL_ENCAISSEMENTS}/${ID_ENC}/corriger`);
    expect(a.request.body).toEqual({ version: 2 });
    a.flush(encaissement());
    service.corriger(ID_ENC, 2, 30000).subscribe();
    const b = http.expectOne(`${URL_ENCAISSEMENTS}/${ID_ENC}/corriger`);
    expect(b.request.body).toEqual({ version: 2, tarifTotalMillimes: 30000 });
    b.flush(encaissement());
  });
});
