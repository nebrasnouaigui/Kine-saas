import { HttpClient, HttpParams, provideHttpClient, withInterceptors } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { ajouterJours, aujourdhuiCabinet, lundiDe } from '../i18n/dates-cabinet';
import { RendezVous, SerieCreee, SerieResume } from './agenda.models';
import { mockBackendInterceptor, reinitialiserMock } from './mock-backend.interceptor';
import { definirPraticiensMock } from './mock-agenda';
import { CentreCnam } from './referentiel.models';
import { Pec, PagePecResume, PecPreSaisie } from './pec.models';

const API = '/api/v1';
const TZ = 'Africa/Tunis';
const pid = (n: number) => `30000000-0000-4000-8000-${String(n).padStart(12, '0')}`;
const P01 = pid(1), P02 = pid(2), P03 = pid(3), P08 = pid(8), P09 = pid(9), P12 = pid(12), P19 = pid(19);

describe('mock S4 : PEC, référentiel des bureaux, rattachement (contrat v0.6.0)', () => {
  let http: HttpClient;
  const connecter = (email: string) => firstValueFrom(http.post(`${API}/auth/login`, { email, motDePasse: 'motdepasse-demo-12' }));
  beforeEach(async () => {
    reinitialiserMock();
    TestBed.configureTestingModule({ providers: [provideHttpClient(withInterceptors([mockBackendInterceptor]))] });
    http = TestBed.inject(HttpClient);
    await connecter('kine@example.test');
  });

  const echec = async (p: Promise<unknown>) => (await p.then(() => null, (e: { status: number; error: Record<string, unknown> }) => e))!;
  const get = <T>(url: string, q = '') => firstValueFrom(http.get<T>(`${API}${url}`, { params: new HttpParams({ fromString: q }) }));
  const post = <T>(url: string, b: unknown) => firstValueFrom(http.post<T>(`${API}${url}`, b));
  const put = <T>(url: string, b: unknown) => firstValueFrom(http.put<T>(`${API}${url}`, b));
  const lister = (patientId: string) => get<PagePecResume>('/pec', `patientId=${patientId}`);
  const creer = (o: Record<string, unknown> = {}) =>
    post<Pec>('/pec', { patientId: P12, bureauCnam: '13', annee: 2026, numeroOrdre: 21, nbPrescrites: 10, tarifCnamMillimes: 11500, affiliationRacine: '99000012', affiliationCle: '12', ...o });
  const accord = (p: Pec, decision: string, nb?: number) => post<Pec>(`/pec/${p.id}/accord`, { decision, nbAutorisees: nb, version: p.version });
  const lundi = (): string => ajouterJours(lundiDe(aujourdhuiCabinet(TZ)), 21);
  /** Série future PLANIFIE de n séances pour un patient (créneaux libres), éventuellement rattachée. */
  const serie = (patientId: string, nombre: number, extra: Record<string, unknown> = {}) =>
    post<SerieCreee>('/series', { patientId, nombre, joursSemaine: ['MONDAY'], heureDebut: '18:00', dateDebut: lundi(), ...extra });
  const effectuer = (r: RendezVous, confirmer?: boolean) =>
    put<RendezVous>(`/rendez-vous/${r.id}/statut`, { statut: 'EFFECTUE', version: r.version, ...(confirmer ? { confirmerHorsAccord: true } : {}) });

  it('GET /referentiels/centres-cnam : 57 bureaux triés par code, sans fax ni téléphone ; 13 = Ben Arous, 15 = Elmourouj', async () => {
    const l = await get<CentreCnam[]>('/referentiels/centres-cnam');
    expect(l.length).toBe(57);
    expect(l.map((c) => c.code)).toEqual([...l.map((c) => c.code)].sort());
    expect(l.find((c) => c.code === '13')?.nom).toBe('Ben Arous');
    expect(l.find((c) => c.code === '15')?.nom).toBe('Elmourouj');
    expect(l.every((c) => c.actif && /^\d{2}$/.test(c.code))).toBe(true);
    expect(Object.keys(l[0]).sort()).toEqual(['actif', 'code', 'codePostal', 'nom']);
  });

  it('le référentiel exige PRISE_EN_CHARGE_LIRE (401 sans session)', async () => {
    await firstValueFrom(http.post(`${API}/auth/logout`, {}));
    expect((await echec(get('/referentiels/centres-cnam'))).status).toBe(401);
  });

  it('S4-16 : un patient hors CNAM a une page vide et ses rendez-vous n’ont ni PEC ni hors accord', async () => {
    expect((await lister(P08)).content).toEqual([]);
    const l = await get<RendezVous[]>('/rendez-vous', `from=${ajouterJours(lundiDe(aujourdhuiCabinet(TZ)), -7)}&to=${ajouterJours(lundiDe(aujourdhuiCabinet(TZ)), 20)}&patientId=${P08}`);
    expect(l.length).toBeGreaterThan(0);
    expect(l.every((r) => !r.pec && r.horsAccord === false)).toBe(true);
  });

  it('D-26 : le patient d’un rendez-vous ne porte ni téléphone ni date de naissance', async () => {
    const l = await get<RendezVous[]>('/rendez-vous', `from=${ajouterJours(lundiDe(aujourdhuiCabinet(TZ)), -7)}&to=${ajouterJours(lundiDe(aujourdhuiCabinet(TZ)), 20)}`);
    expect(Object.keys(l[0].patient).sort()).toEqual(['consentementRecueilli', 'id', 'nom', 'prenom']);
  });

  it('pré-saisie : affiliation découpée, qualité ASSURE pour un principal, rien pour un ayant droit ; n’écrit rien', async () => {
    const principal = await get<PecPreSaisie>('/pec/pre-saisie', `patientId=${P12}`);
    expect(principal).toMatchObject({ affiliationRacine: '99000012', qualiteSuggeree: 'ASSURE', typeAssure: 'ASSURE_PRINCIPAL' });
    expect(principal.patient).toEqual({ id: P12, nom: 'Témoin', prenom: 'Bilel', consentementRecueilli: true });
    const ayantDroit = await get<PecPreSaisie>('/pec/pre-saisie', `patientId=${P02}`);
    expect(ayantDroit.qualiteSuggeree ?? null).toBeNull();
    const sans = await get<PecPreSaisie>('/pec/pre-saisie', `patientId=${pid(13)}`);
    expect(sans.affiliationRacine ?? null).toBeNull();
    expect((await get<PecPreSaisie>('/pec/pre-saisie', `patientId=${P03}`)).patient.consentementRecueilli).toBe(false);
    expect((await echec(get('/pec/pre-saisie', `patientId=${pid(99)}`))).status).toBe(404);
  });

  it('S4-1 : création => BROUILLON, EN_ATTENTE, 0 autorisée, restantes nul, code et nom du bureau', async () => {
    const p = await creer();
    expect(p).toMatchObject({ code: '13/2026/0021', bureauCnamNom: 'Ben Arous', statutCycle: 'BROUILLON', statutAccord: 'EN_ATTENTE', nbAutorisees: 0, avertissements: [] });
    expect(p.compteurs).toMatchObject({ faites: 0, restantes: null, aPlanifier: null, alerte: false });
    expect((await lister(P12)).content[0]).toMatchObject({ id: p.id, code: '13/2026/0021', bureauCnam: '13' });
    expect(JSON.stringify((await lister(P12)).content[0])).not.toContain('99000012');
  });

  it('S4-18 : un bureau hors liste (99) est accepté avec BUREAU_CNAM_INCONNU et un nom nul', async () => {
    const p = await creer({ bureauCnam: '99' });
    expect(p.bureauCnamNom ?? null).toBeNull();
    expect(p.avertissements).toEqual(['BUREAU_CNAM_INCONNU']);
  });

  it('validation : bureau vide, année et prescrites hors bornes, qualité inconnue', async () => {
    expect((await echec(creer({ bureauCnam: '' }))).error['errors']).toEqual([{ field: 'bureauCnam', code: 'REQUIRED', params: {} }]);
    expect((await echec(creer({ annee: 1999 }))).error['errors']).toEqual([{ field: 'annee', code: 'OUT_OF_RANGE', params: {} }]);
    expect((await echec(creer({ nbPrescrites: 201 }))).error['errors']).toEqual([{ field: 'nbPrescrites', code: 'OUT_OF_RANGE', params: {} }]);
    expect((await echec(creer({ qualite: 'ENFANT' }))).error['errors']).toEqual([{ field: 'qualite', code: 'INVALID_FORMAT', params: {} }]);
    expect((await creer({ qualite: 'CONJOINT' })).qualite).toBe('CONJOINT');
  });

  it('S4-11 : même code => 409 CODE_PEC_DEJA_UTILISE', async () => {
    await creer();
    const e = await echec(creer({ patientId: P01 }));
    expect(e.status).toBe(409);
    expect(e.error['code']).toBe('CODE_PEC_DEJA_UTILISE');
  });

  it('S4-14 : plusieurs praticiens, le kiné connecté est le responsable ; un responsable invalide => PRATICIEN_INVALIDE sur responsableId', async () => {
    definirPraticiensMock([{ id: '10000000-0000-4000-8000-000000000001', nom: 'Démo', prenom: 'Kiné' }, { id: '10000000-0000-4000-8000-0000000000a2', nom: 'Exemple', prenom: 'Sonia' }]);
    expect((await creer()).responsable.id).toBe('10000000-0000-4000-8000-000000000001');
    expect((await echec(creer({ numeroOrdre: 22, responsableId: '10000000-0000-4000-8000-0000000000ff' }))).error['errors']).toEqual([
      { field: 'responsableId', code: 'PRATICIEN_INVALIDE', params: {} },
    ]);
  });

  it('S4-2 : accord 8 sur 10 => REDUITE, restantes 8 ; REFUSEE => 0 autorisée ; ACCORDEE sans nombre => REQUIRED', async () => {
    const p = await creer();
    const a = await accord(p, 'ACCORDEE', 8);
    expect(a).toMatchObject({ statutAccord: 'REDUITE', nbAutorisees: 8, nbPrescrites: 10, version: p.version + 1 });
    expect(a.compteurs.restantes).toBe(8);
    expect((await accord(a, 'ACCORDEE', 10)).statutAccord).toBe('ACCORDEE');
    expect((await echec(accord(p, 'ACCORDEE'))).error['errors']).toEqual([{ field: 'nbAutorisees', code: 'REQUIRED', params: {} }]);
    const refusee = await accord(await get<Pec>(`/pec/${p.id}`), 'REFUSEE');
    expect(refusee.nbAutorisees).toBe(0);
    expect((await echec(accord({ ...refusee, version: 99 }, 'REFUSEE'))).error['code']).toBe('VERSION_CONFLICT');
  });

  it('S4-12 : confirmation sans accord reçu ; incomplète => PEC_INCOMPLETE ; REFUSEE => PEC_REFUSEE ; deux fois => TRANSITION_INTERDITE', async () => {
    const incomplet = await creer({ affiliationRacine: undefined, affiliationCle: undefined, tarifCnamMillimes: undefined, nbPrescrites: 0 });
    expect(incomplet.champsManquantsPourConfirmer).toEqual(['affiliationRacine', 'affiliationCle', 'nbPrescrites', 'tarifCnamMillimes']);
    const e = await echec(post(`/pec/${incomplet.id}/confirmation`, { version: incomplet.version }));
    expect(e.error['code']).toBe('PEC_INCOMPLETE');
    expect(e.error['champsManquants']).toEqual(['affiliationRacine', 'affiliationCle', 'nbPrescrites', 'tarifCnamMillimes']);
    const complet = await creer({ numeroOrdre: 22 });
    const c = await post<Pec>(`/pec/${complet.id}/confirmation`, { version: complet.version });
    expect(c).toMatchObject({ statutCycle: 'CONFIRMEE', statutAccord: 'EN_ATTENTE' });
    expect((await echec(post(`/pec/${c.id}/confirmation`, { version: c.version }))).error['code']).toBe('TRANSITION_INTERDITE');
    const refusee = await accord(await creer({ numeroOrdre: 23 }), 'REFUSEE');
    expect((await echec(post(`/pec/${refusee.id}/confirmation`, { version: refusee.version }))).error['code']).toBe('PEC_REFUSEE');
    const inconnu = await creer({ numeroOrdre: 24, bureauCnam: '99' });
    expect((await post<Pec>(`/pec/${inconnu.id}/confirmation`, { version: inconnu.version })).statutCycle).toBe('CONFIRMEE');
  });

  it('S4-12 : après confirmation, tarif et prescrites figés (PEC_FIGEE avec les champs), accord et autorisées libres ; réouverture', async () => {
    const base = await creer();
    const c = await post<Pec>(`/pec/${base.id}/confirmation`, { version: base.version });
    const e = await echec(put(`/pec/${c.id}`, { tarifCnamMillimes: 12000, nbPrescrites: 12, frequenceParSemaine: 2, version: c.version }));
    expect(e.error['code']).toBe('PEC_FIGEE');
    expect(e.error['champsManquants']).toEqual(['nbPrescrites', 'tarifCnamMillimes']);
    const libre = await put<Pec>(`/pec/${c.id}`, { frequenceParSemaine: 2, referenceOrdonnance: 'ORD-FICTIVE-2', version: c.version });
    expect(libre.frequenceParSemaine).toBe(2);
    const acc = await accord(libre, 'ACCORDEE', 8);
    expect(acc.statutCycle).toBe('CONFIRMEE');
    const ouverte = await post<Pec>(`/pec/${acc.id}/reouverture`, { version: acc.version });
    expect(ouverte.statutCycle).toBe('BROUILLON');
    expect((await echec(post(`/pec/${ouverte.id}/reouverture`, { version: ouverte.version }))).error['code']).toBe('TRANSITION_INTERDITE');
  });

  it('S4-17 : statutCycle est ignoré à l’écriture (DEPOSEE ne se pose pas depuis S4)', async () => {
    const p = await creer();
    expect((await put<Pec>(`/pec/${p.id}`, { statutCycle: 'DEPOSEE', version: p.version })).statutCycle).toBe('BROUILLON');
  });

  it('S4-3, S4-4, S4-5 : 8 autorisées, 3 faites et 4 planifiées => restantes 5, à planifier 1 ; alerte à 2 et pas à 3', async () => {
    const p = await accord(await creer({ patientId: P01, numeroOrdre: 25 }), 'ACCORDEE', 8);
    const s = await serie(P01, 7, { pecId: p.id });
    for (const r of s.rendezVous.slice(0, 3)) await effectuer(r);
    const lu = await get<Pec>(`/pec/${p.id}`);
    expect(lu.compteurs).toMatchObject({ faites: 3, planifiees: 4, restantes: 5, aPlanifier: 1, alerte: false });
    await effectuer(s.rendezVous[3]);
    expect((await get<Pec>(`/pec/${p.id}`)).compteurs).toMatchObject({ faites: 4, restantes: 4, alerte: false });
    await effectuer(s.rendezVous[4]);
    await effectuer(s.rendezVous[5]);
    expect((await get<Pec>(`/pec/${p.id}`)).compteurs).toMatchObject({ faites: 6, restantes: 2, alerte: true });
  });

  it('S4-6 : restantes 0 => 409 HORS_ACCORD_CONFIRMATION_REQUISE (nbHorsAccord 1, rien d’écrit) ; avec confirmation => horsAccord, faites inchangé', async () => {
    const p = await accord(await creer({ patientId: P01, numeroOrdre: 26 }), 'ACCORDEE', 1);
    const s = await serie(P01, 3, { pecId: p.id });
    await effectuer(s.rendezVous[0]);
    const e = await echec(effectuer(s.rendezVous[1]));
    expect(e.status).toBe(409);
    expect(e.error).toMatchObject({ code: 'HORS_ACCORD_CONFIRMATION_REQUISE', nbHorsAccord: 1 });
    expect((await get<Pec>(`/pec/${p.id}`)).compteurs).toMatchObject({ faites: 1, horsAccord: 0 });
    const r = await effectuer(s.rendezVous[1], true);
    expect(r.horsAccord).toBe(true);
    expect((await get<Pec>(`/pec/${p.id}`)).compteurs).toMatchObject({ faites: 1, horsAccord: 1, restantes: 0 });
    // S4-8 : corriger en ABSENT remet hors accord à faux et recalcule
    const abs = await put<RendezVous>(`/rendez-vous/${r.id}/statut`, { statut: 'ABSENT', version: r.version });
    expect(abs.horsAccord).toBe(false);
    expect((await get<Pec>(`/pec/${p.id}`)).compteurs).toMatchObject({ horsAccord: 0 });
  });

  it('S4-7 : accord en attente => EFFECTUE accepté sans confirmation, compté, signal sans accord (statutAccord EN_ATTENTE sur la PEC du rendez-vous)', async () => {
    const p = await creer({ patientId: P01, numeroOrdre: 27 });
    const s = await serie(P01, 2, { pecId: p.id });
    const r = await effectuer(s.rendezVous[0]);
    expect(r.horsAccord).toBe(false);
    expect(r.pec).toMatchObject({ statutAccord: 'EN_ATTENTE', restantes: null, alerte: false });
    expect((await get<Pec>(`/pec/${p.id}`)).compteurs.faites).toBe(1);
  });

  it('S4-19 : GET /series, rattacher une série déjà faite à une PEC EN_ATTENTE (jamais hors accord), puis accord et détachement', async () => {
    const series = await get<SerieResume[]>('/series', `patientId=${P09}`);
    expect(series).toHaveLength(1);
    expect(series[0]).toMatchObject({ nbRendezVous: 4, nbEffectues: 2, nbSansPec: 4, pecId: null });
    const e9 = (await lister(P09)).content[0];
    expect(e9).toMatchObject({ code: '14/2026/0001', bureauCnamNom: 'Hammem Lif', statutAccord: 'EN_ATTENTE' });
    expect(e9.compteurs).toMatchObject({ faites: 0, planifiees: 0 });
    const rattachee = await post<Pec>(`/pec/${e9.id}/rattachements`, { serieId: series[0].id });
    expect(rattachee.compteurs).toMatchObject({ faites: 2, planifiees: 2, horsAccord: 0, restantes: null });
    expect((await get<SerieResume[]>('/series', `patientId=${P09}`))[0]).toMatchObject({ pecId: e9.id, nbSansPec: 0 });
    const acc = await accord(rattachee, 'ACCORDEE', 4);
    expect(acc.compteurs).toMatchObject({ faites: 2, restantes: 2, alerte: true });
  });

  it('S4-19 : vrai dépassement => 409 avec nbHorsAccord, rien d’écrit ; confirmé => les dernières séances hors accord, faites inchangé', async () => {
    const s = await serie(P01, 4);
    for (const r of s.rendezVous) await effectuer(r);
    const p = await accord(await creer({ patientId: P01, numeroOrdre: 28 }), 'ACCORDEE', 2);
    const e = await echec(post(`/pec/${p.id}/rattachements`, { serieId: s.serieId }));
    expect(e.error).toMatchObject({ code: 'HORS_ACCORD_CONFIRMATION_REQUISE', nbHorsAccord: 2 });
    expect((await get<SerieResume[]>('/series', `patientId=${P01}`)).find((x) => x.id === s.serieId)?.nbSansPec).toBe(4);
    const ok = await post<Pec>(`/pec/${p.id}/rattachements`, { serieId: s.serieId, confirmerHorsAccord: true });
    expect(ok.compteurs).toMatchObject({ faites: 2, horsAccord: 2, restantes: 0 });
  });

  it('S4-19 : un rendez-vous se rattache puis se détache ; autre PEC => RDV_DEJA_RATTACHE ; autre patient => 400 pecId INVALID', async () => {
    const p = await accord(await creer({ patientId: P01, numeroOrdre: 29 }), 'ACCORDEE', 5);
    const q = await creer({ patientId: P01, numeroOrdre: 30 });
    const s = await serie(P01, 2);
    const r = s.rendezVous[0];
    const rat = await put<RendezVous>(`/rendez-vous/${r.id}/pec`, { pecId: p.id, version: r.version });
    expect(rat.pec?.id).toBe(p.id);
    expect((await echec(put(`/rendez-vous/${r.id}/pec`, { pecId: q.id, version: rat.version }))).error['code']).toBe('RDV_DEJA_RATTACHE');
    const autre = await creer({ patientId: P12, numeroOrdre: 31 });
    expect((await echec(put(`/rendez-vous/${s.rendezVous[1].id}/pec`, { pecId: autre.id, version: 0 }))).error['errors']).toEqual([
      { field: 'pecId', code: 'INVALID', params: {} },
    ]);
    const det = await put<RendezVous>(`/rendez-vous/${r.id}/pec`, { pecId: null, version: rat.version });
    expect(det.pec ?? null).toBeNull();
    expect(det.horsAccord).toBe(false);
  });

  it('permissions : la secrétaire lit les PEC mais ne peut ni créer, ni accorder, ni rattacher une série ; elle rattache un rendez-vous', async () => {
    const p = await creer({ patientId: P01, numeroOrdre: 32 });
    const s = await serie(P01, 1);
    await firstValueFrom(http.post(`${API}/auth/logout`, {}));
    await connecter('secretaire@example.test');
    expect((await lister(P01)).content.length).toBeGreaterThan(0);
    expect((await echec(creer({ numeroOrdre: 33 }))).status).toBe(403);
    expect((await echec(accord(p, 'REFUSEE'))).status).toBe(403);
    expect((await echec(post(`/pec/${p.id}/rattachements`, { serieId: s.serieId }))).status).toBe(403);
    expect((await put<RendezVous>(`/rendez-vous/${s.rendezVous[0].id}/pec`, { pecId: p.id, version: 0 })).pec?.id).toBe(p.id);
    expect((await get<CentreCnam[]>('/referentiels/centres-cnam')).length).toBe(57);
  });

  it('isolation : une PEC inconnue ou un patient archivé répond 404 ; GET /series d’un patient archivé : liste vide', async () => {
    expect((await echec(get('/pec/50000000-0000-4000-8000-0000000000ff'))).status).toBe(404);
    expect((await echec(creer({ patientId: P19 }))).status).toBe(404);
    expect(await get<SerieResume[]>('/series', `patientId=${P19}`)).toEqual([]);
  });

  it('jeu de démonstration : E1 (P01 REDUITE 8), E5 et E6 (P07, n° d’assuré distincts) et E9 (P09)', async () => {
    const e1 = (await lister(P01)).content[0];
    expect(e1).toMatchObject({ code: '13/2026/0001', statutAccord: 'REDUITE' });
    const p07 = (await lister(pid(7))).content;
    expect(p07.map((x) => x.code).sort()).toEqual(['85/2026/0001', '99/2026/0001']);
    const e6 = p07.find((x) => x.code.startsWith('99'))!;
    expect(e6.bureauCnamNom ?? null).toBeNull();
    const [d5, d6] = await Promise.all(p07.map((x) => get<Pec>(`/pec/${x.id}`)));
    expect(d5.affiliationRacine).not.toBe(d6.affiliationRacine);
  });
});
