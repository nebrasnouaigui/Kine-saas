import { HttpClient, HttpParams, provideHttpClient, withInterceptors } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { ajouterJours, aujourdhuiCabinet, formaterHeure, jourDe, jourSemaine, lundiDe } from '../i18n/dates-cabinet';
import { JourFerie, ParametresCabinet, RendezVous, SerieCreee, SimulationSerie } from './agenda.models';
import { mockBackendInterceptor, reinitialiserMock } from './mock-backend.interceptor';
import { definirPraticiensMock } from './mock-agenda';

const API = '/api/v1';
const TZ = 'Africa/Tunis';
const P08 = '30000000-0000-4000-8000-000000000008';

describe('mock S3 : agenda, séries et paramètres du cabinet (contrat v0.5.0)', () => {
  let http: HttpClient;
  const connecter = (email: string) => firstValueFrom(http.post(`${API}/auth/login`, { email, motDePasse: 'motdepasse-demo-12' }));
  beforeEach(async () => {
    reinitialiserMock();
    TestBed.configureTestingModule({ providers: [provideHttpClient(withInterceptors([mockBackendInterceptor]))] });
    http = TestBed.inject(HttpClient);
    await connecter('secretaire@example.test');
  });

  const lundiProchain = (): string => ajouterJours(lundiDe(aujourdhuiCabinet(TZ)), 14);
  const lister = (from: string, to: string, extra = '') =>
    firstValueFrom(http.get<RendezVous[]>(`${API}/rendez-vous`, { params: new HttpParams({ fromString: `from=${from}&to=${to}${extra}` }) }));
  const echec = async (p: Promise<unknown>) => (await p.then(() => null, (e: { status: number; error: Record<string, unknown> }) => e))!;
  const serie = (o: Record<string, unknown> = {}) => ({
    patientId: P08, nombre: 4, joursSemaine: ['MONDAY', 'WEDNESDAY'], heureDebut: '12:00', dateDebut: lundiProchain(), ...o,
  });

  it('GET /cabinet/parametres : fuseau et durée par défaut', async () => {
    const p = await firstValueFrom(http.get<ParametresCabinet>(`${API}/cabinet/parametres`));
    expect(p).toEqual({
      fuseau: 'Africa/Tunis', dureeSeanceDefautMinutes: 30, tauxTvaBp: 700, tarifSeanceDefautMillimes: 26500,
      identifiantFiscal: '0000000/X/A/M/000', adresse: '1 rue Fictive, 1000 Tunis', facturationReelle: false, seuilAlerteDeclarationJours: 30,
    });
  });

  it('S6a PATCH /cabinet/parametres : TVA, tarif, identifiant fiscal, adresse ; bornes OUT_OF_RANGE ; facturationReelle jamais modifiable', async () => {
    await firstValueFrom(http.post(`${API}/auth/logout`, {}));
    await connecter('kine@example.test');
    const patch = (corps: Record<string, unknown>) => firstValueFrom(http.patch<ParametresCabinet>(`${API}/cabinet/parametres`, corps));
    for (const bp of [-1, 10001]) {
      expect((await echec(patch({ tauxTvaBp: bp }))).error['errors'], `tva ${bp}`).toEqual([{ field: 'tauxTvaBp', code: 'OUT_OF_RANGE', params: {} }]);
    }
    expect((await echec(patch({ tarifSeanceDefautMillimes: 0 }))).error['errors']).toEqual([{ field: 'tarifSeanceDefautMillimes', code: 'OUT_OF_RANGE', params: {} }]);
    expect((await echec(patch({ tarifSeanceDefautMillimes: 100000001 }))).error['errors']).toEqual([{ field: 'tarifSeanceDefautMillimes', code: 'OUT_OF_RANGE', params: {} }]);
    expect((await echec(patch({ tarifSeanceDefautMillimes: 12.5 }))).error['errors']).toEqual([{ field: 'tarifSeanceDefautMillimes', code: 'OUT_OF_RANGE', params: {} }]);
    expect((await patch({ tauxTvaBp: 0 })).tauxTvaBp).toBe(0);
    expect((await patch({ tauxTvaBp: 10000 })).tauxTvaBp).toBe(10000);
    const p = await patch({ tarifSeanceDefautMillimes: 30000, identifiantFiscal: 'ID-FICTIF', adresse: 'Rue fictive', facturationReelle: true });
    expect(p).toMatchObject({ tauxTvaBp: 10000, tarifSeanceDefautMillimes: 30000, identifiantFiscal: 'ID-FICTIF', adresse: 'Rue fictive', facturationReelle: false });
    expect((await firstValueFrom(http.get<ParametresCabinet>(`${API}/cabinet/parametres`))).tarifSeanceDefautMillimes).toBe(30000);
  });

  it('PATCH /cabinet/parametres : 403 pour la secrétaire, 200 pour le kiné, 400 hors bornes', async () => {
    expect((await echec(firstValueFrom(http.patch(`${API}/cabinet/parametres`, { dureeSeanceDefautMinutes: 20 })))).status).toBe(403);
    await firstValueFrom(http.post(`${API}/auth/logout`, {}));
    await connecter('kine@example.test');
    expect((await echec(firstValueFrom(http.patch(`${API}/cabinet/parametres`, { dureeSeanceDefautMinutes: 4 })))).error['errors']).toEqual([
      { field: 'dureeSeanceDefautMinutes', code: 'OUT_OF_RANGE', params: {} },
    ]);
    const p = await firstValueFrom(http.patch<ParametresCabinet>(`${API}/cabinet/parametres`, { dureeSeanceDefautMinutes: 20 }));
    expect(p.dureeSeanceDefautMinutes).toBe(20);
  });

  it('GET /praticiens : un seul KINE actif par défaut', async () => {
    expect((await firstValueFrom(http.get<unknown[]>(`${API}/praticiens`))).length).toBe(1);
  });

  it('GET /rendez-vous : trié, avec patient, praticien et dureeMinutes dérivée ; période > 31 jours refusée', async () => {
    const lundi = ajouterJours(lundiDe(aujourdhuiCabinet(TZ)), -7);
    const l = await lister(lundi, ajouterJours(lundi, 30));
    expect(l.length).toBeGreaterThan(10);
    expect(l.map((r) => r.debut)).toEqual([...l.map((r) => r.debut)].sort());
    expect(l[0].patient.id).toBeTruthy();
    expect(l[0].praticien.id).toBeTruthy();
    expect(l.some((r) => r.dureeMinutes === 45)).toBe(true);
    expect(l.some((r) => r.dureeMinutes === 90)).toBe(true);
    expect((await echec(lister(lundi, ajouterJours(lundi, 40)))).error['errors']).toEqual([{ field: 'to', code: 'OUT_OF_RANGE', params: {} }]);
  });

  it('inclureInactifs=false masque ABSENT et ANNULE', async () => {
    const lundi = ajouterJours(lundiDe(aujourdhuiCabinet(TZ)), 0);
    const tous = await lister(lundi, ajouterJours(lundi, 6));
    const actifs = await lister(lundi, ajouterJours(lundi, 6), '&inclureInactifs=false');
    expect(tous.some((r) => r.statut === 'ABSENT')).toBe(true);
    expect(actifs.some((r) => r.statut === 'ABSENT' || r.statut === 'ANNULE')).toBe(false);
  });

  it('simulation : durée par défaut du cabinet, heure locale, rien n\'est créé', async () => {
    const lundi = lundiProchain();
    const avant = (await lister(lundi, ajouterJours(lundi, 20))).length;
    const s = await firstValueFrom(http.post<SimulationSerie>(`${API}/series/simulation`, serie()));
    expect(s.dureeMinutes).toBe(30);
    expect(s.occurrences.length).toBe(4);
    expect(formaterHeure(s.occurrences[0].debut, TZ)).toBe('12:00');
    expect(jourSemaine(lundi)).toBe(0);
    expect((await lister(lundi, ajouterJours(lundi, 20))).length).toBe(avant);
  });

  it('S3-12 : durée de série explicite 45 ; durée hors bornes refusée par champ', async () => {
    const lundi = lundiProchain();
    const avant = (await lister(lundi, ajouterJours(lundi, 20))).length;
    const c = await firstValueFrom(http.post<SerieCreee>(`${API}/series`, serie({ dureeMinutes: 45 })));
    expect(c.dureeMinutes).toBe(45);
    expect(c.rendezVous.every((r) => r.dureeMinutes === 45 && r.statut === 'PLANIFIE')).toBe(true);
    for (const d of [0, 4, 481]) {
      expect((await echec(firstValueFrom(http.post(`${API}/series`, serie({ dureeMinutes: d }))))).error['errors']).toEqual([
        { field: 'dureeMinutes', code: 'OUT_OF_RANGE', params: {} },
      ]);
    }
    expect((await lister(lundi, ajouterJours(lundi, 20))).length).toBe(avant + 4);
  });

  it('S3-2 : conflit sur la durée réelle, REFUSER par défaut (409, rien créé), SAUTER crée les autres', async () => {
    const lundi = lundiProchain();
    await firstValueFrom(http.post(`${API}/series`, serie({ nombre: 2, joursSemaine: ['MONDAY'], heureDebut: '17:00' })));
    // même créneau de 45 min qui chevauche la séance de 17:00-17:30 le premier lundi
    const corps = serie({ nombre: 2, joursSemaine: ['MONDAY'], heureDebut: '17:15', dureeMinutes: 45, patientId: '30000000-0000-4000-8000-000000000009' });
    const sim = await firstValueFrom(http.post<SimulationSerie>(`${API}/series/simulation`, corps));
    expect(sim.nombreConflits).toBe(2);
    const refus = await echec(firstValueFrom(http.post(`${API}/series`, corps)));
    expect(refus.status).toBe(409);
    expect(refus.error['code']).toBe('CRENEAU_OCCUPE');
    expect((refus.error['conflits'] as unknown[]).length).toBe(2);
    const avant = (await lister(lundi, ajouterJours(lundi, 20))).length;
    const sautee = await firstValueFrom(http.post<SerieCreee>(`${API}/series`, { ...corps, heureDebut: '17:30', surConflit: 'SAUTER' }));
    expect(sautee.rendezVous.length).toBe(2); // adjacence 17:30 acceptée (S3-14)
    expect((await lister(lundi, ajouterJours(lundi, 20))).length).toBe(avant + 2);
  });

  it('S3-13 : PATCH durée seule garde le début ; allongement qui chevauche => 409 ; PATCH vide => 400 corps', async () => {
    const lundi = lundiProchain();
    const c = await firstValueFrom(http.post<SerieCreee>(`${API}/series`, serie({ nombre: 2, joursSemaine: ['MONDAY'], heureDebut: '18:00' })));
    const [r1, r2] = c.rendezVous;
    const modif = await firstValueFrom(http.patch<RendezVous>(`${API}/rendez-vous/${r1.id}`, { dureeMinutes: 60, version: r1.version }));
    expect(modif.debut).toBe(r1.debut);
    expect(modif.dureeMinutes).toBe(60);
    expect(modif.version).toBe(r1.version + 1);
    expect((await lister(lundi, ajouterJours(lundi, 20))).find((r) => r.id === r2.id)?.dureeMinutes).toBe(30);
    // 18:00 + 60 = 19:00 ; allonger le second du même jour (même praticien) à un créneau qui chevauche le premier
    const conflit = await echec(firstValueFrom(http.patch(`${API}/rendez-vous/${r2.id}`, { debut: r1.debut, version: r2.version })));
    expect(conflit.status).toBe(409);
    expect(conflit.error['code']).toBe('CRENEAU_OCCUPE');
    expect((await echec(firstValueFrom(http.patch(`${API}/rendez-vous/${r1.id}`, { version: modif.version })))).error['errors']).toEqual([
      { field: 'corps', code: 'REQUIRED', params: {} },
    ]);
    expect((await echec(firstValueFrom(http.patch(`${API}/rendez-vous/${r1.id}`, { dureeMinutes: 60, version: 0 })))).error['code']).toBe('VERSION_CONFLICT');
  });

  it('statut ABSENT libère le créneau ; retour à PLANIFIE sur créneau repris => 409', async () => {
    const lundi = lundiProchain();
    const a = (await firstValueFrom(http.post<SerieCreee>(`${API}/series`, serie({ nombre: 1, joursSemaine: ['MONDAY'], heureDebut: '19:00' })))).rendezVous[0];
    const absent = await firstValueFrom(http.put<RendezVous>(`${API}/rendez-vous/${a.id}/statut`, { statut: 'ABSENT', version: a.version }));
    expect(absent.statut).toBe('ABSENT');
    await firstValueFrom(http.post(`${API}/series`, serie({ nombre: 1, joursSemaine: ['MONDAY'], heureDebut: '19:00', patientId: '30000000-0000-4000-8000-000000000009' })));
    const retour = await echec(firstValueFrom(http.put(`${API}/rendez-vous/${a.id}/statut`, { statut: 'PLANIFIE', version: absent.version })));
    expect(retour.status).toBe(409);
    expect((await lister(lundi, ajouterJours(lundi, 3))).length).toBeGreaterThan(0);
  });

  it('praticien : id inconnu => 400 PRATICIEN_INVALIDE ; deux KINE sans id et secrétaire => 400 REQUIRED ; conflit par praticien', async () => {
    definirPraticiensMock([{ id: '10000000-0000-4000-8000-000000000001', nom: 'A', prenom: null }, { id: '10000000-0000-4000-8000-0000000000a2', nom: 'B', prenom: null }]);
    expect((await echec(firstValueFrom(http.post(`${API}/series/simulation`, serie({ praticienId: '10000000-0000-4000-8000-0000000000ff' }))))).error['errors'])
      .toEqual([{ field: 'praticienId', code: 'PRATICIEN_INVALIDE', params: {} }]);
    expect((await echec(firstValueFrom(http.post(`${API}/series/simulation`, serie())))).error['errors'])
      .toEqual([{ field: 'praticienId', code: 'REQUIRED', params: {} }]);
    const un = serie({ nombre: 1, joursSemaine: ['MONDAY'], heureDebut: '20:00' });
    await firstValueFrom(http.post(`${API}/series`, { ...un, praticienId: '10000000-0000-4000-8000-000000000001' }));
    const chezB = await firstValueFrom(http.post<SerieCreee>(`${API}/series`, { ...un, praticienId: '10000000-0000-4000-8000-0000000000a2' }));
    expect(chezB.rendezVous.length).toBe(1);
    const lundi = lundiProchain();
    const filtre = await lister(lundi, lundi, '&praticienId=10000000-0000-4000-8000-0000000000a2');
    expect(filtre.every((r) => r.praticien.id === '10000000-0000-4000-8000-0000000000a2')).toBe(true);
  });

  it('secrétaire sans AGENDA_ECRIRE : non couvert ici (permissions du kiné et de la secrétaire identiques) ; non authentifié => 401', async () => {
    await firstValueFrom(http.post(`${API}/auth/logout`, {}));
    expect((await echec(firstValueFrom(http.get(`${API}/rendez-vous?from=2026-12-07&to=2026-12-08`)))).status).toBe(401);
  });

  describe('S3b : jours fériés du cabinet (contrat v0.7.0)', () => {
    const URL = `${API}/cabinet/jours-feries`;
    const mercredi = (): string => ajouterJours(lundiProchain(), 2);
    const creer = (jour: string, libelle = 'Férié de test') => firstValueFrom(http.post<JourFerie>(URL, { jour, libelle }));
    const kine = async () => {
      await firstValueFrom(http.post(`${API}/auth/logout`, {}));
      await connecter('kine@example.test');
    };

    it('aucun jour férié préchargé ; lecture ouverte à la secrétaire (AGENDA_LIRE)', async () => {
      const l = await firstValueFrom(http.get<JourFerie[]>(URL, { params: new HttpParams({ fromString: 'from=2026-01-01&to=2026-12-31' }) }));
      expect(l).toEqual([]);
    });

    it('GET : période incohérente (from > to) ou de plus de 366 jours => 400 OUT_OF_RANGE sur to, comme le back', async () => {
      const lire = (q: string) => firstValueFrom(http.get<JourFerie[]>(URL, { params: new HttpParams({ fromString: q }) }));
      const attendu = [{ field: 'to', code: 'OUT_OF_RANGE', params: {} }];
      const inverse = await echec(lire('from=2026-12-31&to=2026-01-01'));
      expect(inverse.status).toBe(400);
      expect(inverse.error['errors']).toEqual(attendu);
      expect((await echec(lire('from=2026-01-01&to=2027-01-03'))).error['errors']).toEqual(attendu); // 367 jours
      expect(await lire('from=2026-01-01&to=2027-01-02')).toEqual([]); // 366 jours : accepté
      expect(await lire('from=2026-05-05&to=2026-05-05')).toEqual([]); // from = to : accepté
    });

    it('écriture : 403 pour la secrétaire (POST et DELETE)', async () => {
      expect((await echec(creer('2026-12-16'))).status).toBe(403);
      expect((await echec(firstValueFrom(http.delete(`${URL}/x`)))).status).toBe(403);
    });

    it('POST : 201, liste triée par date et bornée par from/to ; DELETE : 204 puis 404', async () => {
      await kine();
      const b = await creer('2026-12-20', 'B');
      await creer('2026-12-16', 'A');
      await creer('2027-03-01', 'Hors période');
      const l = await firstValueFrom(http.get<JourFerie[]>(URL, { params: new HttpParams({ fromString: 'from=2026-12-01&to=2026-12-31' }) }));
      expect(l.map((x) => x.libelle)).toEqual(['A', 'B']);
      await firstValueFrom(http.delete(`${URL}/${b.id}`));
      expect((await echec(firstValueFrom(http.delete(`${URL}/${b.id}`)))).status).toBe(404);
    });

    it('POST : doublon de date => 409 JOUR_FERIE_DEJA_EXISTANT ; validations par champ => 400', async () => {
      await kine();
      await creer('2026-12-16');
      expect((await echec(creer('2026-12-16'))).error['code']).toBe('JOUR_FERIE_DEJA_EXISTANT');
      const e = await echec(firstValueFrom(http.post(URL, { jour: 'demain', libelle: ' '.repeat(3) })));
      expect(e.error['errors']).toEqual([
        { field: 'jour', code: 'INVALID_FORMAT', params: {} }, { field: 'libelle', code: 'REQUIRED', params: {} },
      ]);
      expect((await echec(creer('2026-12-17', 'x'.repeat(81)))).error['errors']).toEqual([{ field: 'libelle', code: 'INVALID_LENGTH', params: {} }]);
      expect((await echec(creer('1999-12-17'))).error['errors']).toEqual([{ field: 'jour', code: 'OUT_OF_RANGE', params: {} }]);
    });

    it('exemple de référence : lun/mer/ven, 10 séances, férié le mercredi => 10 occurrences, mercredi sauté et listé, nombre conservé', async () => {
      await kine();
      await creer(mercredi(), 'Férié de test');
      const corps = serie({ nombre: 10, joursSemaine: ['MONDAY', 'WEDNESDAY', 'FRIDAY'], heureDebut: '09:00' });
      const sim = await firstValueFrom(http.post<SimulationSerie>(`${API}/series/simulation`, corps));
      expect(sim.occurrences.length).toBe(10);
      expect(sim.joursFeriesSautes).toEqual([{ jour: mercredi(), libelle: 'Férié de test' }]);
      expect(sim.nombreConflits).toBe(0);
      expect(sim.occurrences.some((o) => jourDe(o.debut, TZ) === mercredi())).toBe(false);
      const creee = await firstValueFrom(http.post<SerieCreee>(`${API}/series`, corps));
      expect(creee.rendezVous.length).toBe(10);
      expect(creee.joursFeriesSautes).toEqual([{ jour: mercredi(), libelle: 'Férié de test' }]);
      expect(creee.datesSautees).toEqual([]);
    });

    it('sauterJoursFeries false : séance posée le jour férié, joursFeriesSautes vide ; champ absent = vrai', async () => {
      await kine();
      await creer(mercredi());
      const corps = serie({ nombre: 1, joursSemaine: ['WEDNESDAY'], heureDebut: '09:00', dateDebut: mercredi() });
      const sans = await firstValueFrom(http.post<SimulationSerie>(`${API}/series/simulation`, { ...corps, sauterJoursFeries: false }));
      expect(sans.joursFeriesSautes).toEqual([]);
      expect(sans.occurrences.length).toBe(1);
      const avec = await firstValueFrom(http.post<SimulationSerie>(`${API}/series/simulation`, corps));
      expect(avec.joursFeriesSautes.length).toBe(1);
      expect(avec.occurrences[0].debut).not.toBe(sans.occurrences[0].debut); // décalé à la mercredi suivant
    });

    it('cabinet sans férié : joursFeriesSautes vide dans les deux réponses', async () => {
      const sim = await firstValueFrom(http.post<SimulationSerie>(`${API}/series/simulation`, serie()));
      expect(sim.joursFeriesSautes).toEqual([]);
      const creee = await firstValueFrom(http.post<SerieCreee>(`${API}/series`, serie({ heureDebut: '19:00' })));
      expect(creee.joursFeriesSautes).toEqual([]);
    });
  });
});
