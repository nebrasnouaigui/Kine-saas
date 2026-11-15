import { HttpClient, HttpParams, provideHttpClient, withInterceptors } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { creerDonneesMock } from './mock-data';
import { mockBackendInterceptor, reinitialiserMock } from './mock-backend.interceptor';
import { AuditLog, PageAuditLog, Utilisateur } from './models';

const API = '/api/v1';

describe('données du mock', () => {
  const d = creerDonneesMock(new Date('2026-11-15T12:00:00Z'));

  it('est déterministe', () => {
    expect(creerDonneesMock(new Date('2026-11-15T12:00:00Z'))).toEqual(d);
  });

  it('contient des utilisateurs variés avec les comptes historiques', () => {
    const u = d.comptes.map((c) => c.utilisateur);
    expect(u.map((x) => x.email)).toEqual(expect.arrayContaining(['kine@example.test', 'secretaire@example.test']));
    expect(u.filter((x) => x.role === 'SECRETAIRE' && x.actif).length).toBeGreaterThanOrEqual(3);
    expect(u.some((x) => !x.actif)).toBe(true);
    expect(u.some((x) => x.verrouilleJusqua && new Date(x.verrouilleJusqua).getTime() > new Date('2026-11-15T12:00:00Z').getTime())).toBe(true);
    expect(d.comptes.some((c) => c.doitChangerMotDePasse)).toBe(true);
    u.forEach((x) => expect(x.email.endsWith('@example.test')).toBe(true));
  });

  it('journal : 60 à 100 entrées sur 30 jours, IP fictives, triées, sans futur', () => {
    const now = new Date('2026-11-15T12:00:00Z').getTime();
    expect(d.journal.length).toBeGreaterThanOrEqual(60);
    expect(d.journal.length).toBeLessThanOrEqual(100);
    for (const e of d.journal) {
      expect(e.ip).toMatch(/^(192\.0\.2|198\.51\.100)\.\d+$/);
      const t = new Date(e.occurredAt).getTime();
      expect(t).toBeLessThanOrEqual(now);
      expect(t).toBeGreaterThan(now - 31 * 24 * 3600_000);
      if (e.ressourceType === 'UTILISATEUR') expect(e.ressourceLibelle).toBeTruthy();
    }
    const tri = [...d.journal].sort((a, b) => b.occurredAt.localeCompare(a.occurredAt));
    expect(d.journal).toEqual(tri);
    expect(new Set(d.journal.map((e) => e.id)).size).toBe(d.journal.length);
  });

  it('couvre toutes les actions utilisateur/auth', () => {
    const actions = new Set(d.journal.map((e) => e.action));
    for (const a of ['LOGIN', 'LOGIN_ECHEC', 'LOGOUT', 'COMPTE_VERROUILLE', 'CREATE_UTILISATEUR', 'UPDATE_UTILISATEUR', 'READ_AUDIT'])
      expect(actions.has(a as AuditLog['action'])).toBe(true);
  });
});

describe('mockBackendInterceptor', () => {
  let http: HttpClient;
  beforeEach(() => {
    reinitialiserMock();
    TestBed.configureTestingModule({ providers: [provideHttpClient(withInterceptors([mockBackendInterceptor]))] });
    http = TestBed.inject(HttpClient);
  });
  const login = (email = 'kine@example.test', motDePasse = 'motdepasse-demo-12') =>
    firstValueFrom(http.post(`${API}/auth/login`, { email, motDePasse }));
  const page = (qs: string) => firstValueFrom(http.get<PageAuditLog>(`${API}/audit-logs`, { params: new HttpParams({ fromString: qs }) }));

  it('conserve les comptes historiques et refuse désactivé/verrouillé', async () => {
    await expect(login()).resolves.toBeTruthy();
    await expect(login('secretaire@example.test')).resolves.toBeTruthy();
    await expect(login('yassine.factice@example.test')).rejects.toMatchObject({ status: 401 });
    await expect(login('amel.bidon@example.test')).rejects.toMatchObject({ status: 401 });
  });

  it('le compte à mot de passe temporaire doit le changer', async () => {
    const moi = (await login('nour.temporaire@example.test', 'motdepasse-temporaire-12')) as { doitChangerMotDePasse: boolean };
    expect(moi.doitChangerMotDePasse).toBe(true);
  });

  it('liste les utilisateurs variés', async () => {
    await login();
    const l = await firstValueFrom(http.get<Utilisateur[]>(`${API}/utilisateurs`));
    expect(l.length).toBeGreaterThanOrEqual(8);
  });

  it('pagination 20/50/100 et taille invalide refusée', async () => {
    await login();
    expect((await page('page=0&size=20')).content.length).toBe(20);
    expect((await page('page=0&size=50')).content.length).toBe(50);
    const p100 = await page('page=0&size=100');
    expect(p100.content.length).toBeGreaterThanOrEqual(60);
    expect(p100.totalElements).toBeGreaterThanOrEqual(60);
    await expect(page('page=0&size=7')).rejects.toMatchObject({ status: 400 });
  });

  it('filtre par action', async () => {
    await login();
    const r = await page('page=0&size=100&action=LOGIN_ECHEC');
    expect(r.totalElements).toBeGreaterThan(5);
    expect(r.content.every((e) => e.action === 'LOGIN_ECHEC')).toBe(true);
  });

  it('filtre par dates et from > to renvoie 400 OUT_OF_RANGE sur to', async () => {
    await login();
    const auj = new Date().toISOString().slice(0, 10);
    const tout = await page('page=0&size=100');
    const r = await page(`page=0&size=100&from=${auj}&to=${auj}`);
    expect(r.totalElements).toBeLessThan(tout.totalElements);
    expect(r.content.every((e) => e.occurredAt.startsWith(auj))).toBe(true);
    await expect(page('page=0&size=20&from=2026-11-10&to=2026-11-01')).rejects.toMatchObject({
      status: 400, error: { code: 'VALIDATION_ERROR', errors: [{ field: 'to', code: 'OUT_OF_RANGE' }] },
    });
  });
});
