import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { Encaissement } from './encaissement.models';
import { mockBackendInterceptor, reinitialiserMock } from './mock-backend.interceptor';
import { rdvs } from './mock-etat';
import { CODES_ETAPES, MasquagePremiersPas, PremiersPas } from './premiers-pas.models';

const API = '/api/v1';
const URL = '/moi/premiers-pas';

/** F4 : routes `moi/premiers-pas` du mock (contrat 0.11.0), calquées sur le serveur livré (écarts documentés dans plan-S-UI.md §7). */
describe('mock S-UI-4a : /moi/premiers-pas', () => {
  let http: HttpClient;
  const connecter = (email: string) => firstValueFrom(http.post(`${API}/auth/login`, { email, motDePasse: 'motdepasse-demo-12' }));
  const lire = () => firstValueFrom(http.get<PremiersPas>(`${API}${URL}`));
  const masquer = (masquee: unknown) => firstValueFrom(http.put<MasquagePremiersPas>(`${API}${URL}/masquage`, { masquee }));
  const echec = async (p: Promise<unknown>) => (await p.then(() => null, (e: { status: number; error: Record<string, unknown> }) => e))!;
  const demarrer = (vide: boolean) => {
    reinitialiserMock(new Date(), { vide });
    TestBed.configureTestingModule({ providers: [provideHttpClient(withInterceptors([mockBackendInterceptor]))] });
    http = TestBed.inject(HttpClient);
  };
  const codes = (p: PremiersPas) => p.etapes.map((e) => e.code);
  const faits = (p: PremiersPas) => p.etapes.filter((e) => e.fait).map((e) => e.code);

  describe('cabinet de démonstration (rempli)', () => {
    beforeEach(() => demarrer(false));

    it('sans session : 401', async () => {
      expect((await echec(lire())).status).toBe(401);
      expect((await echec(masquer(true))).status).toBe(401);
    });

    it('kiné : les 5 codes dans l’ordre du contrat, liens complets, 4 sur 5 (aucun paiement encore)', async () => {
      await connecter('kine@example.test');
      const p = await lire();
      expect(codes(p)).toEqual([...CODES_ETAPES]);
      expect(p.etapes.map((e) => [e.droitRequis, e.lienFront])).toEqual([
        ['CABINET_PARAMETRER', '/parametres'], ['PATIENT_ECRIRE', '/patients/nouveau'], ['AGENDA_ECRIRE', '/agenda'],
        ['PRISE_EN_CHARGE_ECRIRE', '/patients'], ['ENCAISSER', '/agenda'],
      ]);
      expect(faits(p)).toEqual(['TARIF_DUREE', 'PREMIER_PATIENT', 'PREMIERE_PLANIFICATION', 'PREMIERE_PEC']);
      expect([p.faites, p.total, p.masquee]).toEqual([4, 5, false]);
    });

    it('secrétaire : pas d’étape PEC (total 4) ; l’étape tarif garde un lien NUL (pas le droit)', async () => {
      await connecter('secretaire@example.test');
      const p = await lire();
      expect(codes(p)).toEqual(['TARIF_DUREE', 'PREMIER_PATIENT', 'PREMIERE_PLANIFICATION', 'PREMIER_ENCAISSEMENT']);
      expect(p.total).toBe(4);
      expect(p.etapes.find((e) => e.code === 'TARIF_DUREE')).toMatchObject({ droitRequis: 'CABINET_PARAMETRER', lienFront: null });
      expect(p.etapes.find((e) => e.code === 'PREMIER_PATIENT')?.lienFront).toBe('/patients/nouveau');
    });

    it('masquage : PUT idempotent 200 {masquee}, propre à l’utilisateur, réaffichage par masquee:false', async () => {
      await connecter('kine@example.test');
      expect(await masquer(true)).toEqual({ masquee: true });
      expect(await masquer(true)).toEqual({ masquee: true });
      expect((await lire()).masquee).toBe(true);
      expect(await masquer(false)).toEqual({ masquee: false });
      expect((await lire()).masquee).toBe(false);
      await masquer(true);
      await firstValueFrom(http.post(`${API}/auth/logout`, {}));
      await connecter('secretaire@example.test');
      expect((await lire()).masquee).toBe(false);
    });

    it('PUT : un corps sans booléen est refusé (400 VALIDATION_ERROR sur masquee)', async () => {
      await connecter('kine@example.test');
      const e = await echec(masquer('oui'));
      expect(e.status).toBe(400);
      expect(e.error).toMatchObject({ code: 'VALIDATION_ERROR', errors: [{ field: 'masquee' }] });
    });

    it('fin : 1re lecture complète = masquee:false (message de fin) et mémorisée ; les suivantes masquee:true ; réafficher remontre la fin UNE fois', async () => {
      await connecter('kine@example.test');
      const post = <T>(url: string, b: unknown = {}) => firstValueFrom(http.post<T>(`${API}${url}`, b));
      const seance = rdvs.find((r) => r.statut === 'EFFECTUE' && !r.pecId)!;
      const enc = await post<Encaissement>('/encaissements', { rendezVousId: seance.id, tarifTotalMillimes: 26500 });
      await post(`/encaissements/${enc.id}/paiements`, { montantMillimes: 10000, mode: 'ESPECES', version: enc.version });
      const premiere = await lire();
      expect([premiere.faites, premiere.total, premiere.masquee]).toEqual([5, 5, false]);
      expect((await lire()).masquee).toBe(true);
      expect((await lire()).masquee).toBe(true);
      await masquer(false);
      expect((await lire()).masquee).toBe(false);
      expect((await lire()).masquee).toBe(true);
    });
  });

  describe('cabinet vide (nouveau cabinet)', () => {
    beforeEach(() => demarrer(true));
    const creerPatient = () => firstValueFrom(http.post(`${API}/patients`, { nom: 'Fictif', prenom: 'Test', telephone: '00 000 101' }));

    it('kiné : 0 sur 5, puis 1 sur 5 après un patient (calculé à la lecture, rien de stocké)', async () => {
      await connecter('kine@example.test');
      const zero = await lire();
      expect([zero.faites, zero.total, zero.masquee]).toEqual([0, 5, false]);
      await creerPatient();
      const un = await lire();
      expect(faits(un)).toEqual(['PREMIER_PATIENT']);
      expect(un.faites).toBe(1);
    });

    it('secrétaire : 0 sur 4 ; l’étape tarif passe faite quand le KINÉ renseigne le tarif (même cabinet)', async () => {
      await connecter('kine@example.test');
      await firstValueFrom(http.patch(`${API}/cabinet/parametres`, { tarifSeanceDefautMillimes: 26500 }));
      await firstValueFrom(http.post(`${API}/auth/logout`, {}));
      await connecter('secretaire@example.test');
      const p = await lire();
      expect([p.faites, p.total]).toEqual([1, 4]);
      expect(faits(p)).toEqual(['TARIF_DUREE']);
    });

    it('secrétaire, tarif manquant : étape non faite à lien nul (le front dira « Demandez au kiné »)', async () => {
      await connecter('secretaire@example.test');
      const p = await lire();
      expect([p.faites, p.total]).toEqual([0, 4]);
      const tarif = p.etapes[0];
      expect(tarif).toMatchObject({ code: 'TARIF_DUREE', fait: false, lienFront: null });
    });
  });
});
