import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { ADeclarer, ADeclarerResume, Declaration, PageDeclarations } from './declaration.models';
import { FacturationPec, FacturePec } from './facture-pec.models';
import { mockBackendInterceptor, reinitialiserMock } from './mock-backend.interceptor';
import { ajouterFactureReelleMock, semerFacturesReellesMock } from './mock-declaration';
import { ParametresCabinet } from './agenda.models';
import { aujourdhuiCabinet } from '../i18n/dates-cabinet';
import { parametresMock } from './mock-agenda';

const API = '/api/v1';

/**
 * Mock du contrat S7a lot 1 (0.12.0) : mêmes codes d'erreur et mêmes extensions que le serveur (plan 11.3 : « mock : mêmes codes d'erreur que le serveur »).
 * Le mock est d'abord en MODE ESSAI (cabinet de démonstration : aucune facture réelle, rien à déclarer) ; `semerFacturesReellesMock` simule un cabinet en facturation réelle.
 */
describe('mock S7a lot 1 : déclarations et « à déclarer »', () => {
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
  const post = <T>(url: string, corps: unknown = null) => firstValueFrom(http.post<T>(`${API}${url}`, corps));
  const put = <T>(url: string, corps: unknown) => firstValueFrom(http.put<T>(`${API}${url}`, corps));
  const echec = async (p: Promise<unknown>) => (await p.then(() => null, (e: { status: number; error: Record<string, unknown> }) => e))!;
  const creer = (bureau = '13') => post<Declaration>('/declarations', { bureauCnam: bureau });
  const proposees = async () => (await get<ADeclarer>('/factures-a-declarer')).items;

  describe('permissions et 404', () => {
    it.each([
      ['GET', '/declarations'], ['POST', '/declarations'], ['GET', '/declarations/81000000-0000-4000-8000-000000000001'], ['PUT', '/declarations/81000000-0000-4000-8000-000000000001/bureau'],
      ['GET', '/factures-a-declarer'], ['GET', '/factures-a-declarer/resume'], ['GET', '/declarations/81000000-0000-4000-8000-000000000001/factures-proposees'],
      ['POST', '/declarations/81000000-0000-4000-8000-000000000001/factures'], ['POST', '/declarations/81000000-0000-4000-8000-000000000001/factures/82000000-0000-4000-8000-000000000001/retrait'],
    ])('la secrétaire reçoit 403 ACCES_REFUSE sur %s %s (permission DECLARATION_GERER, kiné seulement)', async (methode, url) => {
      await connecter('secretaire@example.test');
      const r = await echec(firstValueFrom(http.request(methode, `${API}${url}`, { body: methode === 'GET' ? undefined : {} })));
      expect(r.status).toBe(403);
      expect(r.error['code']).toBe('ACCES_REFUSE');
    });

    it('déclaration inconnue ou identifiant mal formé : 404 RESSOURCE_INTROUVABLE, identique', async () => {
      for (const id of ['81000000-0000-4000-8000-0000000fffff', 'pas-un-uuid']) {
        const r = await echec(get(`/declarations/${id}`));
        expect([r.status, r.error['code']]).toEqual([404, 'RESSOURCE_INTROUVABLE']);
      }
    });
  });

  describe('création, liste, bureau (T1)', () => {
    it('crée un BROUILLON vide : sans code DEC, résumé à 0, auteur et date de création ; 201', async () => {
      const d = await creer('13');
      expect(d).toMatchObject({ statut: 'BROUILLON', bureauCnam: '13', code: null, codeAffiche: null, avertissements: [], lignes: [], resume: { nbFactures: 0, totalTtcMillimes: 0, totalHtMillimes: 0, totalTvaMillimes: 0 } });
      expect(d.creeParNom).toBeTruthy();
      expect(d.creeeLe).toBeTruthy();
    });

    it('bureau absent ou blanc : 400 VALIDATION_ERROR sur `bureauCnam` REQUIRED (message par champ)', async () => {
      for (const corps of [{}, { bureauCnam: '   ' }]) {
        const r = await echec(post('/declarations', corps));
        expect(r.status).toBe(400);
        expect(r.error['errors']).toEqual([{ field: 'bureauCnam', code: 'REQUIRED', params: {} }]);
      }
    });

    it('bureau hors liste : la création réussit avec l’avertissement non bloquant BUREAU_CNAM_INCONNU ; bureau connu : aucun avertissement', async () => {
      expect((await creer('77')).avertissements).toEqual(['BUREAU_CNAM_INCONNU']);
      expect((await creer('13')).avertissements).toEqual([]);
    });

    it('liste paginée, la plus récente d’abord, filtre de statut, résumé par déclaration', async () => {
      const a = await creer('13');
      const b = await creer('85');
      const p = await firstValueFrom(http.get<PageDeclarations>(`${API}/declarations`, { params: { page: 0, size: 20 } }));
      expect(p.totalElements).toBe(2);
      expect(p.content.map((d) => d.id)).toEqual([b.id, a.id]);
      expect(p.content[0]).toMatchObject({ statut: 'BROUILLON', bureauCnam: '85', nbFactures: 0, totalTtcMillimes: 0 });
      expect((await firstValueFrom(http.get<PageDeclarations>(`${API}/declarations`, { params: { page: 0, size: 20, statut: 'CONFIRMEE' } }))).content).toEqual([]);
    });

    it('changer le bureau d’un brouillon VIDE : accepté ; avec une facture : 409 DECLARATION_NON_VIDE', async () => {
      semerFacturesReellesMock();
      const d = await creer('85');
      expect((await put<Declaration>(`/declarations/${d.id}/bureau`, { bureauCnam: '13' })).bureauCnam).toBe('13');
      const r = await echec(put(`/declarations/${d.id}/bureau`, { bureauCnam: '' }));
      expect([r.status, r.error['errors']]).toEqual([400, [{ field: 'bureauCnam', code: 'REQUIRED', params: {} }]]);
      const f = (await proposees()).find((i) => i.bureauCnam === '13')!;
      await post(`/declarations/${d.id}/factures`, { factureIds: [f.factureId] });
      const n = await echec(put(`/declarations/${d.id}/bureau`, { bureauCnam: '99' }));
      expect([n.status, n.error['code']]).toEqual([409, 'DECLARATION_NON_VIDE']);
    });
  });

  describe('« à déclarer » (T2) : mode essai et cabinet en facturation réelle', () => {
    it('mode essai (cabinet de démonstration) : liste vide, modeEssai vrai, pastille à zéro', async () => {
      const a = await get<ADeclarer>('/factures-a-declarer');
      expect(a).toMatchObject({ modeEssai: true, items: [], seuilJours: 30, tronque: false });
      expect(await get<ADeclarerResume>('/factures-a-declarer/resume')).toEqual({ seuilJours: 30, nbADeclarer: 0, nbEnAlerte: 0, modeEssai: true });
    });

    it('facturation réelle : 3 factures proposées triées par bureau puis numéro, UNE en alerte (plus de 30 jours), la facture d’essai est comptée à part', async () => {
      semerFacturesReellesMock();
      const a = await get<ADeclarer>('/factures-a-declarer');
      expect(a.modeEssai).toBe(false);
      expect(a.nbEssaiIgnorees).toBe(1);
      expect(a.items.map((i) => `${i.bureauCnam}:${i.numeroAffiche}`)).toEqual(['13:0004/2026', '99:0001/2026', '99:0003/2026']);
      expect(a.items.every((i) => !i.numeroAffiche.startsWith('E-'))).toBe(true);
      expect(a.items.filter((i) => i.enAlerte).map((i) => i.numeroAffiche)).toEqual(['0001/2026']);
      expect(a.items.find((i) => i.numeroAffiche === '0001/2026')!.ancienneteJours).toBeGreaterThan(30);
      expect(a.items.every((i) => Object.keys(i).every((k) => !/^autre/.test(k)))).toBe(true); // champ supprimé du contrat 0.13.0 (D-161, D-186)
      expect(await get<ADeclarerResume>('/factures-a-declarer/resume')).toEqual({ seuilJours: 30, nbADeclarer: 3, nbEnAlerte: 1, modeEssai: false });
    });

    it('le seuil du cabinet (PATCH /cabinet/parametres) recalcule l’alerte sans rien écrire sur les factures ; hors 1 à 365 : 400 OUT_OF_RANGE', async () => {
      semerFacturesReellesMock();
      const avant = await proposees();
      const p = await firstValueFrom(http.patch<ParametresCabinet>(`${API}/cabinet/parametres`, { seuilAlerteDeclarationJours: 7 }));
      expect(p.seuilAlerteDeclarationJours).toBe(7);
      const a = await get<ADeclarer>('/factures-a-declarer');
      expect(a.seuilJours).toBe(7);
      expect(a.items.filter((i) => i.enAlerte)).toHaveLength(2);
      expect(a.items.map((i) => i.totalTtcMillimes)).toEqual(avant.map((i) => i.totalTtcMillimes));
      for (const mauvais of [0, 366, 1.5]) {
        const r = await echec(firstValueFrom(http.patch(`${API}/cabinet/parametres`, { seuilAlerteDeclarationJours: mauvais })));
        expect([r.status, r.error['errors']]).toEqual([400, [{ field: 'seuilAlerteDeclarationJours', code: 'OUT_OF_RANGE', params: {} }]]);
      }
      expect((await get<ParametresCabinet>('/cabinet/parametres')).seuilAlerteDeclarationJours).toBe(7);
    });

    it('propositions d’un brouillon : seulement SON bureau ; nbAutreBureau compte les autres', async () => {
      semerFacturesReellesMock();
      const d = await creer('99');
      const p = await get<ADeclarer>(`/declarations/${d.id}/factures-proposees`);
      expect(p.items.map((i) => i.numeroAffiche)).toEqual(['0001/2026', '0003/2026']);
      expect(p.nbAutreBureau).toBe(1);
    });
  });

  describe('ajouter, retirer, totaux, refus (T3)', () => {
    it('ajoute deux factures : résumé 230,000 TTC / 214,954 HT / 15,046 TVA, lignes triées par numéro, sorties de « à déclarer »', async () => {
      semerFacturesReellesMock();
      const d = await creer('99');
      const ids = (await get<ADeclarer>(`/declarations/${d.id}/factures-proposees`)).items.map((i) => i.factureId);
      const apres = await post<Declaration>(`/declarations/${d.id}/factures`, { factureIds: ids });
      expect(apres.resume).toEqual({ nbFactures: 2, totalTtcMillimes: 230000, totalHtMillimes: 214954, totalTvaMillimes: 15046 });
      expect(apres.lignes.map((l) => l.numeroAffiche)).toEqual(['0001/2026', '0003/2026']);
      expect(apres.lignes[0]).toMatchObject({ clientNom: expect.any(String), pecCode: expect.any(String), bureauCnam: '99', totalTtcMillimes: 115000 });
      expect(Object.keys(apres.lignes[0]).some((k) => /affiliation|assure|telephone|naissance/i.test(k))).toBe(false);
      expect((await proposees()).map((i) => i.numeroAffiche)).toEqual(['0004/2026']);
      expect((await get<ADeclarerResume>('/factures-a-declarer/resume')).nbADeclarer).toBe(1);
    });

    it('retirer : la facture redevient « à déclarer » avec le MÊME numéro, le résumé est recalculé ; retirer une facture absente : 404', async () => {
      semerFacturesReellesMock();
      const d = await creer('99');
      const [premiere, seconde] = (await get<ADeclarer>(`/declarations/${d.id}/factures-proposees`)).items;
      await post(`/declarations/${d.id}/factures`, { factureIds: [premiere.factureId, seconde.factureId] });
      const apres = await post<Declaration>(`/declarations/${d.id}/factures/${premiere.factureId}/retrait`);
      expect(apres.resume).toEqual({ nbFactures: 1, totalTtcMillimes: 115000, totalHtMillimes: 107477, totalTvaMillimes: 7523 });
      const revenue = (await proposees()).find((i) => i.factureId === premiere.factureId)!;
      expect(revenue.numeroAffiche).toBe(premiere.numeroAffiche);
      const r = await echec(post(`/declarations/${d.id}/factures/${premiere.factureId}/retrait`));
      expect(r.status).toBe(404);
    });

    it('un autre bureau : 409 BUREAU_DIFFERENT avec les extensions bureauDeclaration et bureauFacture, RIEN n’est écrit', async () => {
      semerFacturesReellesMock();
      const d = await creer('99');
      const autre = (await proposees()).find((i) => i.bureauCnam === '13')!;
      const r = await echec(post(`/declarations/${d.id}/factures`, { factureIds: [autre.factureId] }));
      expect([r.status, r.error['code'], r.error['bureauDeclaration'], r.error['bureauFacture']]).toEqual([409, 'BUREAU_DIFFERENT', '99', '13']);
      expect((await get<Declaration>(`/declarations/${d.id}`)).lignes).toEqual([]);
    });

    it('facture déjà dans un brouillon : 409 FACTURE_DEJA_DECLAREE raison BROUILLON, avec declarationId', async () => {
      semerFacturesReellesMock();
      const d1 = await creer('99');
      const d2 = await creer('99');
      const f = (await proposees()).find((i) => i.bureauCnam === '99')!;
      await post(`/declarations/${d1.id}/factures`, { factureIds: [f.factureId] });
      const r = await echec(post(`/declarations/${d2.id}/factures`, { factureIds: [f.factureId] }));
      expect([r.status, r.error['code'], r.error['raison'], r.error['declarationId']]).toEqual([409, 'FACTURE_DEJA_DECLAREE', 'BROUILLON', d1.id]);
      expect((await get<ADeclarer>(`/declarations/${d2.id}/factures-proposees`)).items.map((i) => i.factureId)).not.toContain(f.factureId);
    });

    it('tout ou rien : une facture refusée dans le lot, aucune n’est ajoutée', async () => {
      semerFacturesReellesMock();
      const d = await creer('99');
      const items = await proposees();
      const bonne = items.find((i) => i.bureauCnam === '99')!;
      const autre = items.find((i) => i.bureauCnam === '13')!;
      const r = await echec(post(`/declarations/${d.id}/factures`, { factureIds: [bonne.factureId, autre.factureId] }));
      expect(r.status).toBe(409);
      expect((await get<Declaration>(`/declarations/${d.id}`)).resume.nbFactures).toBe(0);
    });

    it('identifiant inconnu (ou reçu) : 404 ; validation de factureIds (absent, vide, plus de 50)', async () => {
      semerFacturesReellesMock();
      const d = await creer('99');
      const inconnue = await echec(post(`/declarations/${d.id}/factures`, { factureIds: ['82000000-0000-4000-8000-0000000fffff'] }));
      expect(inconnue.status).toBe(404);
      const absent = await echec(post(`/declarations/${d.id}/factures`, {}));
      expect([absent.status, absent.error['errors']]).toEqual([400, [{ field: 'factureIds', code: 'REQUIRED', params: {} }]]);
      const vide = await echec(post(`/declarations/${d.id}/factures`, { factureIds: [] }));
      expect(vide.error['errors']).toEqual([{ field: 'factureIds', code: 'OUT_OF_RANGE', params: {} }]);
      const trop = await echec(post(`/declarations/${d.id}/factures`, { factureIds: Array.from({ length: 51 }, (_, i) => `82000000-0000-4000-8000-${String(i).padStart(12, '0')}`) }));
      expect(trop.error['errors']).toEqual([{ field: 'factureIds', code: 'OUT_OF_RANGE', params: {} }]);
    });

    it('facture d’essai, annulée ou avoir : 409 FACTURE_ESSAI_NON_DECLARABLE ou FACTURE_NON_DECLARABLE (raison ANNULEE ou AVOIR)', async () => {
      semerFacturesReellesMock();
      const d = await creer('99');
      const essai = ajouterFactureReelleMock({ numero: 90, bureau: '99', essai: true });
      const annulee = ajouterFactureReelleMock({ numero: 91, bureau: '99', statut: 'ANNULEE' });
      const avoir = ajouterFactureReelleMock({ numero: 92, bureau: '99', type: 'AVOIR' });
      const code = async (id: string) => (await echec(post(`/declarations/${d.id}/factures`, { factureIds: [id] }))).error;
      expect((await code(essai))['code']).toBe('FACTURE_ESSAI_NON_DECLARABLE');
      expect(await code(annulee)).toMatchObject({ code: 'FACTURE_NON_DECLARABLE', raison: 'ANNULEE' });
      expect(await code(avoir)).toMatchObject({ code: 'FACTURE_NON_DECLARABLE', raison: 'AVOIR' });
    });

    it('la 201e facture : 409 DECLARATION_PLEINE (borne de 200) ; atomique', async () => {
      semerFacturesReellesMock();
      const d = await creer('99');
      const ids = Array.from({ length: 201 }, (_, i) => ajouterFactureReelleMock({ numero: 100 + i, bureau: '99' }));
      for (let i = 0; i < 4; i++) await post(`/declarations/${d.id}/factures`, { factureIds: ids.slice(i * 50, i * 50 + 50) });
      expect((await get<Declaration>(`/declarations/${d.id}`)).resume.nbFactures).toBe(200);
      const r = await echec(post(`/declarations/${d.id}/factures`, { factureIds: [ids[200]] }));
      expect([r.status, r.error['code']]).toEqual([409, 'DECLARATION_PLEINE']);
      expect((await get<Declaration>(`/declarations/${d.id}`)).resume.nbFactures).toBe(200);
    });
  });

  describe('avoir d’une facture déclarée (H7a-8) et FactureRef.declaration', () => {
    const avoirDe = (id: string) => post<FacturePec>(`/factures-pec/${id}/avoir`, { motif: 'ERREUR_MONTANT' });

    it('avoir refusé tant que la facture est dans un brouillon : 409 FACTURE_DECLAREE raison BROUILLON avec declarationId ; possible après le retrait', async () => {
      semerFacturesReellesMock();
      const d = await creer('99');
      const f = (await proposees()).find((i) => i.bureauCnam === '99')!;
      await post(`/declarations/${d.id}/factures`, { factureIds: [f.factureId] });
      const r = await echec(avoirDe(f.factureId));
      expect([r.status, r.error['code'], r.error['raison'], r.error['declarationId']]).toEqual([409, 'FACTURE_DECLAREE', 'BROUILLON', d.id]);
      await post(`/declarations/${d.id}/factures/${f.factureId}/retrait`);
      expect((await avoirDe(f.factureId)).type).toBe('AVOIR');
      // La facture annulée n'est plus proposée
      expect((await proposees()).map((i) => i.factureId)).not.toContain(f.factureId);
    });

    it('l’aperçu de facturation d’une PEC porte `factureActive.declaration` (nulle hors déclaration, renseignée dans un brouillon)', async () => {
      semerFacturesReellesMock();
      const d = await creer('99');
      const f = (await proposees()).find((i) => i.numeroAffiche === '0001/2026')!;
      const avant = await get<FacturationPec>(`/pec/${f.pecId}/facturation`);
      expect(avant.factureActive?.declaration ?? null).toBeNull();
      await post(`/declarations/${d.id}/factures`, { factureIds: [f.factureId] });
      const apres = await get<FacturationPec>(`/pec/${f.pecId}/facturation`);
      expect(apres.factureActive?.declaration).toEqual({ id: d.id, codeAffiche: null, statut: 'BROUILLON', dateDepot: null }); // dateDepot : contrat 0.13.0 (D-168)
    });
  });

  describe('lot 2 (0.13.0) : confirmer, déposer, terminer, impressions, fichier', () => {
    const aujourdhui = () => aujourdhuiCabinet(parametresMock().fuseau);
    /** Brouillon du bureau 99 contenant les factures 0001 et 0003 (la 0001 est celle de la PEC de démonstration 50…04). */
    async function brouillonRempli() {
      semerFacturesReellesMock();
      const d = await creer('99');
      const ids = (await proposees()).filter((i) => i.bureauCnam === '99').map((i) => i.factureId);
      await post(`/declarations/${d.id}/factures`, { factureIds: ids });
      return { d, ids };
    }
    const confirmer = (id: string) => post<Declaration>(`/declarations/${id}/confirmation`);
    const deposer = (id: string, corps: unknown = {}) => post<Declaration>(`/declarations/${id}/depot`, corps);
    const cloturer = (id: string) => post<Declaration>(`/declarations/${id}/cloture`);
    const jourDecale = (n: number) => new Date(Date.parse(`${aujourdhui()}T00:00:00Z`) + n * 86_400_000).toISOString().slice(0, 10);

    it('confirmer : CONFIRMEE, code DEC/MM/AAAA/NNN attribué (suite annuelle sans trou), résumé inchangé, confirmeeLe posé', async () => {
      const { d } = await brouillonRempli();
      const avant = await get<Declaration>(`/declarations/${d.id}`);
      const c = await confirmer(d.id);
      const [a, m] = aujourdhui().split('-').map(Number);
      expect(c.statut).toBe('CONFIRMEE');
      expect(c.code).toEqual({ annee: a, mois: m, numero: 1 });
      expect(c.codeAffiche).toBe(`DEC/${String(m).padStart(2, '0')}/${a}/001`);
      expect(c.confirmeeLe).toBeTruthy();
      expect(c.resume).toEqual(avant.resume);
      expect(c.lignes).toEqual(avant.lignes);
      const d2 = await creer('13');
      await post(`/declarations/${d2.id}/factures`, { factureIds: [(await proposees())[0].factureId] });
      expect((await confirmer(d2.id)).codeAffiche).toMatch(/\/002$/);
    });

    it('confirmer : 409 DECLARATION_VIDE sans facture, AUCUN numéro consommé (la suivante reçoit 001)', async () => {
      const { d } = await brouillonRempli();
      const vide = await creer('13');
      const r = await echec(confirmer(vide.id));
      expect([r.status, r.error['code']]).toEqual([409, 'DECLARATION_VIDE']);
      expect((await confirmer(d.id)).codeAffiche).toMatch(/\/001$/);
    });

    it('confirmer : 409 DECLARATION_INCOMPLETE avec la liste {factureId, raison} (facture annulée depuis l’ajout), RIEN d’écrit, aucun numéro consommé', async () => {
      const { d, ids } = await brouillonRempli();
      const { facturesPecMock } = await import('./mock-etat');
      facturesPecMock.find((f) => f.id === ids[0])!.statut = 'ANNULEE';
      const r = await echec(confirmer(d.id));
      expect([r.status, r.error['code']]).toEqual([409, 'DECLARATION_INCOMPLETE']);
      expect(r.error['factures']).toEqual([{ factureId: ids[0], raison: 'ANNULEE' }]);
      expect((await get<Declaration>(`/declarations/${d.id}`)).statut).toBe('BROUILLON');
      facturesPecMock.find((f) => f.id === ids[0])!.statut = 'EMISE';
      expect((await confirmer(d.id)).codeAffiche).toMatch(/\/001$/);
    });

    it('après la confirmation : ajout, retrait et bureau refusés (409 DECLARATION_FIGEE, statut en extension) ; confirmer deux fois : TRANSITION_INTERDITE', async () => {
      const { d, ids } = await brouillonRempli();
      await confirmer(d.id);
      for (const r of [await echec(post(`/declarations/${d.id}/factures`, { factureIds: ids })), await echec(post(`/declarations/${d.id}/factures/${ids[0]}/retrait`)), await echec(put(`/declarations/${d.id}/bureau`, { bureauCnam: '13' }))]) {
        expect([r.status, r.error['code'], r.error['statut']]).toEqual([409, 'DECLARATION_FIGEE', 'CONFIRMEE']);
      }
      const t = await echec(confirmer(d.id));
      expect([t.status, t.error['code']]).toEqual([409, 'TRANSITION_INTERDITE']);
    });

    it('déposer : DEPOSEE, dateDepot = le jour du cabinet par défaut, la PEC passe à « Déposée » (cycle), les factures ne changent pas', async () => {
      const { d, ids } = await brouillonRempli();
      const { pecs } = await import('./mock-etat');
      const pecId = (await get<Declaration>(`/declarations/${d.id}`)).lignes[0].pecId;
      const pec = pecs.find((p) => p.id === pecId)!;
      expect(pec.statutCycle).not.toBe('DEPOSEE');
      await confirmer(d.id);
      const dep = await deposer(d.id);
      expect(dep.statut).toBe('DEPOSEE');
      expect(dep.dateDepot).toBe(aujourdhui());
      expect(dep.resume.nbFactures).toBe(ids.length);
      expect(pec.statutCycle).toBe('DEPOSEE');
    });

    it('déposer : un jour choisi est conservé ; le futur et un jour avant la confirmation : 400 VALIDATION_ERROR dateDepot OUT_OF_RANGE avec params min et max', async () => {
      const { d } = await brouillonRempli();
      await confirmer(d.id);
      for (const jour of [jourDecale(1), jourDecale(-1)]) {
        const r = await echec(deposer(d.id, { dateDepot: jour }));
        expect([r.status, r.error['code']]).toEqual([400, 'VALIDATION_ERROR']);
        expect(r.error['errors']).toEqual([{ field: 'dateDepot', code: 'OUT_OF_RANGE', params: { min: aujourdhui(), max: aujourdhui() } }]);
      }
      expect((await get<Declaration>(`/declarations/${d.id}`)).statut).toBe('CONFIRMEE');
      expect((await deposer(d.id, { dateDepot: aujourdhui() })).dateDepot).toBe(aujourdhui());
    });

    it('déposer : un jour mal formé est refusé (INVALID_FORMAT) ; hors CONFIRMEE : TRANSITION_INTERDITE, rien d’écrit', async () => {
      const { d } = await brouillonRempli();
      const t = await echec(deposer(d.id));
      expect([t.status, t.error['code']]).toEqual([409, 'TRANSITION_INTERDITE']);
      await confirmer(d.id);
      const r = await echec(deposer(d.id, { dateDepot: '27/11/2026' }));
      expect([r.status, r.error['code'], (r.error['errors'] as { code: string }[])[0].code]).toEqual([400, 'VALIDATION_ERROR', 'INVALID_FORMAT']);
    });

    it('déposer : une PEC non déposable : 409 DECLARATION_INCOMPLETE raison PEC_NON_DEPOSABLE, rien d’écrit', async () => {
      const { d } = await brouillonRempli();
      await confirmer(d.id);
      const { pecs } = await import('./mock-etat');
      const l = (await get<Declaration>(`/declarations/${d.id}`)).lignes[0];
      const pec = pecs.find((p) => p.id === l.pecId)!;
      pec.statutCycle = 'BROUILLON';
      const r = await echec(deposer(d.id));
      expect([r.status, r.error['code']]).toEqual([409, 'DECLARATION_INCOMPLETE']);
      expect(r.error['factures']).toEqual([{ factureId: l.factureId, raison: 'PEC_NON_DEPOSABLE' }]);
      expect((await get<Declaration>(`/declarations/${d.id}`)).statut).toBe('CONFIRMEE');
      expect(pec.statutCycle).toBe('BROUILLON');
    });

    it('terminer : TERMINEE seulement depuis DEPOSEE ; AUCUN effet sur les PEC (jamais « remboursée ») ; ensuite plus aucune transition', async () => {
      const { d } = await brouillonRempli();
      expect((await echec(cloturer(d.id))).error['code']).toBe('TRANSITION_INTERDITE');
      await confirmer(d.id);
      expect((await echec(cloturer(d.id))).error['code']).toBe('TRANSITION_INTERDITE');
      await deposer(d.id);
      const { pecs } = await import('./mock-etat');
      const cyclesAvant = pecs.map((p) => p.statutCycle);
      const t = await cloturer(d.id);
      expect(t.statut).toBe('TERMINEE');
      expect(t.termineeLe).toBeTruthy();
      expect(pecs.map((p) => p.statutCycle)).toEqual(cyclesAvant);
      expect(pecs.some((p) => p.statutCycle === 'REMBOURSEE')).toBe(false);
      for (const f of [() => confirmer(d.id), () => deposer(d.id), () => cloturer(d.id)]) expect((await echec(f())).error['code']).toBe('TRANSITION_INTERDITE');
    });

    it('la machine d’états refuse tout autre couple : 3 gestes valides, les autres TRANSITION_INTERDITE, rien d’écrit', async () => {
      const { d } = await brouillonRempli();
      const gestes = { confirmer, deposer, cloturer };
      const etat = async () => (await get<Declaration>(`/declarations/${d.id}`)).statut;
      const valide: Record<string, keyof typeof gestes> = { BROUILLON: 'confirmer', CONFIRMEE: 'deposer', DEPOSEE: 'cloturer' };
      for (let i = 0; i < 3; i++) {
        const statut = await etat();
        for (const [nom, g] of Object.entries(gestes)) {
          if (valide[statut] === nom) continue;
          const r = await echec(g(d.id));
          expect([statut, r.status, r.error['code']]).toEqual([statut, 409, 'TRANSITION_INTERDITE']);
          expect(await etat()).toBe(statut);
        }
        await gestes[valide[statut]](d.id);
      }
      expect(await etat()).toBe('TERMINEE');
    });

    it('FactureRef.declaration porte dateDepot : nulle avant le dépôt, le jour de dépôt ensuite (D-168)', async () => {
      const { d } = await brouillonRempli();
      const l = (await get<Declaration>(`/declarations/${d.id}`)).lignes[0];
      await confirmer(d.id);
      expect((await get<FacturationPec>(`/pec/${l.pecId}/facturation`)).factureActive?.declaration).toMatchObject({ id: d.id, statut: 'CONFIRMEE', dateDepot: null });
      await deposer(d.id);
      expect((await get<FacturationPec>(`/pec/${l.pecId}/facturation`)).factureActive?.declaration).toMatchObject({ statut: 'DEPOSEE', dateDepot: aujourdhui() });
    });

    it('factures-imprimables : la déclaration (mêmes totaux) et ses factures dans l’ordre des numéros ; mémoires : un par PEC', async () => {
      const { d, ids } = await brouillonRempli();
      await confirmer(d.id);
      const f = await get<{ declaration: Declaration; factures: FacturePec[] }>(`/declarations/${d.id}/factures-imprimables`);
      expect(f.declaration.resume.totalTtcMillimes).toBe(230000);
      expect(f.factures.map((x) => x.id).sort()).toEqual([...ids].sort());
      expect(f.factures.map((x) => x.numeroAffiche)).toEqual([...f.factures.map((x) => x.numeroAffiche)].sort());
      const m = await get<{ declaration: Declaration; memoires: { pecCode: string }[] }>(`/declarations/${d.id}/memoires-seances`);
      expect(m.memoires).toHaveLength(new Set(f.factures.map((x) => x.pecId)).size);
      expect(new Set(m.memoires.map((x) => x.pecCode)).size).toBe(m.memoires.length);
    });

    it('impressions et gestes : 404 uniforme, secrétaire en 403 (la permission DECLARATION_GERER manque)', async () => {
      const { d } = await brouillonRempli();
      const r = await echec(get('/declarations/81000000-0000-4000-8000-0000000fffff/factures-imprimables'));
      expect([r.status, r.error['code']]).toEqual([404, 'RESSOURCE_INTROUVABLE']);
      const m = await echec(get('/declarations/pas-un-uuid/memoires-seances'));
      expect([m.status, m.error['code']]).toEqual([404, 'RESSOURCE_INTROUVABLE']);
      await connecter('secretaire@example.test');
      for (const u of ['factures-imprimables', 'memoires-seances', 'fichier']) expect((await echec(get(`/declarations/${d.id}/${u}`))).status, u).toBe(403);
      for (const u of ['confirmation', 'depot', 'cloture']) expect((await echec(post(`/declarations/${d.id}/${u}`))).status, u).toBe(403);
    });

    it('fichier : 404 RESSOURCE_INTROUVABLE (le drapeau est faux, S7b), même pour une déclaration déposée', async () => {
      const { d } = await brouillonRempli();
      await confirmer(d.id);
      await deposer(d.id);
      const r = await echec(get(`/declarations/${d.id}/fichier`));
      expect([r.status, r.error['code']]).toEqual([404, 'RESSOURCE_INTROUVABLE']);
    });

    it('les brouillons vides ne consomment aucun code DEC : la première confirmation reçoit 001', async () => {
      for (let i = 0; i < 3; i++) await creer('99');
      const { d } = await brouillonRempli();
      expect((await confirmer(d.id)).codeAffiche).toMatch(/\/001$/);
    });
  });

  it('la liste « à déclarer » ne porte aucune donnée de santé : ni téléphone, ni naissance, ni n° d’affiliation, ni nom de l’assuré', async () => {
    semerFacturesReellesMock();
    const texte = JSON.stringify(await get<ADeclarer>('/factures-a-declarer'));
    expect(texte).not.toMatch(/telephone|naissance|affiliation|nomAssure|adresse/i);
  });
});

describe('journal d’accès : actions et ressource de la déclaration (S7a)', () => {
  it('chaque action et la ressource DECLARATION ont leur libellé en fr et en TODO_AR', async () => {
    const { readFileSync } = await import('node:fs');
    const { AUDIT_ACTIONS_DECLARATION, TYPES_RESSOURCE_DECLARATION } = await import('./audit-declaration');
    for (const l of ['fr', 'ar']) {
      const j = JSON.parse(readFileSync(`public/i18n/${l}.json`, 'utf8')) as { audit: { actions: Record<string, string>; ressource: Record<string, string> } };
      for (const a of AUDIT_ACTIONS_DECLARATION) expect(j.audit.actions[a], `${l} ${a}`).toBeTruthy();
      for (const t of TYPES_RESSOURCE_DECLARATION) expect(j.audit.ressource[t], `${l} ${t}`).toBeTruthy();
      if (l === 'ar') expect(j.audit.actions['CREATE_DECLARATION']).toMatch(/^TODO_AR /);
    }
  });
});
