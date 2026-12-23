import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { FacturationPec } from './facture-pec.models';
import { MemoireSeances } from './memoire.models';
import { mockBackendInterceptor, reinitialiserMock } from './mock-backend.interceptor';
import { PagePecResume } from './pec.models';

const API = '/api/v1';

describe('mock S6b lot 1 : mémoire de séances et aperçu de facturation (contrat 0.9.0)', () => {
  let http: HttpClient;
  const connecter = (email: string) => firstValueFrom(http.post(`${API}/auth/login`, { email, motDePasse: 'motdepasse-demo-12' }));
  beforeEach(async () => {
    localStorage.clear();
    sessionStorage.clear();
    reinitialiserMock();
    TestBed.configureTestingModule({ providers: [provideHttpClient(withInterceptors([mockBackendInterceptor]))] });
    http = TestBed.inject(HttpClient);
    await connecter('kine@example.test');
  });
  const get = <T>(url: string) => firstValueFrom(http.get<T>(`${API}${url}`));
  const echec = async (p: Promise<unknown>) => (await p.then(() => null, (e: { status: number; error: Record<string, unknown> }) => e))!;
  const pecs = async (cycle: string) => (await get<PagePecResume>(`/pec?statutCycle=${cycle}`)).content;

  it('mémoire : dates locales ascendantes, nombre = longueur de la liste, premières et dernières séances, aucune donnée d’assuré', async () => {
    const liste = [...(await pecs('CONFIRMEE')), ...(await pecs('BROUILLON'))];
    let vu = 0;
    for (const p of liste) {
      const m = await get<MemoireSeances>(`/pec/${p.id}/memoire-seances`);
      expect(m.pecCode).toBe(p.code);
      expect(m.nbSeances).toBe(m.seances.length);
      expect([...m.seances].sort()).toEqual(m.seances);
      expect(m.premiereSeance).toBe(m.seances[0] ?? null);
      expect(m.derniereSeance).toBe(m.seances[m.seances.length - 1] ?? null);
      expect(Object.keys(m).some((k) => /affiliation|assure|telephone|naissance/i.test(k))).toBe(false);
      if (m.nbSeances > 0) vu++;
    }
    expect(vu).toBeGreaterThan(0);
  });

  it('mémoire : PEC inconnue 404 ; secrétaire (sans MEMOIRE_SEANCES_LIRE) 403', async () => {
    expect((await echec(get(`/pec/50000000-0000-4000-8000-0000000fffff/memoire-seances`))).status).toBe(404);
    const [p] = await pecs('CONFIRMEE');
    await connecter('secretaire@example.test');
    expect((await echec(get(`/pec/${p.id}/memoire-seances`))).status).toBe(403);
  });

  it('aperçu : somme des lignes = total TTC ; HT + TVA = TTC (arrondi au millime, taux 7 %) ; compteurs lus de la PEC', async () => {
    const [p] = await pecs('CONFIRMEE');
    const f = await get<FacturationPec>(`/pec/${p.id}/facturation`);
    expect(f.seancesFacturables.reduce((n, l) => n + l.montantTtcMillimes, 0)).toBe(f.totalTtcMillimes);
    expect(f.totalHtMillimes + f.totalTvaMillimes).toBe(f.totalTtcMillimes);
    expect(f.totalHtMillimes).toBe(Math.round((f.totalTtcMillimes * 10000) / (10000 + f.tauxTvaBp)));
    expect(f.faites).toBe(p.compteurs.faites);
    expect(f.planifiees).toBe(p.compteurs.planifiees);
    expect(f.base).toBe('PART_CNAM');
  });

  it('aperçu : une PEC BROUILLON n’est pas générable (refus PEC_NON_CONFIRMEE)', async () => {
    const [p] = await pecs('BROUILLON');
    const f = await get<FacturationPec>(`/pec/${p.id}/facturation`);
    expect(f.generable).toBe(false);
    expect(f.refus).toBe('PEC_NON_CONFIRMEE');
  });

  it('aperçu : les séances au-delà de l’accord sont non facturables (AU_DELA_ACCORD) et hors du total', async () => {
    for (const p of [...(await pecs('CONFIRMEE')), ...(await pecs('BROUILLON'))]) {
      const f = await get<FacturationPec>(`/pec/${p.id}/facturation`);
      expect(f.seancesFacturables.length + f.seancesNonFacturables.length).toBe(p.compteurs.faites + p.compteurs.horsAccord);
      expect(f.seancesNonFacturables.filter((s) => s.raison === 'HORS_ACCORD').length).toBe(p.compteurs.horsAccord);
    }
  });

  it('aperçu : PEC inconnue 404 ; secrétaire (sans FACTURE_PEC_GERER) 403', async () => {
    expect((await echec(get(`/pec/50000000-0000-4000-8000-0000000fffff/facturation`))).status).toBe(404);
    const [p] = await pecs('CONFIRMEE');
    await connecter('secretaire@example.test');
    expect((await echec(get(`/pec/${p.id}/facturation`))).status).toBe(403);
  });
});
