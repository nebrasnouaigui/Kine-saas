import { TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { afterEach, beforeEach } from 'vitest';
import { ID_PEC } from '../../testing/pec.fixtures';
import { ID_FACTURE_PEC, URL_AVOIR_PEC, URL_FACTURATION, URL_FACTURE_PEC, URL_GENERER, facturation, facturePec } from '../../testing/facture-pec.fixtures';
import { providersTest } from '../../testing/fixtures';
import { FacturePecService, ResultatGeneration } from './facture-pec.service';

describe('FacturePecService (contrat 0.9.0 : aperçu, génération, lecture, avoir)', () => {
  let http: HttpTestingController;
  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    TestBed.configureTestingModule({ providers: providersTest() });
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  it('GET /pec/{id}/facturation : un seul appel, aucune écriture', () => {
    let reçu: unknown;
    TestBed.inject(FacturePecService).apercu(ID_PEC).subscribe((f) => (reçu = f));
    const r = http.expectOne(URL_FACTURATION());
    expect(r.request.method).toBe('GET');
    r.flush(facturation());
    expect(reçu).toEqual(facturation());
  });

  it('POST /pec/{id}/facture : envoie EXACTEMENT {nbSeances, totalTtcMillimes} ; 201 = facture générée', () => {
    let reçu: ResultatGeneration | undefined;
    TestBed.inject(FacturePecService).generer(ID_PEC, { nbSeances: 10, totalTtcMillimes: 115000 }).subscribe((r) => (reçu = r));
    const r = http.expectOne(URL_GENERER());
    expect(r.request.method).toBe('POST');
    expect(r.request.body).toEqual({ nbSeances: 10, totalTtcMillimes: 115000 });
    r.flush(facturePec(), { status: 201, statusText: 'Created' });
    expect(reçu).toEqual({ facture: facturePec(), dejaGeneree: false });
  });

  it('POST /pec/{id}/facture : 200 = facture DÉJÀ générée (idempotence), la même facture est renvoyée', () => {
    let reçu: ResultatGeneration | undefined;
    TestBed.inject(FacturePecService).generer(ID_PEC, { nbSeances: 10, totalTtcMillimes: 115000 }).subscribe((r) => (reçu = r));
    http.expectOne(URL_GENERER()).flush(facturePec(), { status: 200, statusText: 'OK' });
    expect(reçu?.dejaGeneree).toBe(true);
    expect(reçu?.facture.id).toBe(ID_FACTURE_PEC);
  });

  it('GET /factures-pec/{id} : lecture seule', () => {
    let reçu: unknown;
    TestBed.inject(FacturePecService).lire(ID_FACTURE_PEC).subscribe((f) => (reçu = f));
    const r = http.expectOne(URL_FACTURE_PEC());
    expect(r.request.method).toBe('GET');
    r.flush(facturePec());
    expect(reçu).toEqual(facturePec());
  });

  it('POST /factures-pec/{id}/avoir : corps {motif} seul (liste fermée, aucun texte libre)', () => {
    TestBed.inject(FacturePecService).annulerParAvoir(ID_FACTURE_PEC, 'ERREUR_MONTANT').subscribe();
    const r = http.expectOne(URL_AVOIR_PEC());
    expect(r.request.method).toBe('POST');
    expect(r.request.body).toEqual({ motif: 'ERREUR_MONTANT' });
    r.flush(facturePec({ type: 'AVOIR' }), { status: 201, statusText: 'Created' });
  });

  it('aucune méthode de suppression ni de modification : le contrat n’a ni PUT ni DELETE (S6b-12)', () => {
    expect(Object.getOwnPropertyNames(FacturePecService.prototype).sort()).toEqual(['annulerParAvoir', 'apercu', 'constructor', 'generer', 'lire']);
  });
});
