import { HttpClient, HttpParams, provideHttpClient, withInterceptors } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { mockBackendInterceptor, reinitialiserMock } from './mock-backend.interceptor';
import { creerPatientsMock } from './mock-patients';
import { PageAuditLog } from './models';
import { Consentement, PagePatientResume, Patient, PatientResume } from './patient.models';

const API = '/api/v1';
const ID = (n: number) => `30000000-0000-4000-8000-${String(n).padStart(12, '0')}`;
const corps = (o: Record<string, unknown> = {}) => ({ nom: 'Test', prenom: 'Fictif', telephone: '00 000 900', ...o });

describe('mock S2 : patients et consentement (contrat v0.3)', () => {
  let http: HttpClient;

  const connecter = (email: string) => firstValueFrom(http.post(`${API}/auth/login`, { email, motDePasse: 'motdepasse-demo-12' }));
  beforeEach(async () => {
    reinitialiserMock();
    TestBed.configureTestingModule({ providers: [provideHttpClient(withInterceptors([mockBackendInterceptor]))] });
    http = TestBed.inject(HttpClient);
    await connecter('secretaire@example.test');
  });

  const lister = (qs = 'page=0&size=100') => firstValueFrom(http.get<PagePatientResume>(`${API}/patients`, { params: new HttpParams({ fromString: qs }) }));
  const creer = (b: Record<string, unknown>, confirmer = false) =>
    firstValueFrom(http.post<Patient>(`${API}/patients`, b, { params: confirmer ? { confirmerDoublon: 'true' } : {} }));
  const lire = (id: string) => firstValueFrom(http.get<Patient>(`${API}/patients/${id}`));
  const echec = async (p: Promise<unknown>) => (await p.then(() => null, (e: { status: number; error: Record<string, unknown> }) => e))!;
  const err = (field: string, code: string) => ({ field, code, params: {} });

  it('20 patients fictifs déterministes ; P19 archivé absent des recherches', async () => {
    expect(creerPatientsMock().length).toBe(20);
    expect(JSON.stringify(creerPatientsMock())).toBe(JSON.stringify(creerPatientsMock()));
    const l = await lister();
    expect(l.totalElements).toBe(19);
    expect(l.content.some((p) => p.id === ID(19))).toBe(false);
  });

  it('jeu varié : avec et sans CNAM, consentements donnés et non donnés, fiches complètes et incomplètes', async () => {
    const tous = creerPatientsMock();
    expect(tous.filter((p) => p.numeroAffiliation).length).toBe(12);
    expect(tous.filter((p) => !p.numeroAffiliation && !p.typeAssure).length).toBe(8);
    expect(tous.filter((p) => p.typePiece === 'PASSEPORT').length).toBe(2);
    const l = await lister();
    expect(l.content.filter((p) => p.champsManquants.length > 0).map((p) => p.id).sort()).toEqual([ID(3), ID(11), ID(12), ID(13)]);
    expect(l.content.filter((p) => !p.consentementRecueilli).map((p) => p.id).sort()).toEqual([ID(10), ID(14), ID(3)].sort());
    expect(l.content.find((p) => p.id === ID(12))?.champsManquants).toEqual(['PRESCRIPTEUR_OU_PATHOLOGIE']);
    expect(l.content.find((p) => p.id === ID(13))?.champsManquants).toEqual(['PIECE_IDENTITE', 'PRESCRIPTEUR_OU_PATHOLOGIE']);
  });

  it('données manifestement fictives (pièces 0000xxxx / XX000xxx, affiliations 9900xxxx, téléphones 00 000 xxx)', () => {
    for (const p of creerPatientsMock()) {
      expect(p.telephone).toMatch(/^00 000 \d{3}$/);
      if (p.numeroPiece) expect(p.numeroPiece).toMatch(/^(0000\d{4}|XX000\d{3})$/);
      if (p.numeroAffiliation) expect(p.numeroAffiliation).toMatch(/^9900\d{4}$/);
    }
  });

  it('S2-3 : recherche insensible à la casse et aux accents, mots dans le désordre, nom arabe', async () => {
    expect((await lister('q=ben sal&page=0&size=20')).content.map((p) => p.id)).toEqual([ID(8)]);
    expect((await lister('q=BEN&page=0&size=20')).content.map((p) => p.id)).toEqual([ID(8)]);
    expect((await lister('q=salah ben&page=0&size=20')).content.map((p) => p.id)).toEqual([ID(8)]);
    expect((await lister('q=hedi&page=0&size=20')).content.map((p) => p.id)).toEqual([ID(15)]);
    expect((await lister(`q=${encodeURIComponent('سلمى')}&page=0&size=20`)).content.map((p) => p.id)).toEqual([ID(16)]);
    expect((await lister('q=zzzz&page=0&size=20')).totalElements).toBe(0);
  });

  it('pagination et validation des paramètres (400 par paramètre)', async () => {
    const p1 = await lister('page=1&size=5');
    expect(p1.content.length).toBe(5);
    expect(p1.totalElements).toBe(19);
    expect((await lister('page=3&size=5')).content.length).toBe(4);
    const e = await echec(lister('page=0&size=500'));
    expect(e.status).toBe(400);
    expect(e.error['errors']).toEqual([err('size', 'OUT_OF_RANGE')]);
  });

  it('recherche exacte par pièce (avec ou sans type) et par affiliation (famille entière)', async () => {
    expect((await lister('numeroPiece=00000008&page=0&size=20')).content.map((p) => p.id)).toEqual([ID(8)]);
    expect((await lister('numeroPiece=00000008&typePiece=PASSEPORT&page=0&size=20')).totalElements).toBe(0);
    expect((await lister('numeroAffiliation=99000001&page=0&size=20')).content.map((p) => p.id).sort()).toEqual([ID(1), ID(2), ID(3)]);
  });

  it('GET /patients/{id} : détail avec consentement ; 404 identique pour inconnu, archivé et identifiant illisible', async () => {
    const p = await lire(ID(1));
    expect(p.consentementRecueilli).toBe(true);
    expect(p.consentement?.versionTexte).toBe('2026-11-BROUILLON');
    expect(p.version).toBe(0);
    const a = await echec(lire(ID(19)));
    const b = await echec(lire('30000000-0000-4000-8000-0000000000ff'));
    const c = await echec(lire('pas-un-uuid'));
    for (const e of [a, b, c]) expect(e).toMatchObject({ status: 404, error: { code: 'RESSOURCE_INTROUVABLE' } });
    expect(a.error).toEqual(b.error);
  });

  it('S2-1 : création avec 3 champs seulement, hors CNAM, sans erreur ; fiche incomplète signalée', async () => {
    const p = await creer(corps());
    expect(p.numeroAffiliation).toBeNull();
    expect(p.typeAssure).toBeNull();
    expect(p.consentementRecueilli).toBe(false);
    expect(p.champsManquants).toEqual(['PIECE_IDENTITE', 'PRESCRIPTEUR_OU_PATHOLOGIE']);
    expect((await lister()).totalElements).toBe(20);
  });

  it('S2-11 : deux patients hors CNAM sans affiliation ne sont jamais en doublon', async () => {
    await creer(corps());
    await expect(creer(corps({ nom: 'Autre' }))).resolves.toBeTruthy();
  });

  it('S2-2 : 400 VALIDATION_ERROR, une erreur par champ', async () => {
    const e = await echec(creer({ nom: '', prenom: ' ', telephone: '', dateNaissance: '2999-01-01', pathologie: 'x'.repeat(501) }));
    expect(e.status).toBe(400);
    expect(e.error['code']).toBe('VALIDATION_ERROR');
    expect(e.error['errors']).toEqual(expect.arrayContaining([
      err('nom', 'REQUIRED'), err('prenom', 'REQUIRED'), err('telephone', 'REQUIRED'),
      err('dateNaissance', 'DATE_FUTURE'), err('pathologie', 'INVALID_LENGTH'),
    ]));
    const f = await echec(creer(corps({ telephone: 'abc' })));
    expect(f.error['errors']).toEqual([err('telephone', 'INVALID_FORMAT')]);
  });

  it('S2-12 : type sans numéro et numéro sans type refusés ; passeport accepté', async () => {
    expect((await echec(creer(corps({ typePiece: 'CIN' })))).error['errors']).toEqual([err('numeroPiece', 'REQUIRED')]);
    expect((await echec(creer(corps({ numeroPiece: '00000555' })))).error['errors']).toEqual([err('typePiece', 'REQUIRED')]);
    await expect(creer(corps({ typePiece: 'PASSEPORT', numeroPiece: 'XX000555' }))).resolves.toMatchObject({ typePiece: 'PASSEPORT' });
  });

  it('S2-5 : 409 DOUBLON_PATIENT champsEnDoublon PIECE avec le patient existant ; confirmerDoublon=true crée', async () => {
    const e = await echec(creer(corps({ typePiece: 'CIN', numeroPiece: '00000008' })));
    expect(e.status).toBe(409);
    expect(e.error['code']).toBe('DOUBLON_PATIENT');
    expect(e.error['champsEnDoublon']).toEqual(['PIECE']);
    expect((e.error['patientsExistants'] as PatientResume[]).map((p) => p.id)).toEqual([ID(8)]);
    await expect(creer(corps({ typePiece: 'CIN', numeroPiece: '00000008' }), true)).resolves.toBeTruthy();
  });

  it('S2-5 : CIN et passeport de même valeur ne sont pas en doublon', async () => {
    await expect(creer(corps({ typePiece: 'PASSEPORT', numeroPiece: '00000008' }))).resolves.toBeTruthy();
  });

  it('S2-9 : affiliation en doublon entre principaux ; ayant droit exempté ; pièce et affiliation ensemble', async () => {
    const e = await echec(creer(corps({ numeroAffiliation: '99000004', typeAssure: 'ASSURE_PRINCIPAL' })));
    expect(e.error['champsEnDoublon']).toEqual(['AFFILIATION']);
    await expect(creer(corps({ numeroAffiliation: '99000004', typeAssure: 'AYANT_DROIT' }))).resolves.toBeTruthy();
    const deux = await echec(creer(corps({ numeroAffiliation: '99000005', typeAssure: 'ASSURE_PRINCIPAL', typePiece: 'CIN', numeroPiece: '00000005' })));
    expect(deux.error['champsEnDoublon']).toEqual(['PIECE', 'AFFILIATION']);
  });

  it('S2-9 : un nouveau principal ne se compare qu’aux principaux (P02 et P03, ayants droit, ignorés)', async () => {
    const e = await echec(creer(corps({ numeroAffiliation: '99000001', typeAssure: 'ASSURE_PRINCIPAL' })));
    expect((e.error['patientsExistants'] as PatientResume[]).map((p) => p.id)).toEqual([ID(1)]);
  });

  it('PUT : version incorrecte 409 VERSION_CONFLICT ; succès incrémente la version ; doublon si la pièce change', async () => {
    const base = { ...(await lire(ID(1))) };
    const modif = (b: Record<string, unknown>, confirmer = false) =>
      firstValueFrom(http.put<Patient>(`${API}/patients/${ID(1)}`, b, { params: confirmer ? { confirmerDoublon: 'true' } : {} }));
    expect(await echec(modif({ ...base, version: 7 }))).toMatchObject({ status: 409, error: { code: 'VERSION_CONFLICT' } });
    const ok1 = await modif({ ...base, telephone: '00 000 777' });
    expect(ok1.version).toBe(1);
    expect(ok1.telephone).toBe('00 000 777');
    const dbl = await echec(modif({ ...base, version: 1, numeroPiece: '00000008' }));
    expect(dbl.error['champsEnDoublon']).toEqual(['PIECE']);
    await expect(modif({ ...base, version: 1, numeroPiece: '00000008' }, true)).resolves.toMatchObject({ version: 2 });
    expect((await echec(modif({ ...base, version: 2, nom: '' }))).status).toBe(400);
  });

  it('PUT sur un patient archivé ou inconnu : 404', async () => {
    const e = await echec(firstValueFrom(http.put(`${API}/patients/${ID(19)}`, { ...corps(), version: 0 })));
    expect(e.status).toBe(404);
  });

  it('S2-4 : donner puis retirer le consentement (historique conservé)', async () => {
    expect((await lire(ID(3))).consentementRecueilli).toBe(false);
    const c = await firstValueFrom(http.post<Consentement>(`${API}/patients/${ID(3)}/consentements`, { versionTexte: '2026-11-BROUILLON' }));
    expect(c.versionTexte).toBe('2026-11-BROUILLON');
    expect(c.recueilliParNom).toContain('Secrétaire');
    expect((await lire(ID(3))).consentementRecueilli).toBe(true);
    await firstValueFrom(http.delete(`${API}/patients/${ID(3)}/consentements/courant`));
    const apres = await lire(ID(3));
    expect(apres.consentementRecueilli).toBe(false);
    expect(apres.consentement?.retireLe).toBeTruthy();
    expect((await echec(firstValueFrom(http.delete(`${API}/patients/${ID(3)}/consentements/courant`)))).status).toBe(404);
    expect((await echec(firstValueFrom(http.post(`${API}/patients/${ID(3)}/consentements`, {})))).error['errors']).toEqual([err('versionTexte', 'REQUIRED')]);
    expect((await echec(firstValueFrom(http.post(`${API}/patients/${ID(19)}/consentements`, { versionTexte: 'v' })))).status).toBe(404);
  });

  it('consentement retiré renvoyé avec retireLe ; POST/DELETE ne changent pas la version ; PUT avec la même version passe', async () => {
    const avant = await lire(ID(14));
    expect(avant.consentementRecueilli).toBe(false);
    expect(avant.consentement?.retireLe).toBeTruthy();
    await firstValueFrom(http.post(`${API}/patients/${ID(14)}/consentements`, { versionTexte: 'v' }));
    await firstValueFrom(http.delete(`${API}/patients/${ID(14)}/consentements/courant`));
    const apres = await lire(ID(14));
    expect(apres.version).toBe(avant.version);
    expect(apres.consentement?.retireLe).toBeTruthy();
    await firstValueFrom(http.put(`${API}/patients/${ID(14)}`, { ...corps(), numeroPiece: '00000014', typePiece: 'CIN', numeroAffiliation: '99000014', typeAssure: 'ASSURE_PRINCIPAL', version: avant.version }));
  });

  it('409 CONSENTEMENT_DEJA_ACTIF si un consentement courant existe ; jamais de remplacement', async () => {
    const e = await echec(firstValueFrom(http.post(`${API}/patients/${ID(1)}/consentements`, { versionTexte: 'v' })));
    expect(e).toMatchObject({ status: 409, error: { code: 'CONSENTEMENT_DEJA_ACTIF' } });
    expect((await lire(ID(1))).consentement?.versionTexte).toBe('2026-11-BROUILLON');
  });

  it('401 sans session', async () => {
    await firstValueFrom(http.post(`${API}/auth/logout`, {}));
    expect((await echec(lister())).status).toBe(401);
  });

  it('S1-10 : la secrétaire reçoit 403 sur le journal', async () => {
    const e = await echec(firstValueFrom(http.get(`${API}/audit-logs`, { params: new HttpParams({ fromString: 'page=0&size=20' }) })));
    expect(e.status).toBe(403);
  });

  it('permissions du contrat S2 pour la secrétaire de démo (CONSENTEMENT_ECRIRE inclus)', async () => {
    const moi = await firstValueFrom(http.get<{ permissions: string[] }>(`${API}/auth/me`));
    expect(moi.permissions).toEqual(expect.arrayContaining(['PATIENT_LIRE', 'PATIENT_ECRIRE', 'CONSENTEMENT_ECRIRE']));
  });

  it('S2-6 et S1-8/9 : opérations auditées avec patientId ; nom résolu à la lecture du journal, null si archivé ; filtre patientId', async () => {
    await firstValueFrom(http.post(`${API}/auth/logout`, {}));
    await connecter('kine@example.test');
    await lire(ID(1));
    await lister('q=ben&page=0&size=20');
    const journal = (qs: string) => firstValueFrom(http.get<PageAuditLog>(`${API}/audit-logs`, { params: new HttpParams({ fromString: qs }) }));
    const j = await journal('page=0&size=100');
    const lecture = j.content.find((e) => e.action === 'READ_PATIENT' && e.patientId === ID(1))!;
    expect(lecture.ressourceLibelle).toBe('Fictif Amel');
    expect(j.content.some((e) => e.action === 'SEARCH_PATIENT')).toBe(true);
    expect(j.content.find((e) => e.patientId === ID(19))!.ressourceLibelle).toBeNull();
    const f = await journal(`page=0&size=100&patientId=${ID(19)}`);
    expect(f.content.length).toBeGreaterThan(0);
    expect(f.content.every((e) => e.patientId === ID(19))).toBe(true);
    const mauvais = await echec(journal('page=0&size=20&patientId=abc'));
    expect(mauvais.error['errors']).toEqual([{ field: 'patientId', code: 'INVALID_FORMAT' }]);
  });
});
