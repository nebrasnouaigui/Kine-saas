import { TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { afterEach, beforeEach } from 'vitest';
import { ID_AVOIR, ID_ENC, ID_FACTURE, ID_RDV_ENC, URL_ENCAISSEMENTS, URL_FACTURE, avoir, encaissement, facture } from '../../testing/encaissement.fixtures';
import { providersTest } from '../../testing/fixtures';
import { FactureService } from '../facture/facture.service';
import { EncaissementService } from './encaissement.service';

describe('EncaissementService (contrat S6a : /encaissements)', () => {
  let service: EncaissementService;
  let http: HttpTestingController;
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: providersTest() });
    service = TestBed.inject(EncaissementService);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  it('ouvrir : POST /encaissements avec le tarif saisi en millimes entiers', () => {
    let reponse: unknown;
    service.ouvrir(ID_RDV_ENC, 26500).subscribe((e) => (reponse = e));
    const r = http.expectOne(URL_ENCAISSEMENTS);
    expect(r.request.method).toBe('POST');
    expect(r.request.body).toEqual({ rendezVousId: ID_RDV_ENC, tarifTotalMillimes: 26500 });
    r.flush(encaissement(), { status: 201, statusText: 'Created' });
    expect(reponse).toEqual(encaissement());
  });

  it('ouvrir sans tarif : le corps ne porte PAS tarifTotalMillimes (le serveur prend le défaut du cabinet)', () => {
    service.ouvrir(ID_RDV_ENC, null).subscribe();
    const r = http.expectOne(URL_ENCAISSEMENTS);
    expect(r.request.body).toEqual({ rendezVousId: ID_RDV_ENC });
    expect('tarifTotalMillimes' in r.request.body).toBe(false);
    r.flush(encaissement());
  });

  it('lire : GET /encaissements/{id}', () => {
    service.lire(ID_ENC).subscribe();
    const r = http.expectOne(`${URL_ENCAISSEMENTS}/${ID_ENC}`);
    expect(r.request.method).toBe('GET');
    r.flush(encaissement());
  });

  it('emettreFacture : POST /encaissements/{id}/facture sans corps utile (idempotent côté serveur)', () => {
    let f: unknown;
    service.emettreFacture(ID_ENC).subscribe((x) => (f = x));
    const r = http.expectOne(`${URL_ENCAISSEMENTS}/${ID_ENC}/facture`);
    expect(r.request.method).toBe('POST');
    r.flush(facture());
    expect(f).toEqual(facture());
  });
});

describe('FactureService (contrat S6a : /factures)', () => {
  let service: FactureService;
  let http: HttpTestingController;
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: providersTest() });
    service = TestBed.inject(FactureService);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  it('lire : GET /factures/{id}', () => {
    service.lire(ID_FACTURE).subscribe();
    const r = http.expectOne(URL_FACTURE(ID_FACTURE));
    expect(r.request.method).toBe('GET');
    r.flush(facture());
  });

  it('annulerParAvoir : POST /factures/{id}/avoir {motif} et renvoie l\'avoir', () => {
    let a: unknown;
    service.annulerParAvoir(ID_FACTURE, 'ERREUR_MONTANT').subscribe((x) => (a = x));
    const r = http.expectOne(`${URL_FACTURE(ID_FACTURE)}/avoir`);
    expect(r.request.method).toBe('POST');
    expect(r.request.body).toEqual({ motif: 'ERREUR_MONTANT' });
    r.flush(avoir());
    expect((a as { id: string }).id).toBe(ID_AVOIR);
  });
});
