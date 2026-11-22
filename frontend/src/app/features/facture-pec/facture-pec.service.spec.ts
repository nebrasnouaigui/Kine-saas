import { TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { afterEach, beforeEach } from 'vitest';
import { ID_PEC } from '../../testing/pec.fixtures';
import { URL_FACTURATION, facturation } from '../../testing/facture-pec.fixtures';
import { providersTest } from '../../testing/fixtures';
import { FacturePecService } from './facture-pec.service';

describe('FacturePecService (contrat 0.9.0, lot 1 : aperçu seulement)', () => {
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

  it("n'expose aucune méthode de génération avant T3 (pas de POST /pec/{id}/facture)", () => {
    expect(Object.getOwnPropertyNames(FacturePecService.prototype)).toEqual(['constructor', 'apercu']);
  });
});
