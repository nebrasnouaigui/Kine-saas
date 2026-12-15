import { TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { afterEach, beforeEach } from 'vitest';
import { ID_PEC } from '../../testing/pec.fixtures';
import { URL_MEMOIRE, memoire } from '../../testing/facture-pec.fixtures';
import { providersTest } from '../../testing/fixtures';
import { MemoireSeancesService } from './memoire-seances.service';

describe('MemoireSeancesService (contrat 0.9.0)', () => {
  let http: HttpTestingController;
  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    TestBed.configureTestingModule({ providers: providersTest() });
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  it('GET /pec/{id}/memoire-seances, lecture seule, sans corps ; renvoie le mémoire tel que le serveur le livre', () => {
    let reçu: unknown;
    TestBed.inject(MemoireSeancesService).lire(ID_PEC).subscribe((m) => (reçu = m));
    const r = http.expectOne(URL_MEMOIRE());
    expect(r.request.method).toBe('GET');
    r.flush(memoire());
    expect(reçu).toEqual(memoire());
  });

  it('un identifiant est encodé dans le chemin', () => {
    TestBed.inject(MemoireSeancesService).lire('a/b').subscribe();
    http.expectOne('/api/v1/pec/a%2Fb/memoire-seances').flush(memoire());
  });
});
