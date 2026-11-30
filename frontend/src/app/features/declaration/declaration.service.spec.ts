import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import {
  ID_DECLARATION, URL_CLOTURE, URL_CONFIRMATION, URL_DEPOT, URL_FACTURES_IMPRIMABLES, URL_MEMOIRES, declarationConfirmee, declarationDeposee, declarationTerminee, URL_A_DECLARER, URL_A_DECLARER_RESUME, URL_AJOUT, URL_DECLARATION, URL_DECLARATIONS, URL_PROPOSEES, URL_RETRAIT, aDeclarer, declaration, declarationDeuxFactures, idFacture, page, resumeDeclaration,
} from '../../testing/declaration.fixtures';
import { providersTest } from '../../testing/fixtures';
import { DeclarationService } from './declaration.service';

describe('DeclarationService (contrat 0.13.0, lots 1 et 2 : exactement les routes du contrat)', () => {
  let http: HttpTestingController;
  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    TestBed.configureTestingModule({ providers: providersTest() });
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  it('POST /declarations : corps {bureauCnam} seul (espaces de début et de fin retirés), 201 = déclaration', () => {
    let reçu: unknown;
    TestBed.inject(DeclarationService).creer(' 99 ').subscribe((d) => (reçu = d));
    const r = http.expectOne(URL_DECLARATIONS);
    expect(r.request.method).toBe('POST');
    expect(r.request.body).toEqual({ bureauCnam: '99' });
    r.flush(declaration(), { status: 201, statusText: 'Created' });
    expect(reçu).toEqual(declaration());
  });

  it('GET /declarations : page, taille et, si fourni, statut ; rien d’autre', () => {
    let reçu: unknown;
    TestBed.inject(DeclarationService).lister(2, 20).subscribe((p) => (reçu = p));
    const r = http.expectOne((q) => q.url === URL_DECLARATIONS);
    expect(r.request.method).toBe('GET');
    expect(r.request.params.get('page')).toBe('2');
    expect(r.request.params.get('size')).toBe('20');
    expect(r.request.params.has('statut')).toBe(false);
    r.flush(page([resumeDeclaration()]));
    expect(reçu).toEqual(page([resumeDeclaration()]));
    TestBed.inject(DeclarationService).lister(0, 20, 'BROUILLON').subscribe();
    const r2 = http.expectOne((q) => q.url === URL_DECLARATIONS);
    expect(r2.request.params.get('statut')).toBe('BROUILLON');
    r2.flush(page([]));
  });

  it('GET /declarations/{id}', () => {
    TestBed.inject(DeclarationService).lire(ID_DECLARATION).subscribe();
    const r = http.expectOne(URL_DECLARATION());
    expect(r.request.method).toBe('GET');
    r.flush(declaration());
  });

  it('PUT /declarations/{id}/bureau : corps {bureauCnam}', () => {
    TestBed.inject(DeclarationService).changerBureau(ID_DECLARATION, '13').subscribe();
    const r = http.expectOne(`${URL_DECLARATION()}/bureau`);
    expect(r.request.method).toBe('PUT');
    expect(r.request.body).toEqual({ bureauCnam: '13' });
    r.flush(declaration({ bureauCnam: '13' }));
  });

  it('GET /factures-a-declarer et /factures-a-declarer/resume', () => {
    TestBed.inject(DeclarationService).aDeclarer().subscribe();
    const a = http.expectOne(URL_A_DECLARER);
    expect(a.request.method).toBe('GET');
    a.flush(aDeclarer());
    TestBed.inject(DeclarationService).resume().subscribe();
    const b = http.expectOne(URL_A_DECLARER_RESUME);
    expect(b.request.method).toBe('GET');
    b.flush({ seuilJours: 30, nbADeclarer: 3, nbEnAlerte: 1, modeEssai: false });
  });

  it('GET /declarations/{id}/factures-proposees', () => {
    TestBed.inject(DeclarationService).proposees(ID_DECLARATION).subscribe();
    const r = http.expectOne(URL_PROPOSEES());
    expect(r.request.method).toBe('GET');
    r.flush(aDeclarer({ nbAutreBureau: 1 }));
  });

  it('POST /declarations/{id}/factures : corps {factureIds} seul, la déclaration à jour revient', () => {
    let reçu: unknown;
    TestBed.inject(DeclarationService).ajouter(ID_DECLARATION, [idFacture(1), idFacture(3)]).subscribe((d) => (reçu = d));
    const r = http.expectOne(URL_AJOUT());
    expect(r.request.method).toBe('POST');
    expect(r.request.body).toEqual({ factureIds: [idFacture(1), idFacture(3)] });
    r.flush(declarationDeuxFactures());
    expect(reçu).toEqual(declarationDeuxFactures());
  });

  it('POST /declarations/{id}/factures/{factureId}/retrait : un POST (aucun verbe DELETE), sans corps', () => {
    TestBed.inject(DeclarationService).retirer(ID_DECLARATION, idFacture(1)).subscribe();
    const r = http.expectOne(URL_RETRAIT(idFacture(1)));
    expect(r.request.method).toBe('POST');
    expect(r.request.body).toBeNull();
    r.flush(declaration());
  });

  it('les identifiants sont encodés dans l’adresse (jamais de concaténation brute)', () => {
    TestBed.inject(DeclarationService).lire('../audit').subscribe();
    const r = http.expectOne((q) => q.url.startsWith('/api/v1/declarations/'));
    expect(r.request.url).toBe('/api/v1/declarations/..%2Faudit');
    r.flush(declaration());
  });

  it('POST …/confirmation : un POST sans corps ; la déclaration confirmée revient avec son code DEC', () => {
    let reçu: unknown;
    TestBed.inject(DeclarationService).confirmer(ID_DECLARATION).subscribe((d) => (reçu = d));
    const r = http.expectOne(URL_CONFIRMATION());
    expect(r.request.method).toBe('POST');
    expect(r.request.body).toBeNull();
    r.flush(declarationConfirmee());
    expect((reçu as { codeAffiche: string }).codeAffiche).toBe('DEC/11/2026/001');
  });

  it('POST …/depot : corps {dateDepot} quand le kiné choisit un jour ; {} sinon (le serveur prend le jour du cabinet)', () => {
    const service = TestBed.inject(DeclarationService);
    service.deposer(ID_DECLARATION, '2026-11-27').subscribe();
    const a = http.expectOne(URL_DEPOT());
    expect(a.request.method).toBe('POST');
    expect(a.request.body).toEqual({ dateDepot: '2026-11-27' });
    a.flush(declarationDeposee());
    service.deposer(ID_DECLARATION).subscribe();
    const b = http.expectOne(URL_DEPOT());
    expect(b.request.body).toEqual({});
    b.flush(declarationDeposee());
  });

  it('POST …/cloture : un POST sans corps (la route est « cloture », pas « terminer »)', () => {
    TestBed.inject(DeclarationService).terminer(ID_DECLARATION).subscribe();
    const r = http.expectOne(URL_CLOTURE());
    expect(r.request.method).toBe('POST');
    expect(r.request.body).toBeNull();
    r.flush(declarationTerminee());
  });

  it('GET …/factures-imprimables et …/memoires-seances : lectures seules, aucun paramètre', () => {
    const service = TestBed.inject(DeclarationService);
    let f: unknown;
    let m: unknown;
    service.facturesImprimables(ID_DECLARATION).subscribe((x) => (f = x));
    service.memoires(ID_DECLARATION).subscribe((x) => (m = x));
    const a = http.expectOne(URL_FACTURES_IMPRIMABLES());
    const b = http.expectOne(URL_MEMOIRES());
    expect([a.request.method, b.request.method]).toEqual(['GET', 'GET']);
    a.flush({ declaration: declarationConfirmee(), factures: [] });
    b.flush({ declaration: declarationConfirmee(), memoires: [] });
    expect(f).toEqual({ declaration: declarationConfirmee(), factures: [] });
    expect(m).toEqual({ declaration: declarationConfirmee(), memoires: [] });
  });

  it('aucune méthode de suppression ni de fichier : les routes du contrat 0.13.0 seulement (« Générer fichier » n’a AUCUN appel, S7b)', () => {
    expect(Object.getOwnPropertyNames(DeclarationService.prototype).sort()).toEqual([
      'aDeclarer', 'ajouter', 'changerBureau', 'confirmer', 'constructor', 'creer', 'deposer', 'facturesImprimables', 'lire', 'lister', 'memoires', 'proposees', 'resume', 'retirer', 'terminer',
    ]);
    const source = readFileSync(join(process.cwd(), 'src/app/features/declaration/declaration.service.ts'), 'utf8');
    expect(source).not.toMatch(/\.delete\(|\.patch\(|\/fichier/);
  });
});
