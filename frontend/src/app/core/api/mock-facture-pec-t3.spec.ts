import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { FacturationPec, FacturePec } from './facture-pec.models';
import { mockBackendInterceptor, reinitialiserMock } from './mock-backend.interceptor';
import { pecs, rdvs } from './mock-etat';
import { PagePecResume } from './pec.models';

const API = '/api/v1';

describe('mock S6b lot 2 : génération, lecture, gardes et avoir de la facture CNAM (contrat 0.9.0)', () => {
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
  const post = <T>(url: string, corps: unknown) => firstValueFrom(http.post<T>(`${API}${url}`, corps, { observe: 'response' }));
  const put = <T>(url: string, corps: unknown) => firstValueFrom(http.put<T>(`${API}${url}`, corps));
  const echec = async (p: Promise<unknown>) => (await p.then(() => null, (e: { status: number; error: Record<string, unknown> }) => e))!;
  const pecsDe = async (cycle: string) => (await get<PagePecResume>(`/pec?statutCycle=${cycle}`)).content;

  /** Première PEC générable du jeu de démo avec son aperçu. */
  async function generable(): Promise<{ id: string; apercu: FacturationPec }> {
    for (const p of await pecsDe('CONFIRMEE')) {
      const apercu = await get<FacturationPec>(`/pec/${p.id}/facturation`);
      if (apercu.generable) return { id: p.id, apercu };
    }
    throw new Error('aucune PEC générable dans le jeu de démo');
  }
  const corpsDe = (a: FacturationPec) => ({ nbSeances: a.seancesFacturables.length, totalTtcMillimes: a.totalTtcMillimes });
  const generer = async (id: string, a: FacturationPec) => (await post<FacturePec>(`/pec/${id}/facture`, corpsDe(a))).body!;

  it('génère la facture d’essai : 201, E-0001/année, lignes et totaux de l’aperçu, HT + TVA = TTC, taux mémorisé, aucune donnée d’assuré', async () => {
    const { id, apercu } = await generable();
    const r = await post<FacturePec>(`/pec/${id}/facture`, corpsDe(apercu));
    const f = r.body!;
    expect(r.status).toBe(201);
    expect(f.type).toBe('FACTURE');
    expect(f.statut).toBe('EMISE');
    expect(f.essai).toBe(true);
    expect(f.numeroAffiche).toMatch(/^E-0001\/\d{4}$/);
    expect(apercu.essai).toBe(true);
    expect(f.essai).toBe(apercu.essai);
    expect(f.lignes).toEqual(apercu.seancesFacturables);
    expect(f.nbSeances).toBe(apercu.seancesFacturables.length);
    expect(f.totalTtcMillimes).toBe(apercu.totalTtcMillimes);
    expect(f.totalHtMillimes + f.totalTvaMillimes).toBe(f.totalTtcMillimes);
    expect(f.tauxTvaBp).toBe(700);
    expect(f.pecId).toBe(id);
    expect(f.pecCode).toBe(apercu.pecCode);
    expect(f.datePremiereSeance).toBe(apercu.seancesFacturables[0].dateSeance);
    expect(f.dateDerniereSeance).toBe(apercu.seancesFacturables[apercu.seancesFacturables.length - 1].dateSeance);
    expect(Object.keys(f).some((k) => /affiliation|assure|telephone|naissance/i.test(k))).toBe(false);
  });

  it('redemande idempotente : 200 et la MÊME facture, corps ignoré (même faux), aucun numéro consommé', async () => {
    const { id, apercu } = await generable();
    const premiere = await generer(id, apercu);
    const r = await post<FacturePec>(`/pec/${id}/facture`, { nbSeances: 1, totalTtcMillimes: 1 });
    expect(r.status).toBe(200);
    expect(r.body!.id).toBe(premiere.id);
    expect(r.body!.numeroAffiche).toBe(premiere.numeroAffiche);
    const avoir = (await post<FacturePec>(`/factures-pec/${premiere.id}/avoir`, { motif: 'ERREUR_MONTANT' })).body!;
    expect(avoir.numero).toBe(premiere.numero + 1); // la redemande n'a consommé aucun numéro
  });

  it('LISTE_SEANCES_CHANGEE : nombre ou total périmé donne 409, rien n’est écrit (aperçu sans facture active)', async () => {
    const { id, apercu } = await generable();
    const faux = await echec(post(`/pec/${id}/facture`, { ...corpsDe(apercu), nbSeances: apercu.seancesFacturables.length + 1 }));
    expect(faux.status).toBe(409);
    expect(faux.error['code']).toBe('LISTE_SEANCES_CHANGEE');
    const faux2 = await echec(post(`/pec/${id}/facture`, { ...corpsDe(apercu), totalTtcMillimes: apercu.totalTtcMillimes + 1 }));
    expect(faux2.error['code']).toBe('LISTE_SEANCES_CHANGEE');
    expect((await get<FacturationPec>(`/pec/${id}/facturation`)).factureActive).toBeNull();
  });

  it('refus : PEC BROUILLON = PEC_NON_CONFIRMEE ; accord EN_ATTENTE = ACCORD_REQUIS avec la raison ; corps invalide = 400', async () => {
    const [brouillon] = await pecsDe('BROUILLON');
    expect((await echec(post(`/pec/${brouillon.id}/facture`, { nbSeances: 1, totalTtcMillimes: 1000 }))).error['code']).toBe('PEC_NON_CONFIRMEE');
    const { id } = await generable();
    pecs.find((p) => p.id === id)!.statutAccord = 'EN_ATTENTE';
    const e = await echec(post(`/pec/${id}/facture`, { nbSeances: 1, totalTtcMillimes: 1000 }));
    expect(e.error['code']).toBe('ACCORD_REQUIS');
    expect(e.error['raison']).toBe('EN_ATTENTE');
    expect((await echec(post(`/pec/${id}/facture`, { nbSeances: 0, totalTtcMillimes: 1.5 }))).status).toBe(400);
  });

  it('lecture : GET /factures-pec/{id} 200, inconnue 404, ancienne route /factures/{id} 404 pour une facture CNAM', async () => {
    const { id, apercu } = await generable();
    const f = await generer(id, apercu);
    expect(await get<FacturePec>(`/factures-pec/${f.id}`)).toEqual(f);
    expect((await echec(get(`/factures-pec/64000000-0000-4000-8000-0000000fffff`))).status).toBe(404);
    expect((await echec(get(`/factures/${f.id}`))).status).toBe(404);
  });

  it('la secrétaire (sans FACTURE_PEC_GERER) reçoit 403 sur la génération, la lecture et l’avoir', async () => {
    const { id, apercu } = await generable();
    const f = await generer(id, apercu);
    await connecter('secretaire@example.test');
    expect((await echec(post(`/pec/${id}/facture`, corpsDe(apercu)))).status).toBe(403);
    expect((await echec(get(`/factures-pec/${f.id}`))).status).toBe(403);
    expect((await echec(post(`/factures-pec/${f.id}/avoir`, { motif: 'AUTRE' }))).status).toBe(403);
  });

  it('T4 : la facture active apparaît dans l’aperçu ; sortir une séance facturée d’EFFECTUE, la détacher ou rouvrir la PEC donne 409', async () => {
    const { id, apercu } = await generable();
    const f = await generer(id, apercu);
    const apres = await get<FacturationPec>(`/pec/${id}/facturation`);
    expect(apres.factureActive).toMatchObject({ id: f.id, numeroAffiche: f.numeroAffiche, essai: true, statut: 'EMISE' });
    const rdv = rdvs.find((r) => r.id === apercu.seancesFacturables[0].rendezVousId)!;
    expect((await echec(put(`/rendez-vous/${rdv.id}/statut`, { statut: 'ABSENT', version: rdv.version }))).error['code']).toBe('SEANCE_FACTUREE');
    expect((await echec(put(`/rendez-vous/${rdv.id}/pec`, { pecId: null, version: rdv.version }))).error['code']).toBe('SEANCE_FACTUREE');
    const pec = pecs.find((p) => p.id === id)!;
    expect((await echec(post(`/pec/${id}/reouverture`, { version: pec.version }))).error['code']).toBe('PEC_FACTUREE');
    expect(rdv.statut).toBe('EFFECTUE');
    expect(rdv.pecId).toBe(id);
  });

  it('T4 : une séance non facturée de la même PEC reste détachable (seule la facture verrouille)', async () => {
    const { id, apercu } = await generable();
    const horsFacture = rdvs.find((r) => r.pecId === id && !apercu.seancesFacturables.some((l) => l.rendezVousId === r.id))!;
    await generer(id, apercu);
    expect(horsFacture).toBeTruthy(); // le jeu de démo contient une séance de la PEC hors de la facture
    const r = await put<{ pec: unknown }>(`/rendez-vous/${horsFacture.id}/pec`, { pecId: null, version: horsFacture.version });
    expect(r.pec ?? null).toBeNull();
  });

  it('signaux : une séance devenue EFFECTUE après la facture donne SEANCES_NON_FACTUREES ; accord réduit sous les lignes donne ACCORD_REDUIT_APRES_FACTURE ; la facture ne change pas', async () => {
    const { id, apercu } = await generable();
    const f = await generer(id, apercu);
    const p = pecs.find((x) => x.id === id)!;
    const planifiee = rdvs.find((r) => r.pecId === id && r.statut === 'PLANIFIE');
    p.nbAutorisees += 1;
    if (planifiee) planifiee.statut = 'EFFECTUE';
    else rdvs.push({ ...rdvs.find((r) => r.pecId === id)!, id: '70000000-0000-4000-8000-0000000fff01', statut: 'EFFECTUE', debut: Date.now() + 1000, fin: Date.now() + 2000 });
    expect((await get<FacturationPec>(`/pec/${id}/facturation`)).signaux).toContain('SEANCES_NON_FACTUREES');
    p.nbAutorisees = 1;
    expect((await get<FacturationPec>(`/pec/${id}/facturation`)).signaux).toContain('ACCORD_REDUIT_APRES_FACTURE');
    expect(await get<FacturePec>(`/factures-pec/${f.id}`)).toEqual(f);
  });

  it('S6b-4 avoir : montants opposés, propre numéro, origine ANNULEE (numéro conservé), lignes vides, séances libérées, nouvelle facture avec un NOUVEAU numéro, réouverture permise', async () => {
    const { id, apercu } = await generable();
    const f = await generer(id, apercu);
    const r = await post<FacturePec>(`/factures-pec/${f.id}/avoir`, { motif: 'ERREUR_MONTANT' });
    const a = r.body!;
    expect(r.status).toBe(201);
    expect(a.type).toBe('AVOIR');
    expect(a.numero).toBe(f.numero + 1);
    expect(a.totalTtcMillimes).toBe(-f.totalTtcMillimes);
    expect(a.totalHtMillimes).toBe(-f.totalHtMillimes);
    expect(a.totalTvaMillimes).toBe(-f.totalTvaMillimes);
    expect(a.lignes).toEqual([]);
    expect(a.factureOrigineId).toBe(f.id);
    expect(a.factureOrigineNumeroAffiche).toBe(f.numeroAffiche);
    expect(a.motifAvoir).toBe('ERREUR_MONTANT');
    const origine = await get<FacturePec>(`/factures-pec/${f.id}`);
    expect(origine.statut).toBe('ANNULEE');
    expect(origine.numeroAffiche).toBe(f.numeroAffiche);
    expect((await get<FacturationPec>(`/pec/${id}/facturation`)).factureActive).toBeNull();
    const rdv = rdvs.find((x) => x.id === apercu.seancesFacturables[0].rendezVousId)!;
    expect((await put<{ statut: string }>(`/rendez-vous/${rdv.id}/statut`, { statut: 'ABSENT', version: rdv.version })).statut).toBe('ABSENT'); // libérée
    rdv.statut = 'EFFECTUE';
    const nouvelle = (await post<FacturePec>(`/pec/${id}/facture`, corpsDe(await get<FacturationPec>(`/pec/${id}/facturation`)))).body!;
    expect(nouvelle.id).not.toBe(f.id);
    expect(nouvelle.numero).toBe(a.numero + 1);
  });

  it('D-69 : Encaissement.factureCnam porte la facture CNAM ACTIVE de la séance, et redevient nul après l’avoir', async () => {
    const { id, apercu } = await generable();
    const f = await generer(id, apercu);
    const rdvId = apercu.seancesFacturables[0].rendezVousId;
    const enc = (await post<{ factureCnam: { id: string; numeroAffiche: string } | null }>(`/encaissements`, { rendezVousId: rdvId, tarifTotalMillimes: 26500 })).body!;
    expect(enc.factureCnam).toMatchObject({ id: f.id, numeroAffiche: f.numeroAffiche });
    await post(`/factures-pec/${f.id}/avoir`, { motif: 'AUTRE' });
    const apres = (await post<{ factureCnam: unknown }>(`/encaissements`, { rendezVousId: rdvId, tarifTotalMillimes: 26500 })).body!;
    expect(apres.factureCnam ?? null).toBeNull();
  });

  it('avoir : deuxième avoir ou avoir d’un avoir = FACTURE_DEJA_ANNULEE ; PEC déposée = PEC_VERROUILLEE ; motif manquant ou hors liste = 400', async () => {
    const { id, apercu } = await generable();
    const f = await generer(id, apercu);
    expect((await echec(post(`/factures-pec/${f.id}/avoir`, {}))).status).toBe(400);
    expect((await echec(post(`/factures-pec/${f.id}/avoir`, { motif: 'LIBRE' }))).status).toBe(400);
    pecs.find((p) => p.id === id)!.statutCycle = 'DEPOSEE';
    expect((await echec(post(`/factures-pec/${f.id}/avoir`, { motif: 'AUTRE' }))).error['code']).toBe('PEC_VERROUILLEE');
    pecs.find((p) => p.id === id)!.statutCycle = 'CONFIRMEE';
    const a = (await post<FacturePec>(`/factures-pec/${f.id}/avoir`, { motif: 'AUTRE' })).body!;
    expect((await echec(post(`/factures-pec/${f.id}/avoir`, { motif: 'AUTRE' }))).error['code']).toBe('FACTURE_DEJA_ANNULEE');
    expect((await echec(post(`/factures-pec/${a.id}/avoir`, { motif: 'AUTRE' }))).error['code']).toBe('FACTURE_DEJA_ANNULEE');
  });
});
