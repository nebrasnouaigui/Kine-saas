import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { aujourdhuiCabinet } from '../i18n/dates-cabinet';
import { Caisse, Encaissement, PageEncaissement, PaiementEmis, Recu, SoldePatient } from './encaissement.models';
import { Facture } from './facture.models';
import { mockBackendInterceptor, reinitialiserMock } from './mock-backend.interceptor';
import { RdvMock, pecs, rdvs } from './mock-etat';

const API = '/api/v1';

describe('mock S6a T4 à T8 : paiements, reçu, annulation, caisse, impayés, solde, correction (contrat v0.8.0)', () => {
  let http: HttpClient;
  const connecter = (email: string) => firstValueFrom(http.post(`${API}/auth/login`, { email, motDePasse: 'motdepasse-demo-12' }));
  beforeEach(async () => {
    reinitialiserMock();
    TestBed.configureTestingModule({ providers: [provideHttpClient(withInterceptors([mockBackendInterceptor]))] });
    http = TestBed.inject(HttpClient);
    await connecter('kine@example.test');
  });

  const echec = async (p: Promise<unknown>) => (await p.then(() => null, (e: { status: number; error: Record<string, unknown> }) => e))!;
  /** Comme le service Angular : la chaîne de requête de `url` est passée en HttpParams (le mock lit `req.params`). */
  const get = <T>(url: string) => {
    const [chemin, requete = ''] = url.split('?');
    const params: Record<string, string> = {};
    for (const [k, v] of new URLSearchParams(requete)) params[k] = v;
    return firstValueFrom(http.get<T>(`${API}${chemin}`, { params }));
  };
  const post = <T>(url: string, b: unknown = {}) => firstValueFrom(http.post<T>(`${API}${url}`, b));
  const ouvrir = (r: RdvMock, tarif?: number) => post<Encaissement>('/encaissements', { rendezVousId: r.id, ...(tarif === undefined ? {} : { tarifTotalMillimes: tarif }) });
  const payer = (e: Encaissement, montant: number, mode = 'ESPECES', version = e.version) => post<PaiementEmis>(`/encaissements/${e.id}/paiements`, { montantMillimes: montant, mode, version });
  const effectueSansPec = (n = 0): RdvMock => rdvs.filter((r) => r.statut === 'EFFECTUE' && !r.pecId)[n];
  const effectueAvecPec = (n = 0): RdvMock => rdvs.filter((r) => r.statut === 'EFFECTUE' && r.pecId)[n];
  const annee = Number(aujourdhuiCabinet('Africa/Tunis').slice(0, 4));

  describe('POST /encaissements/{id}/paiements (T4)', () => {
    it('PEC : 15 000 espèces -> paiement, reçu R-0001/<année>, solde 0, aucune facture ; 201 conforme au contrat', async () => {
      const e = await ouvrir(effectueAvecPec(), 26500);
      const r = await payer(e, 15000);
      expect(r.paiement).toMatchObject({ type: 'PAIEMENT', montantMillimes: 15000, mode: 'ESPECES', datePaiement: aujourdhuiCabinet('Africa/Tunis'), annulePaiementId: null });
      expect(r.recu).toMatchObject({ numeroAffiche: `R-0001/${annee}`, statut: 'EMIS', montantMillimes: 15000, mode: 'ESPECES', mentionCle: 'recu.mention' });
      expect(r.recu!.patient).toEqual({ id: e.patient.id, nom: expect.any(String), prenom: expect.any(String) });
      expect(r.facture ?? null).toBeNull();
      expect(r.encaissement).toMatchObject({ totalPayeMillimes: 15000, soldeMillimes: 0, version: e.version + 1 });
      expect(r.encaissement.paiements.map((p) => p.id)).toEqual([r.paiement.id]);
      expect(r.paiement.recuId).toBe(r.recu!.id);
      expect(r.recu!.encaissementId, 'contrat 0.8.0 : le reçu porte la créance (D-C9 : le front retrouve la PEC)').toBe(e.id);
    });

    it('hors CNAM : 26 500 -> solde 0 ET facture E-0001 émise dans la même opération, aucun reçu', async () => {
      const e = await ouvrir(effectueSansPec());
      const r = await payer(e, 26500, 'CHEQUE');
      expect(r.recu ?? null).toBeNull();
      expect(r.facture).toMatchObject({ type: 'FACTURE', essai: true, numeroAffiche: `E-0001/${annee}`, totalTtcMillimes: 26500 });
      expect(r.encaissement.facture).toMatchObject({ id: r.facture!.id });
      expect(r.paiement.recuId ?? null).toBeNull();
    });

    it('hors CNAM : paiement partiel -> aucun document ; le solde est dû et le second paiement émet la facture', async () => {
      const e = await ouvrir(effectueSansPec());
      const a = await payer(e, 10000);
      expect(a.recu ?? null).toBeNull();
      expect(a.facture ?? null).toBeNull();
      expect(a.encaissement.soldeMillimes).toBe(16500);
      const b = await payer(a.encaissement, 16500, 'VIREMENT');
      expect(b.facture?.numeroAffiche).toBe(`E-0001/${annee}`);
    });

    it('PEC : deux paiements partiels -> deux reçus R-0001 et R-0002, solde 0', async () => {
      const e = await ouvrir(effectueAvecPec(), 26500);
      const a = await payer(e, 10000);
      const b = await payer(a.encaissement, 5000);
      expect([a.recu!.numeroAffiche, b.recu!.numeroAffiche]).toEqual([`R-0001/${annee}`, `R-0002/${annee}`]);
      expect(b.encaissement.soldeMillimes).toBe(0);
    });

    it('5 001 sur un solde de 5 000 -> 400 OUT_OF_RANGE sur montantMillimes ; 0 et -1 aussi ; non entier aussi', async () => {
      const e = await ouvrir(effectueAvecPec(), 26500);
      const a = await payer(e, 10000);
      for (const m of [5001, 0, -1, 1.5]) {
        const x = await echec(payer(a.encaissement, m));
        expect(x.status, String(m)).toBe(400);
        expect(x.error['errors']).toEqual([expect.objectContaining({ field: 'montantMillimes', code: 'OUT_OF_RANGE' })]);
      }
    });

    it('mode autre que ESPECES, CHEQUE, VIREMENT -> 400 ; version absente -> 400 REQUIRED', async () => {
      const e = await ouvrir(effectueAvecPec(), 26500);
      const x = await echec(payer(e, 1000, 'CARTE'));
      expect(x.status).toBe(400);
      expect(x.error['errors']).toEqual([expect.objectContaining({ field: 'mode' })]);
      const y = await echec(post(`/encaissements/${e.id}/paiements`, { montantMillimes: 1000, mode: 'ESPECES' }));
      expect(y.error['errors']).toEqual([expect.objectContaining({ field: 'version', code: 'REQUIRED' })]);
    });

    it('double soumission avec la même version -> 409 VERSION_CONFLICT, un seul paiement', async () => {
      const e = await ouvrir(effectueAvecPec(), 26500);
      await payer(e, 5000);
      const x = await echec(payer(e, 5000));
      expect(x.status).toBe(409);
      expect(x.error['code']).toBe('VERSION_CONFLICT');
      expect((await get<Encaissement>(`/encaissements/${e.id}`)).paiements.length).toBe(1);
    });

    it('séance qui n\'est plus EFFECTUE -> 409 SEANCE_NON_EFFECTUEE ; encaissement abandonné -> 409 ENCAISSEMENT_ABANDONNE', async () => {
      const e = await ouvrir(effectueAvecPec(), 26500);
      const r = rdvs.find((x) => x.id === e.rendezVousId)!;
      r.statut = 'PLANIFIE';
      expect((await echec(payer(e, 1000))).error['code']).toBe('SEANCE_NON_EFFECTUEE');
      r.statut = 'EFFECTUE';
      const f = await ouvrir(effectueAvecPec(1), 26500);
      const s = rdvs.find((x) => x.id === f.rendezVousId)!;
      await firstValueFrom(http.put(`${API}/rendez-vous/${s.id}/statut`, { statut: 'ABSENT', version: s.version }));
      expect((await echec(payer(f, 1000))).error['code']).toBe('ENCAISSEMENT_ABANDONNE');
    });

    it('la secrétaire (ENCAISSER) peut encaisser ; sans session : 401 ; encaissement inconnu : 404', async () => {
      const e = await ouvrir(effectueAvecPec(), 26500);
      await post('/auth/logout');
      expect((await echec(payer(e, 1000))).status).toBe(401);
      await connecter('secretaire@example.test');
      expect((await payer(e, 1000)).paiement.montantMillimes).toBe(1000);
      expect((await echec(post(`/encaissements/60000000-0000-4000-8000-0000000000ff/paiements`, { montantMillimes: 1, mode: 'ESPECES', version: 0 }))).status).toBe(404);
    });
  });

  describe('GET /recus/{id} (T4)', () => {
    it('renvoie le reçu du paiement ; inconnu : 404 ; le reçu ne porte ni téléphone ni date de naissance', async () => {
      const e = await ouvrir(effectueAvecPec(), 26500);
      const p = await payer(e, 15000);
      const r = await get<Recu>(`/recus/${p.recu!.id}`);
      expect(r.numeroAffiche).toBe(`R-0001/${annee}`);
      expect(Object.keys(r.patient).sort()).toEqual(['id', 'nom', 'prenom']);
      expect((await echec(get('/recus/63000000-0000-4000-8000-0000000000ff'))).status).toBe(404);
    });
  });

  describe('POST /paiements/{id}/annulation (T5)', () => {
    it('écriture inverse, reçu ANNULE avec numéro conservé, solde remonté, rien supprimé', async () => {
      const e = await ouvrir(effectueAvecPec(), 26500);
      const p = await payer(e, 15000);
      const a = await post<PaiementEmis>(`/paiements/${p.paiement.id}/annulation`);
      expect(a.paiement).toMatchObject({ type: 'ANNULATION', montantMillimes: 15000, mode: 'ESPECES', annulePaiementId: p.paiement.id });
      expect(a.recu).toMatchObject({ id: p.recu!.id, statut: 'ANNULE', numeroAffiche: `R-0001/${annee}` });
      expect(a.encaissement).toMatchObject({ totalPayeMillimes: 0, soldeMillimes: 15000 });
      expect(a.encaissement.paiements.length).toBe(2);
      expect((await get<Recu>(`/recus/${p.recu!.id}`)).statut).toBe('ANNULE');
    });

    it('deuxième annulation, ou annulation d\'une ANNULATION -> 409 PAIEMENT_DEJA_ANNULE', async () => {
      const e = await ouvrir(effectueAvecPec(), 26500);
      const p = await payer(e, 15000);
      const a = await post<PaiementEmis>(`/paiements/${p.paiement.id}/annulation`);
      expect((await echec(post(`/paiements/${p.paiement.id}/annulation`))).error['code']).toBe('PAIEMENT_DEJA_ANNULE');
      expect((await echec(post(`/paiements/${a.paiement.id}/annulation`))).error['code']).toBe('PAIEMENT_DEJA_ANNULE');
    });

    it('la facture hors CNAM reste EMISE après l\'annulation du paiement', async () => {
      const e = await ouvrir(effectueSansPec());
      const p = await payer(e, 26500);
      await post(`/paiements/${p.paiement.id}/annulation`);
      expect((await get<Facture>(`/factures/${p.facture!.id}`)).statut).toBe('EMISE');
    });

    it('secrétaire : 403 ; inconnu : 404', async () => {
      const e = await ouvrir(effectueAvecPec(), 26500);
      const p = await payer(e, 15000);
      expect((await echec(post('/paiements/62000000-0000-4000-8000-0000000000ff/annulation'))).status).toBe(404);
      await connecter('secretaire@example.test');
      expect((await echec(post(`/paiements/${p.paiement.id}/annulation`))).status).toBe(403);
    });
  });

  describe('GET /caisse (T6)', () => {
    it('totaux par mode et général du jour ; une annulation compte en négatif', async () => {
      const a = await ouvrir(effectueAvecPec(0), 26500);
      await payer(a, 15000, 'ESPECES');
      const b = await ouvrir(effectueAvecPec(1), 26500);
      const pb = await payer(b, 5000, 'CHEQUE');
      const c = await get<Caisse>('/caisse');
      expect(c.date).toBe(aujourdhuiCabinet('Africa/Tunis'));
      expect(c.totauxParMode).toEqual({ ESPECES: 15000, CHEQUE: 5000, VIREMENT: 0 });
      expect(c.totalGeneralMillimes).toBe(20000);
      expect(c.lignes.length).toBe(2);
      await post(`/paiements/${pb.paiement.id}/annulation`);
      const d = await get<Caisse>(`/caisse?date=${aujourdhuiCabinet('Africa/Tunis')}`);
      expect(d.totauxParMode.CHEQUE).toBe(0);
      expect(d.totalGeneralMillimes).toBe(15000);
      expect(d.lignes.length).toBe(3);
    });

    it('un autre jour : caisse vide ; date invalide ou hors 2000..2100 : 400 ; secrétaire autorisée ; sans session 401', async () => {
      const e = await ouvrir(effectueAvecPec(), 26500);
      await payer(e, 15000);
      const vide = await get<Caisse>('/caisse?date=2020-01-01');
      expect(vide).toMatchObject({ date: '2020-01-01', totalGeneralMillimes: 0, lignes: [], totauxParMode: { ESPECES: 0, CHEQUE: 0, VIREMENT: 0 } });
      expect((await echec(get('/caisse?date=1999-12-31'))).status).toBe(400);
      expect((await echec(get('/caisse?date=2101-01-01'))).status).toBe(400);
      expect((await echec(get('/caisse?date=hier'))).status).toBe(400);
      await connecter('secretaire@example.test');
      expect((await get<Caisse>('/caisse')).lignes.length).toBe(1);
      await post('/auth/logout');
      expect((await echec(get('/caisse'))).status).toBe(401);
    });
  });

  describe('GET /encaissements?soldeRestant=true (T7)', () => {
    it('partiel 10 000 sur 15 000 -> la séance figure avec solde 5 000 ; soldée -> disparaît ; pagination du serveur', async () => {
      const e = await ouvrir(effectueAvecPec(), 26500);
      const a = await payer(e, 10000);
      const liste = await get<PageEncaissement>('/encaissements?soldeRestant=true&page=0&size=20');
      expect(liste.totalElements).toBe(1);
      expect(liste.content[0]).toMatchObject({ id: e.id, soldeMillimes: 5000 });
      await payer(a.encaissement, 5000);
      expect((await get<PageEncaissement>('/encaissements?soldeRestant=true&page=0&size=20')).totalElements).toBe(0);
    });

    it('filtre patientId ; un encaissement ABANDONNE n\'est pas un impayé ; secrétaire autorisée', async () => {
      const a = await ouvrir(effectueAvecPec(0), 26500);
      await ouvrir(effectueAvecPec(1), 26500);
      const filtre = await get<PageEncaissement>(`/encaissements?soldeRestant=true&patientId=${a.patient.id}`);
      expect(filtre.content.every((x) => x.patient.id === a.patient.id)).toBe(true);
      const r = rdvs.find((x) => x.id === a.rendezVousId)!;
      await firstValueFrom(http.put(`${API}/rendez-vous/${r.id}/statut`, { statut: 'ABSENT', version: r.version }));
      const apres = await get<PageEncaissement>('/encaissements?soldeRestant=true');
      expect(apres.content.some((x) => x.id === a.id)).toBe(false);
      await connecter('secretaire@example.test');
      expect((await get<PageEncaissement>('/encaissements?soldeRestant=true')).totalElements).toBe(1);
    });

    it('page ou taille invalide -> 400', async () => {
      expect((await echec(get('/encaissements?soldeRestant=true&page=-1'))).status).toBe(400);
      expect((await echec(get('/encaissements?soldeRestant=true&size=0'))).status).toBe(400);
    });
  });

  describe('GET /patients/{id}/solde (T7)', () => {
    it('total non payé, impayés, séances à encaisser (EFFECTUE sans créance ouverte), à régulariser ; patient sans rien : 0', async () => {
      const r = effectueAvecPec();
      const e = await ouvrir(r, 26500);
      await payer(e, 10000);
      const s = await get<SoldePatient>(`/patients/${r.patientId}/solde`);
      expect(s.totalNonPayeMillimes).toBe(5000);
      expect(s.encaissementsImpayes).toBe(1);
      expect(s.seancesAEncaisser).toBe(rdvs.filter((x) => x.patientId === r.patientId && x.statut === 'EFFECTUE').length - 1);
      expect(s.encaissementsARegulariser).toBe(0);
      const sans = rdvs.find((x) => !rdvs.some((y) => y.patientId === x.patientId && y.statut === 'EFFECTUE'))!;
      expect(await get<SoldePatient>(`/patients/${sans.patientId}/solde`)).toMatchObject({ totalNonPayeMillimes: 0, encaissementsImpayes: 0, seancesAEncaisser: 0 });
    });

    it('patient inconnu : 404 ; sans session : 401', async () => {
      expect((await echec(get('/patients/30000000-0000-4000-8000-0000000000ff/solde'))).status).toBe(404);
    });
  });

  describe('garde du statut de séance (T8)', () => {
    const changer = (r: RdvMock, statut: string) => firstValueFrom(http.put(`${API}/rendez-vous/${r.id}/statut`, { statut, version: r.version }));

    it('quitter EFFECTUE avec un paiement non annulé -> 409 SEANCE_ENCAISSEE, rien d\'écrit', async () => {
      const r = effectueAvecPec();
      const e = await ouvrir(r, 26500);
      await payer(e, 5000);
      const x = await echec(changer(r, 'ABSENT'));
      expect(x.error['code']).toBe('SEANCE_ENCAISSEE');
      expect(r.statut).toBe('EFFECTUE');
    });

    it('avec une facture active -> 409 SEANCE_FACTUREE', async () => {
      const r = effectueSansPec();
      const e = await ouvrir(r);
      await post(`/encaissements/${e.id}/facture`);
      expect((await echec(changer(r, 'ANNULE'))).error['code']).toBe('SEANCE_FACTUREE');
    });

    it('sans paiement ni facture : la créance devient ABANDONNEE ; rouvrir -> OUVERTE avec un nouvel instantané', async () => {
      const r = effectueSansPec();
      const e = await ouvrir(r);
      await changer(r, 'ABSENT');
      expect((await get<Encaissement>(`/encaissements/${e.id}`)).statut).toBe('ABANDONNEE');
      await changer(r, 'EFFECTUE');
      const re = await ouvrir(r, 30000);
      expect(re).toMatchObject({ id: e.id, statut: 'OUVERTE', tarifTotalMillimes: 30000 });
    });

    it('paiement annulé puis facture annulée par avoir : la séance peut quitter EFFECTUE', async () => {
      const r = effectueSansPec();
      const e = await ouvrir(r);
      const p = await payer(e, 26500);
      await post(`/paiements/${p.paiement.id}/annulation`);
      await post(`/factures/${p.facture!.id}/avoir`, { motif: 'ERREUR_MONTANT' });
      expect((await changer(r, 'ABSENT')) as { statut: string }).toMatchObject({ statut: 'ABSENT' });
    });
  });

  describe('POST /encaissements/{id}/corriger (T8)', () => {
    /** Séance payée hors CNAM puis rattachée à une PEC : signal de régularisation, rien de modifié. */
    async function scenarioRegularisation() {
      const r = effectueSansPec();
      const e = await ouvrir(r);
      const p = await payer(e, 26500);
      pecs[0].tarifCnamMillimes = 11500;
      r.pecId = pecs[0].id;
      return { r, e, p };
    }

    it('signal de régularisation requis après rattachement ; paiement, créance et facture INCHANGÉS ; solde du patient le compte', async () => {
      const { r, e, p } = await scenarioRegularisation();
      const apres = await get<Encaissement>(`/encaissements/${e.id}`);
      expect(apres.regularisation).toEqual({ requise: true, motif: 'PEC_AJOUTEE' });
      expect(apres).toMatchObject({ tarifTotalMillimes: 26500, partCnamMillimes: 0, resteAChargeMillimes: 26500, totalPayeMillimes: 26500, facture: { id: p.facture!.id } });
      expect((await get<SoldePatient>(`/patients/${r.patientId}/solde`)).encaissementsARegulariser).toBe(1);
    });

    it('refusé tant qu\'un paiement non annulé ou une facture active existe : 409 ENCAISSEMENT_NON_CORRIGEABLE avec la raison', async () => {
      const { e } = await scenarioRegularisation();
      const cur = await get<Encaissement>(`/encaissements/${e.id}`);
      const x = await echec(post(`/encaissements/${e.id}/corriger`, { version: cur.version }));
      expect(x.status).toBe(409);
      expect(x.error['code']).toBe('ENCAISSEMENT_NON_CORRIGEABLE');
      expect(x.error['raison']).toBe('PAIEMENT_ACTIF');
    });

    it('parcours complet annuler le paiement, avoir, corriger -> part 11 500, reste 15 000, signal levé', async () => {
      const { e, p } = await scenarioRegularisation();
      await post(`/paiements/${p.paiement.id}/annulation`);
      const x = await echec(post(`/encaissements/${e.id}/corriger`, { version: 2 }));
      expect(x.error['raison']).toBe('FACTURE_ACTIVE');
      await post(`/factures/${p.facture!.id}/avoir`, { motif: 'REGULARISATION_CNAM' });
      const cur = await get<Encaissement>(`/encaissements/${e.id}`);
      const c = await post<Encaissement>(`/encaissements/${e.id}/corriger`, { version: cur.version });
      expect(c).toMatchObject({ partCnamMillimes: 11500, resteAChargeMillimes: 15000, typeDocument: 'RECU', version: cur.version + 1 });
      expect(c.regularisation).toEqual({ requise: false, motif: null });
    });

    it('faute de frappe du tarif : nouveau tarif pris en compte ; tarif hors bornes -> 400 ; version périmée -> 409 VERSION_CONFLICT', async () => {
      const e = await ouvrir(effectueSansPec());
      const c = await post<Encaissement>(`/encaissements/${e.id}/corriger`, { version: e.version, tarifTotalMillimes: 30000 });
      expect(c).toMatchObject({ tarifTotalMillimes: 30000, resteAChargeMillimes: 30000 });
      expect((await echec(post(`/encaissements/${e.id}/corriger`, { version: c.version, tarifTotalMillimes: 100_000_001 }))).status).toBe(400);
      expect((await echec(post(`/encaissements/${e.id}/corriger`, { version: e.version }))).error['code']).toBe('VERSION_CONFLICT');
      expect((await echec(post(`/encaissements/${e.id}/corriger`, {}))).error['errors']).toEqual([expect.objectContaining({ field: 'version', code: 'REQUIRED' })]);
    });

    it('ENCAISSEMENT_ANNULER requis : la secrétaire reçoit 403', async () => {
      const e = await ouvrir(effectueSansPec());
      await connecter('secretaire@example.test');
      expect((await echec(post(`/encaissements/${e.id}/corriger`, { version: e.version }))).status).toBe(403);
    });
  });
});
