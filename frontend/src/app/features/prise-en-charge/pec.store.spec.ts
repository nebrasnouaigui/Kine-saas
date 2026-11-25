import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { providersTest } from '../../testing/fixtures';
import { ID_P1 } from '../../testing/patients.fixtures';
import { ID_PEC, compteurs, page, pec, resumePec } from '../../testing/pec.fixtures';
import { PecStore } from './pec.store';

const URL_D = `/api/v1/pec/${ID_PEC}`;

describe('PecStore', () => {
  let store: PecStore;
  let http: HttpTestingController;
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [...providersTest(), PecStore] });
    store = TestBed.inject(PecStore);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());
  const flushListe = (contenu: unknown[]) => http.expectOne((r) => r.url === '/api/v1/pec').flush(page(contenu));

  it('liste : charge les PEC du patient ; « chargée » après la réponse', () => {
    expect(store.listeChargee()).toBe(false);
    store.chargerListe(ID_P1);
    expect(store.chargement()).toBe(true);
    flushListe([resumePec()]);
    expect(store.liste().length).toBe(1);
    expect(store.listeChargee()).toBe(true);
    expect(store.chargement()).toBe(false);
  });

  it('S4-16 : patient sans PEC : liste vide, aucune erreur', () => {
    store.chargerListe(ID_P1);
    flushListe([]);
    expect(store.liste()).toEqual([]);
    expect(store.erreur()).toBeNull();
    expect(store.listeChargee()).toBe(true);
  });

  it('liste : une erreur est exposée en clé i18n, la liste est vidée', () => {
    store.chargerListe(ID_P1);
    http.expectOne((r) => r.url === '/api/v1/pec').flush({ status: 500, code: 'ERREUR_INTERNE' }, { status: 500, statusText: 'KO' });
    expect(store.erreur()).toBe('error.UNKNOWN');
    expect(store.liste()).toEqual([]);
  });

  it('détail : charge, 404 => introuvable (pas d’erreur générique)', () => {
    store.charger(ID_PEC);
    http.expectOne(URL_D).flush(pec());
    expect(store.pec()?.code).toBe('13/2026/0001');
    store.charger(ID_PEC);
    http.expectOne(URL_D).flush({ status: 404, code: 'RESSOURCE_INTROUVABLE' }, { status: 404, statusText: 'KO' });
    expect(store.introuvable()).toBe(true);
    expect(store.pec()).toBeNull();
    expect(store.erreur()).toBeNull();
  });

  it('accorder : envoie la version courante et remplace la PEC (compteurs à jour)', () => {
    store.pec.set(pec({ version: 5, statutAccord: 'EN_ATTENTE', compteurs: compteurs({ restantes: null, aPlanifier: null }) }));
    store.accorder('ACCORDEE', 8).subscribe();
    const r = http.expectOne(`${URL_D}/accord`);
    expect(r.request.body).toEqual({ decision: 'ACCORDEE', nbAutorisees: 8, version: 5 });
    r.flush(pec({ version: 6 }));
    expect(store.pec()?.version).toBe(6);
    expect(store.erreurAction()).toBeNull();
  });

  it('confirmer : PEC_INCOMPLETE expose les champs manquants et garde la PEC', () => {
    store.pec.set(pec({ version: 5 }));
    store.confirmer().subscribe({ error: () => undefined });
    http.expectOne(`${URL_D}/confirmation`).flush(
      { status: 409, code: 'PEC_INCOMPLETE', champsManquants: ['affiliationCle', 'tarifCnamMillimes'] }, { status: 409, statusText: 'KO' },
    );
    expect(store.erreurAction()).toEqual({ erreur: { code: 'PEC_INCOMPLETE', raison: undefined, contexte: undefined }, champs: ['affiliationCle', 'tarifCnamMillimes'] });
    expect(store.pec()?.statutCycle).toBe('BROUILLON');
    expect(store.occupe()).toBe(false);
  });

  it('confirmer puis rouvrir : met à jour le cycle ; PEC_REFUSEE et PEC_VERROUILLEE ont leur message', () => {
    store.pec.set(pec({ version: 5 }));
    store.confirmer().subscribe();
    http.expectOne(`${URL_D}/confirmation`).flush(pec({ version: 6, statutCycle: 'CONFIRMEE' }));
    expect(store.pec()?.statutCycle).toBe('CONFIRMEE');
    store.rouvrir().subscribe();
    const r = http.expectOne(`${URL_D}/reouverture`);
    expect(r.request.body).toEqual({ version: 6 });
    r.flush({ status: 409, code: 'PEC_VERROUILLEE' }, { status: 409, statusText: 'KO' });
    expect(store.erreurAction()?.erreur.code).toBe('PEC_VERROUILLEE');
    store.confirmer().subscribe();
    http.expectOne(`${URL_D}/confirmation`).flush({ status: 409, code: 'PEC_REFUSEE' }, { status: 409, statusText: 'KO' });
    expect(store.erreurAction()).toEqual({ erreur: { code: 'PEC_REFUSEE', raison: undefined, contexte: undefined }, champs: [] });
  });

  it('VERSION_CONFLICT : message et rechargement demandé', () => {
    store.pec.set(pec({ version: 5 }));
    store.rouvrir().subscribe();
    http.expectOne(`${URL_D}/reouverture`).flush({ status: 409, code: 'VERSION_CONFLICT' }, { status: 409, statusText: 'KO' });
    expect(store.erreurAction()?.erreur).toMatchObject({ code: 'VERSION_CONFLICT', raison: 'PEC' });
  });

  it('remplacer : la PEC est mise à jour sans appel (après un rattachement)', () => {
    store.remplacer(pec({ version: 9 }));
    expect(store.pec()?.version).toBe(9);
  });
});
