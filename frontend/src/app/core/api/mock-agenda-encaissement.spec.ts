import { HttpClient, HttpParams, provideHttpClient, withInterceptors } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { RendezVous } from './agenda.models';
import { Encaissement, PaiementEmis } from './encaissement.models';
import { mockBackendInterceptor, reinitialiserMock } from './mock-backend.interceptor';
import { RdvMock, rdvs } from './mock-etat';

const API = '/api/v1';

/**
 * D-120 (contrat 0.10.0) : `RendezVous.encaissement` = { statut: AUCUN | PARTIEL | SOLDE, soldeMillimes } ou nul. La clé est toujours présente.
 * Nul : séance non effectuée, sans créance, ou créance abandonnée. Aucune autre clé (ni patient, ni mode, ni détail).
 */
describe('mock agenda : encaissement de la séance (D-120, contrat 0.10.0)', () => {
  let http: HttpClient;
  beforeEach(async () => {
    reinitialiserMock();
    TestBed.configureTestingModule({ providers: [provideHttpClient(withInterceptors([mockBackendInterceptor]))] });
    http = TestBed.inject(HttpClient);
    await firstValueFrom(http.post(`${API}/auth/login`, { email: 'kine@example.test', motDePasse: 'motdepasse-demo-12' }));
  });

  const post = <T>(url: string, b: unknown = {}) => firstValueFrom(http.post<T>(`${API}${url}`, b));
  const ouvrir = (r: RdvMock, tarif?: number) => post<Encaissement>('/encaissements', { rendezVousId: r.id, ...(tarif === undefined ? {} : { tarifTotalMillimes: tarif }) });
  const payer = (e: Encaissement, montant: number) => post<PaiementEmis>(`/encaissements/${e.id}/paiements`, { montantMillimes: montant, mode: 'ESPECES', version: e.version });
  const effectueSansPec = (): RdvMock => rdvs.filter((r) => r.statut === 'EFFECTUE' && !r.pecId)[0];
  const effectueAvecPec = (): RdvMock => rdvs.filter((r) => r.statut === 'EFFECTUE' && r.pecId)[0];
  const lire = async (r: RdvMock): Promise<RendezVous> => {
    const jour = new Date(r.debut).toISOString().slice(0, 10);
    const veille = new Date(r.debut - 86_400_000).toISOString().slice(0, 10);
    const liste = await firstValueFrom(http.get<RendezVous[]>(`${API}/rendez-vous`, { params: new HttpParams({ fromString: `from=${veille}&to=${jour}` }) }));
    return liste.find((x) => x.id === r.id)!;
  };

  it('la clé `encaissement` est TOUJOURS présente ; nulle sans créance ouverte (séance faite non encaissée, séance prévue)', async () => {
    const faite = await lire(effectueSansPec());
    expect(Object.keys(faite)).toContain('encaissement');
    expect(faite.encaissement).toBeNull();
    const prevue = rdvs.find((r) => r.statut === 'PLANIFIE')!;
    const lu = await lire(prevue);
    expect(Object.keys(lu)).toContain('encaissement');
    expect(lu.encaissement).toBeNull();
  });

  it('créance ouverte sans paiement : AUCUN avec le solde ; un paiement partiel : PARTIEL ; le solde payé : SOLDE à 0', async () => {
    const r = effectueSansPec();
    const e = await ouvrir(r, 26500);
    expect((await lire(r)).encaissement).toEqual({ statut: 'AUCUN', soldeMillimes: 26500 });
    const p1 = await payer(e, 10000);
    expect((await lire(r)).encaissement).toEqual({ statut: 'PARTIEL', soldeMillimes: 16500 });
    await payer(p1.encaissement, 16500);
    expect((await lire(r)).encaissement).toEqual({ statut: 'SOLDE', soldeMillimes: 0 });
  });

  it('reste à charge nul (la CNAM prend tout) : SOLDE, solde 0', async () => {
    const r = effectueAvecPec();
    await ouvrir(r, 11500); // tarif CNAM de la PEC du jeu fictif = 11 500
    expect((await lire(r)).encaissement).toEqual({ statut: 'SOLDE', soldeMillimes: 0 });
  });

  it('paiement annulé : le solde revient, le statut redevient AUCUN', async () => {
    const r = effectueSansPec();
    const e = await ouvrir(r, 26500);
    const p = await payer(e, 10000);
    await post(`/paiements/${p.paiement.id}/annulation`);
    expect((await lire(r)).encaissement).toEqual({ statut: 'AUCUN', soldeMillimes: 26500 });
  });

  it('créance abandonnée (la séance quitte EFFECTUE) : nul', async () => {
    const r = effectueSansPec();
    await ouvrir(r, 26500);
    await firstValueFrom(http.put(`${API}/rendez-vous/${r.id}/statut`, { statut: 'PLANIFIE', version: r.version }));
    const lu = await lire(r);
    expect(lu.statut).toBe('PLANIFIE');
    expect(lu.encaissement).toBeNull();
  });

  it('aucune autre clé que statut et soldeMillimes (ni patient, ni mode, ni détail de paiement)', async () => {
    const r = effectueSansPec();
    await ouvrir(r, 26500);
    expect(Object.keys((await lire(r)).encaissement!).sort()).toEqual(['soldeMillimes', 'statut']);
  });

  /** Trou révélé par le mutant M11 : une créance ABANDONNÉE (séance sortie d'EFFECTUE puis revenue) n'est pas exposée tant qu'elle n'est pas rouverte. */
  it('créance abandonnée, séance de nouveau faite : nul tant que l’encaissement n’est pas rouvert, puis AUCUN à la réouverture', async () => {
    const r = effectueSansPec();
    await ouvrir(r, 26500);
    const sortie = await firstValueFrom(http.put<RendezVous>(`${API}/rendez-vous/${r.id}/statut`, { statut: 'PLANIFIE', version: r.version }));
    await firstValueFrom(http.put(`${API}/rendez-vous/${r.id}/statut`, { statut: 'EFFECTUE', version: sortie.version }));
    const lu = await lire(r);
    expect(lu.statut).toBe('EFFECTUE');
    expect(lu.encaissement).toBeNull();
    await ouvrir(r, 26500);
    expect((await lire(r)).encaissement).toEqual({ statut: 'AUCUN', soldeMillimes: 26500 });
  });
});
