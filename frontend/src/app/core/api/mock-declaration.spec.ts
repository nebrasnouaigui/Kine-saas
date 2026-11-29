import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { ADeclarer, ADeclarerResume, Declaration, PageDeclarations } from './declaration.models';
import { FacturationPec, FacturePec } from './facture-pec.models';
import { mockBackendInterceptor, reinitialiserMock } from './mock-backend.interceptor';
import { ajouterFactureReelleMock, semerFacturesReellesMock } from './mock-declaration';
import { ParametresCabinet } from './agenda.models';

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
      expect(a.items.every((i) => i.autreBureau === false)).toBe(true);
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
      expect(apres.factureActive?.declaration).toEqual({ id: d.id, codeAffiche: null, statut: 'BROUILLON' });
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
