import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { Encaissement } from './encaissement.models';
import { Facture } from './facture.models';
import { ParametresCabinet } from './agenda.models';
import { mockBackendInterceptor, reinitialiserMock } from './mock-backend.interceptor';
import { PecMock, RdvMock, pecs, rdvs } from './mock-etat';
import { encaissementsMock } from './mock-encaissement';

const API = '/api/v1';

describe('mock S6a T2-T3 : encaissement, facture, avoir (contrat v0.8.0)', () => {
  let http: HttpClient;
  const connecter = (email: string) => firstValueFrom(http.post(`${API}/auth/login`, { email, motDePasse: 'motdepasse-demo-12' }));
  beforeEach(async () => {
    reinitialiserMock();
    TestBed.configureTestingModule({ providers: [provideHttpClient(withInterceptors([mockBackendInterceptor]))] });
    http = TestBed.inject(HttpClient);
    await connecter('kine@example.test');
  });

  const echec = async (p: Promise<unknown>) => (await p.then(() => null, (e: { status: number; error: Record<string, unknown> }) => e))!;
  const get = <T>(url: string) => firstValueFrom(http.get<T>(`${API}${url}`));
  const post = <T>(url: string, b: unknown = {}) => firstValueFrom(http.post<T>(`${API}${url}`, b));
  const patch = <T>(url: string, b: unknown) => firstValueFrom(http.patch<T>(`${API}${url}`, b));
  const ouvrir = (r: RdvMock, tarif?: number) => post<Encaissement>('/encaissements', { rendezVousId: r.id, ...(tarif === undefined ? {} : { tarifTotalMillimes: tarif }) });

  /** Séances EFFECTUE du jeu fictif : sans PEC (hors CNAM) et avec PEC. */
  const effectueSansPec = (n = 0): RdvMock => rdvs.filter((r) => r.statut === 'EFFECTUE' && !r.pecId)[n];
  const effectueAvecPec = (n = 0): RdvMock => rdvs.filter((r) => r.statut === 'EFFECTUE' && r.pecId)[n];
  const pecDe = (r: RdvMock): PecMock => pecs.find((p) => p.id === r.pecId)!;

  describe('droits', () => {
    it('sans session : 401 ; la secrétaire (ENCAISSER) ouvre et émet ; elle ne peut PAS faire d\'avoir (403)', async () => {
      const r = effectueSansPec();
      await post(`/auth/logout`);
      expect((await echec(ouvrir(r))).status).toBe(401);
      await connecter('secretaire@example.test');
      const e = await ouvrir(r);
      const f = await post<Facture>(`/encaissements/${e.id}/facture`);
      expect(f.type).toBe('FACTURE');
      expect((await echec(post(`/factures/${f.id}/avoir`, { motif: 'AUTRE' }))).status).toBe(403);
    });
  });

  describe('POST /encaissements (ouvrir)', () => {
    it('séance hors CNAM : tarif par défaut du cabinet (26 500), part 0, reste = tarif complet, document FACTURE, 201 conforme au contrat', async () => {
      const r = effectueSansPec();
      const e = await ouvrir(r);
      expect(e).toMatchObject({
        rendezVousId: r.id, pecId: null, horsAccord: false, tarifTotalMillimes: 26500, partCnamMillimes: 0, resteAChargeMillimes: 26500,
        totalPayeMillimes: 0, soldeMillimes: 26500, statut: 'OUVERTE', typeDocument: 'FACTURE', facture: null, paiements: [], avertissements: [],
        regularisation: { requise: false, motif: null }, version: 0,
      });
      expect(e.patient).toEqual({ id: r.patientId, nom: expect.any(String), prenom: expect.any(String) });
      expect(Object.keys(e.patient).sort()).toEqual(['id', 'nom', 'prenom']);
    });

    it('séance avec PEC (tarif CNAM 11 500) au tarif 26 500 : part 11 500, reste 15 000, document RECU', async () => {
      const r = effectueAvecPec();
      const e = await ouvrir(r, 26500);
      expect(e).toMatchObject({ pecId: r.pecId, partCnamMillimes: 11500, resteAChargeMillimes: 15000, soldeMillimes: 15000, typeDocument: 'RECU' });
    });

    it('PEC sans tarif CNAM : part 0, avertissement TARIF_PEC_MANQUANT, document RECU (jamais facturé « tout »)', async () => {
      const r = effectueAvecPec();
      pecDe(r).tarifCnamMillimes = null;
      const e = await ouvrir(r);
      expect(e).toMatchObject({ partCnamMillimes: 0, resteAChargeMillimes: 26500, typeDocument: 'RECU', avertissements: ['TARIF_PEC_MANQUANT'] });
    });

    it('séance hors accord : part 0, reste = tarif complet, document FACTURE', async () => {
      const r = effectueAvecPec();
      r.horsAccord = true;
      const e = await ouvrir(r);
      expect(e).toMatchObject({ horsAccord: true, partCnamMillimes: 0, resteAChargeMillimes: 26500, typeDocument: 'FACTURE' });
    });

    it('tarif total inférieur ou égal à la part CNAM : reste 0', async () => {
      const e = await ouvrir(effectueAvecPec(), 11500);
      expect(e.resteAChargeMillimes).toBe(0);
    });

    it('idempotent : une seconde ouverture renvoie le même encaissement (une seule ligne)', async () => {
      const r = effectueSansPec();
      const a = await ouvrir(r);
      const b = await ouvrir(r, 30000);
      expect(b.id).toBe(a.id);
      expect(b.tarifTotalMillimes).toBe(26500);
      expect(encaissementsMock.length).toBe(1);
    });

    it('séance non EFFECTUE : 409 SEANCE_NON_EFFECTUEE ; séance inconnue : 404', async () => {
      const planifie = rdvs.find((r) => r.statut === 'PLANIFIE')!;
      const e1 = await echec(ouvrir(planifie));
      expect(e1.status).toBe(409);
      expect(e1.error['code']).toBe('SEANCE_NON_EFFECTUEE');
      expect((await echec(post('/encaissements', { rendezVousId: '00000000-0000-4000-8000-0000000000ff' }))).status).toBe(404);
    });

    it('tarif 0, négatif ou décimal : 400 OUT_OF_RANGE sur tarifTotalMillimes ; rendezVousId absent : 400 REQUIRED', async () => {
      const r = effectueSansPec();
      for (const t of [0, -5, 12.5, 100000001]) {
        expect((await echec(ouvrir(r, t))).error['errors'], `${t}`).toEqual([{ field: 'tarifTotalMillimes', code: 'OUT_OF_RANGE', params: {} }]);
      }
      expect((await echec(post('/encaissements', {}))).error['errors']).toEqual([{ field: 'rendezVousId', code: 'REQUIRED', params: {} }]);
    });
  });

  describe('GET /encaissements/{id}', () => {
    it('relit l\'encaissement ouvert ; inconnu : 404', async () => {
      const e = await ouvrir(effectueSansPec());
      expect(await get<Encaissement>(`/encaissements/${e.id}`)).toEqual(e);
      expect((await echec(get(`/encaissements/00000000-0000-4000-8000-0000000000ff`))).status).toBe(404);
    });

    it('régularisation : la PEC rattachée APRÈS l\'ouverture lève le signal, sans modifier les montants figés', async () => {
      const r = effectueSansPec();
      const e = await ouvrir(r);
      r.pecId = pecs[0].id;
      const relu = await get<Encaissement>(`/encaissements/${e.id}`);
      expect(relu.regularisation).toEqual({ requise: true, motif: 'PEC_AJOUTEE' });
      expect(relu).toMatchObject({ partCnamMillimes: 0, resteAChargeMillimes: 26500, tarifTotalMillimes: 26500 });
    });

    it('régularisation : hors accord modifié après l\'ouverture', async () => {
      const r = effectueAvecPec();
      const e = await ouvrir(r);
      r.horsAccord = true;
      expect((await get<Encaissement>(`/encaissements/${e.id}`)).regularisation).toEqual({ requise: true, motif: 'HORS_ACCORD_MODIFIE' });
    });

    it('m-10 : séance hors accord, PEC changée ensuite : la PEC effective reste nulle, aucune régularisation (comme RegularisationCalcul)', async () => {
      const r = effectueAvecPec();
      r.horsAccord = true;
      const e = await ouvrir(r);
      r.pecId = pecs.find((p) => p.id !== r.pecId)?.id ?? null;
      expect((await get<Encaissement>(`/encaissements/${e.id}`)).regularisation).toEqual({ requise: false, motif: null });
    });

    it('m-10 : hors accord retiré, même PEC : la CNAM redevient débitrice (HORS_ACCORD_MODIFIE) ; puis PEC retirée : effective inchangée, rien à régulariser', async () => {
      const r = effectueAvecPec();
      r.horsAccord = true;
      const e = await ouvrir(r);
      r.horsAccord = false;
      expect((await get<Encaissement>(`/encaissements/${e.id}`)).regularisation).toEqual({ requise: true, motif: 'HORS_ACCORD_MODIFIE' });
      r.pecId = null;
      expect((await get<Encaissement>(`/encaissements/${e.id}`)).regularisation).toEqual({ requise: false, motif: null });
    });
  });

  describe('POST /encaissements/{id}/facture (mode essai)', () => {
    it('26 500 : MODE ESSAI (essai vrai), numéro E-0001/<année>, HT 24 766, TVA 1 734, TTC 26 500, taux 700 mémorisé, nom du client copié', async () => {
      const r = effectueSansPec();
      const e = await ouvrir(r);
      const f = await post<Facture>(`/encaissements/${e.id}/facture`);
      const annee = new Date().getFullYear();
      expect(f).toMatchObject({
        type: 'FACTURE', statut: 'EMISE', essai: true, annee, numero: 1, numeroAffiche: `E-0001/${annee}`, totalTtcMillimes: 26500, totalHtMillimes: 24766,
        totalTvaMillimes: 1734, tauxTvaBp: 700, encaissementId: e.id, patientId: r.patientId, factureOrigineId: null, motifAvoir: null,
        emetteurNom: expect.any(String), emetteurIdentifiantFiscal: '0000000/X/A/M/000', emetteurAdresse: '1 rue Fictive, 1000 Tunis',
      });
      expect(f.clientNom.length).toBeGreaterThan(1);
      expect(f.dateEmission).toMatch(/^\d{4}-\d{2}-\d{2}$/);
      expect(f.datePrestation).toMatch(/^\d{4}-\d{2}-\d{2}$/);
    });

    it('arrondi sur 11 500 : HT 10 748, TVA 752 ; HT + TVA = TTC', async () => {
      const e = await ouvrir(effectueSansPec(), 11500);
      const f = await post<Facture>(`/encaissements/${e.id}/facture`);
      expect([f.totalHtMillimes, f.totalTvaMillimes, f.totalTtcMillimes]).toEqual([10748, 752, 11500]);
    });

    it('idempotent : une redemande renvoie la même facture sans consommer de numéro', async () => {
      const e = await ouvrir(effectueSansPec());
      const a = await post<Facture>(`/encaissements/${e.id}/facture`);
      const b = await post<Facture>(`/encaissements/${e.id}/facture`);
      expect(b.id).toBe(a.id);
      const e2 = await ouvrir(effectueSansPec(1));
      expect((await post<Facture>(`/encaissements/${e2.id}/facture`)).numero).toBe(2);
    });

    it('l\'encaissement porte ensuite la référence de la facture (id, numéro affiché, statut, type, essai)', async () => {
      const e = await ouvrir(effectueSansPec());
      const f = await post<Facture>(`/encaissements/${e.id}/facture`);
      expect((await get<Encaissement>(`/encaissements/${e.id}`)).facture).toEqual({ id: f.id, numeroAffiche: f.numeroAffiche, statut: 'EMISE', type: 'FACTURE', essai: true });
    });

    it('le taux est celui du cabinet À L\'ÉMISSION : TVA changée à 0, la première facture reste inchangée', async () => {
      const e1 = await ouvrir(effectueSansPec());
      const f1 = await post<Facture>(`/encaissements/${e1.id}/facture`);
      await patch<ParametresCabinet>('/cabinet/parametres', { tauxTvaBp: 0 });
      const e2 = await ouvrir(effectueSansPec(1), 11500);
      const f2 = await post<Facture>(`/encaissements/${e2.id}/facture`);
      expect(f2).toMatchObject({ tauxTvaBp: 0, totalHtMillimes: 11500, totalTvaMillimes: 0 });
      expect(await get<Facture>(`/factures/${f1.id}`)).toEqual(f1);
    });

    it('document RECU (séance avec PEC) : 409 DOCUMENT_NON_FACTURABLE ; encaissement abandonné : 409 ENCAISSEMENT_ABANDONNE ; inconnu : 404', async () => {
      const e = await ouvrir(effectueAvecPec());
      const e1 = await echec(post(`/encaissements/${e.id}/facture`));
      expect([e1.status, e1.error['code']]).toEqual([409, 'DOCUMENT_NON_FACTURABLE']);
      const e2 = await ouvrir(effectueSansPec());
      encaissementsMock.find((x) => x.id === e2.id)!.statut = 'ABANDONNEE';
      expect((await echec(post(`/encaissements/${e2.id}/facture`))).error['code']).toBe('ENCAISSEMENT_ABANDONNE');
      expect((await echec(post(`/encaissements/00000000-0000-4000-8000-0000000000ff/facture`))).status).toBe(404);
    });
  });

  describe('GET /factures/{id} et avoir', () => {
    const emise = async (n = 0): Promise<Facture> => post<Facture>(`/encaissements/${(await ouvrir(effectueSansPec(n))).id}/facture`);

    it('GET relit la facture ; inconnue : 404', async () => {
      const f = await emise();
      expect(await get<Facture>(`/factures/${f.id}`)).toEqual(f);
      expect((await echec(get(`/factures/00000000-0000-4000-8000-0000000000ff`))).status).toBe(404);
    });

    it('avoir : 201, montants OPPOSÉS, propre numéro dans la même suite, motif, origine ; la facture passe ANNULEE et garde son numéro', async () => {
      const f = await emise();
      const a = await post<Facture>(`/factures/${f.id}/avoir`, { motif: 'ERREUR_MONTANT' });
      expect(a).toMatchObject({
        type: 'AVOIR', statut: 'EMISE', essai: true, numero: 2, numeroAffiche: expect.stringMatching(/^E-0002\//), factureOrigineId: f.id, motifAvoir: 'ERREUR_MONTANT',
        totalTtcMillimes: -26500, totalHtMillimes: -24766, totalTvaMillimes: -1734, tauxTvaBp: 700, clientNom: f.clientNom,
      });
      const origine = await get<Facture>(`/factures/${f.id}`);
      expect(origine).toMatchObject({ statut: 'ANNULEE', numero: 1, numeroAffiche: f.numeroAffiche, totalTtcMillimes: 26500 });
    });

    it('un deuxième avoir ou l\'avoir d\'un avoir : 409 FACTURE_DEJA_ANNULEE', async () => {
      const f = await emise();
      const a = await post<Facture>(`/factures/${f.id}/avoir`, { motif: 'AUTRE' });
      expect((await echec(post(`/factures/${f.id}/avoir`, { motif: 'AUTRE' }))).error['code']).toBe('FACTURE_DEJA_ANNULEE');
      expect((await echec(post(`/factures/${a.id}/avoir`, { motif: 'AUTRE' }))).error['code']).toBe('FACTURE_DEJA_ANNULEE');
    });

    it('motif absent ou hors liste : 400 sur motif', async () => {
      const f = await emise();
      expect((await echec(post(`/factures/${f.id}/avoir`, {}))).error['errors']).toEqual([{ field: 'motif', code: 'REQUIRED', params: {} }]);
      expect((await echec(post(`/factures/${f.id}/avoir`, { motif: 'PAS_DANS_LA_LISTE' }))).error['errors']).toEqual([{ field: 'motif', code: 'INVALID', params: {} }]);
    });

    it('après un avoir, une nouvelle facture de la même séance reçoit un NOUVEAU numéro (3) et l\'encaissement la référence', async () => {
      const r = effectueSansPec();
      const e = await ouvrir(r);
      const f = await post<Facture>(`/encaissements/${e.id}/facture`);
      await post(`/factures/${f.id}/avoir`, { motif: 'ERREUR_PATIENT' });
      const f2 = await post<Facture>(`/encaissements/${e.id}/facture`);
      expect(f2.id).not.toBe(f.id);
      expect(f2.numero).toBe(3);
      expect((await get<Encaissement>(`/encaissements/${e.id}`)).facture?.id).toBe(f2.id);
    });

    it('aucune route de suppression : DELETE et PUT sur les factures ne sont pas servis', async () => {
      const f = await emise();
      expect((await echec(firstValueFrom(http.delete(`${API}/factures/${f.id}`)))).status).not.toBe(200);
      expect((await echec(firstValueFrom(http.put(`${API}/factures/${f.id}`, {})))).status).not.toBe(200);
    });
  });
});
