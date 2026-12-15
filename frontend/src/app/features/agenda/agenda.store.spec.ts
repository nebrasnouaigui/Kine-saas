import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { ECRAN_MOBILE } from '../../core/layout/utilisation-mobile';
import { ID_P2 } from '../../testing/patients.fixtures';
import { ID_PRATICIEN_1, ID_PRATICIEN_2, LUNDI, PARAMETRES, PRATICIEN_1, PRATICIEN_2, URL_FERIES, URL_RDV, jourFerie, rdv } from '../../testing/agenda.fixtures';
import { providersTest } from '../../testing/fixtures';
import { AgendaStore } from './agenda.store';

describe('AgendaStore', () => {
  let store: AgendaStore;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [...providersTest(), AgendaStore] });
    TestBed.inject(CabinetStore).appliquer(PARAMETRES);
    store = TestBed.inject(AgendaStore);
    http = TestBed.inject(HttpTestingController);
    store.allerA(LUNDI); // allerA ne charge pas : seul recharger() appelle le serveur
  });
  // S3b-3 : chaque rechargement lit aussi les jours fériés ; les tests existants ne s'en occupent pas.
  afterEach(() => {
    http.match(URL_FERIES).filter((r) => !r.cancelled).forEach((r) => r.flush([]));
    http.verify();
  });

  it('semaine par défaut : du lundi au dimanche contenant le jour de référence', () => {
    store.allerA('2026-12-09');
    expect(store.mode()).toBe('semaine');
    expect(store.periode()).toEqual({ from: '2026-12-07', to: '2026-12-13' });
    expect(store.jours().length).toBe(7);
  });

  it('charge la période : GET /rendez-vous?from&to sans praticienId', () => {
    store.recharger();
    const r = http.expectOne(URL_RDV);
    expect(r.request.params.get('from')).toBe('2026-12-07');
    expect(r.request.params.get('to')).toBe('2026-12-13');
    expect(r.request.params.has('praticienId')).toBe(false);
    expect(store.chargement()).toBe(true);
    r.flush([]);
    expect(store.chargement()).toBe(false);
    expect(store.charge()).toBe(true);
  });

  it('groupe par jour du CABINET et trie par heure (23:30Z tombe le lendemain à Tunis)', () => {
    store.recharger();
    http.expectOne(URL_RDV).flush([
      rdv('b', '10:00'), rdv('a', '09:00'),
      { ...rdv('tard', '09:00'), debut: '2026-12-07T23:30:00Z', fin: '2026-12-08T00:00:00Z' }, // 00:30 le mardi 8 à Tunis
    ]);
    const lundi = store.parJour().find((j) => j.jour === '2026-12-07')!;
    const mardi = store.parJour().find((j) => j.jour === '2026-12-08')!;
    expect(lundi.rdvs.map((r) => r.id)).toEqual(['a', 'b']);
    expect(mardi.rdvs.map((r) => r.id)).toEqual(['tard']);
  });

  it('suivant et précédent : +/- 7 jours en semaine, +/- 1 jour en mode jour, avec rechargement', () => {
    store.suivant();
    expect(store.periode().from).toBe('2026-12-14');
    const r1 = http.expectOne(URL_RDV);
    expect(r1.request.params.get('from')).toBe('2026-12-14');
    r1.flush([]);
    store.precedent();
    store.precedent();
    expect(store.periode().from).toBe('2026-11-30');
    const [annulee, derniere] = http.match(URL_RDV);
    expect(annulee.cancelled).toBe(true);
    expect(derniere.request.params.get('from')).toBe('2026-11-30');
    derniere.flush([]);
    store.basculer('jour');
    http.expectOne(URL_RDV).flush([]);
    expect(store.periode()).toEqual({ from: '2026-11-30', to: '2026-11-30' });
    store.suivant();
    expect(store.periode().from).toBe('2026-12-01');
    expect(store.jours()).toEqual(['2026-12-01']);
    http.expectOne(URL_RDV).flush([]);
  });

  it('aujourd\'hui revient à la date du jour du cabinet', () => {
    store.aujourdhui();
    http.expectOne(URL_RDV).flush([]);
    expect(store.jours().includes(store.jourRef())).toBe(true);
  });

  it('filtre praticien : praticienId envoyé au serveur ; « tous » l\'enlève', () => {
    store.choisirPraticien(ID_PRATICIEN_2);
    expect(http.expectOne(URL_RDV).request.params.get('praticienId')).toBe(ID_PRATICIEN_2);
    store.choisirPraticien(null);
    const r = http.expectOne(URL_RDV);
    expect(r.request.params.has('praticienId')).toBe(false);
    r.flush([]);
  });

  it('filtre par défaut : le kiné connecté s\'il y a plusieurs praticiens ; rien s\'il n\'y en a qu\'un', () => {
    store.appliquerFiltreParDefaut(ID_PRATICIEN_1, [PRATICIEN_1]);
    expect(store.praticienFiltre()).toBeNull();
    store.appliquerFiltreParDefaut(ID_P2, [PRATICIEN_1, PRATICIEN_2]); // secrétaire : pas dans la liste
    expect(store.praticienFiltre()).toBeNull();
    store.appliquerFiltreParDefaut(ID_PRATICIEN_2, [PRATICIEN_1, PRATICIEN_2]);
    expect(store.praticienFiltre()).toBe(ID_PRATICIEN_2);
  });

  it('remplacer : met à jour le rendez-vous, le retire s\'il sort de la période', () => {
    store.recharger();
    http.expectOne(URL_RDV).flush([rdv('a', '09:00'), rdv('b', '10:00')]);
    store.remplacer({ ...rdv('a', '09:00', 60), version: 1 });
    expect(store.rendezVous().find((r) => r.id === 'a')?.dureeMinutes).toBe(60);
    store.remplacer({ ...rdv('b', '10:00'), debut: '2026-12-20T09:00:00Z', fin: '2026-12-20T09:30:00Z' });
    expect(store.rendezVous().map((r) => r.id)).toEqual(['a']);
  });

  it('erreur de chargement : clé i18n et liste vide', () => {
    store.recharger();
    http.expectOne(URL_RDV).flush({ status: 500, code: 'ERREUR_INTERNE' }, { status: 500, statusText: 'KO' });
    expect(store.erreur()).toBe('error.UNKNOWN');
    expect(store.rendezVous()).toEqual([]);
    expect(store.charge()).toBe(true);
  });

  describe('S3b-3 : jours fériés de la période', () => {
    it('chargés avec la période : GET /cabinet/jours-feries?from&to (une requête), en même temps que les rendez-vous', () => {
      store.recharger();
      const f = http.expectOne(URL_FERIES);
      expect(f.request.params.get('from')).toBe('2026-12-07');
      expect(f.request.params.get('to')).toBe('2026-12-13');
      f.flush([jourFerie('2026-12-09', 'Férié de test')]);
      http.expectOne(URL_RDV).flush([]);
      expect(store.joursFeries().length).toBe(1);
    });

    it('JourAgenda.ferie : libellé du jour férié par comparaison de chaînes AAAA-MM-JJ, nul sinon', () => {
      store.recharger();
      http.expectOne(URL_FERIES).flush([jourFerie('2026-12-09', 'Férié de test')]);
      http.expectOne(URL_RDV).flush([]);
      const par = new Map(store.parJour().map((j) => [j.jour, j]));
      expect(par.get('2026-12-09')!.ferie).toBe('Férié de test');
      expect(par.get('2026-12-08')!.ferie).toBeNull();
      expect(par.get('2026-12-10')!.ferie).toBeNull();
    });

    it('nbSeancesFerie : séances PLANIFIE et EFFECTUE du jour férié ; ABSENT et ANNULE exclus ; 0 hors férié', () => {
      store.recharger();
      http.expectOne(URL_FERIES).flush([jourFerie('2026-12-09')]);
      const mer = '2026-12-09T00:00:00Z';
      http.expectOne(URL_RDV).flush([
        rdv('a', '09:00', 30, { debut: mer }), rdv('b', '10:00', 30, { debut: mer, statut: 'EFFECTUE' }),
        rdv('c', '11:00', 30, { debut: mer, statut: 'ABSENT' }), rdv('d', '12:00', 30, { debut: mer, statut: 'ANNULE' }),
        rdv('e', '09:00'), // lundi 7, pas férié
      ]);
      const par = new Map(store.parJour().map((j) => [j.jour, j]));
      expect(par.get('2026-12-09')!.nbSeancesFerie).toBe(2);
      expect(par.get('2026-12-09')!.rdvs.length).toBe(4); // rien n'est masqué
      expect(par.get('2026-12-07')!.nbSeancesFerie).toBe(0);
    });

    it('échec du chargement des fériés : ignoré, l\'agenda s\'affiche sans erreur ni bandeau', () => {
      store.recharger();
      http.expectOne(URL_FERIES).flush({ status: 500, code: 'ERREUR_INTERNE' }, { status: 500, statusText: 'KO' });
      http.expectOne(URL_RDV).flush([rdv('a', '09:00')]);
      expect(store.erreur()).toBeNull();
      expect(store.rendezVous().length).toBe(1);
      expect(store.parJour().every((j) => j.ferie === null)).toBe(true);
    });

    it('changement de période (suivant, mode jour) : les fériés de la nouvelle période sont rechargés', () => {
      store.suivant();
      let f = http.expectOne(URL_FERIES);
      expect(f.request.params.get('from')).toBe('2026-12-14');
      f.flush([jourFerie('2026-12-16')]);
      http.expectOne(URL_RDV).flush([]);
      expect(store.parJour().find((j) => j.jour === '2026-12-16')!.ferie).toBe('Férié de test');
      store.basculer('jour');
      f = http.expectOne(URL_FERIES);
      expect(f.request.params.get('from')).toBe('2026-12-14');
      expect(f.request.params.get('to')).toBe('2026-12-14');
      f.flush([]);
      http.expectOne(URL_RDV).flush([]);
      expect(store.parJour()[0].ferie).toBeNull();
    });

    it('un rechargement annule la lecture précédente des fériés', () => {
      store.recharger();
      const premiere = http.expectOne(URL_FERIES);
      store.recharger();
      const seconde = http.expectOne(URL_FERIES);
      expect(premiere.cancelled).toBe(true);
      seconde.flush([]);
      http.match(URL_RDV).filter((r) => !r.cancelled).forEach((r) => r.flush([]));
    });
  });

  it('un rechargement annule la requête précédente (dernière réponse seule)', () => {
    store.recharger();
    const premiere = http.expectOne(URL_RDV);
    store.recharger();
    const seconde = http.expectOne(URL_RDV);
    expect(premiere.cancelled).toBe(true);
    seconde.flush([rdv('a', '09:00')]);
    expect(store.rendezVous().length).toBe(1);
  });
});

/** U2.1 (T7) : sur téléphone la vue Jour est la vue par défaut ; la vue Semaine reste accessible ; à partir de 768 px la vue par défaut est inchangée. */
describe('AgendaStore : vue par défaut selon la largeur (U2.1)', () => {
  const creer = (mobile: boolean): AgendaStore => {
    TestBed.configureTestingModule({ providers: [...providersTest(), AgendaStore, { provide: ECRAN_MOBILE, useValue: signal(mobile) }] });
    TestBed.inject(CabinetStore).appliquer(PARAMETRES);
    return TestBed.inject(AgendaStore);
  };

  it('mobile (< 768 px) : vue Jour par défaut, période d’un seul jour', () => {
    const store = creer(true);
    expect(store.mode()).toBe('jour');
    expect(store.jours()).toHaveLength(1);
  });

  it('mobile : la vue Semaine reste accessible', () => {
    const store = creer(true);
    store.basculer('semaine');
    expect(store.mode()).toBe('semaine');
    expect(store.jours()).toHaveLength(7);
  });

  it('bureau (≥ 768 px) : vue Semaine par défaut, inchangée', () => {
    expect(creer(false).mode()).toBe('semaine');
  });
});
