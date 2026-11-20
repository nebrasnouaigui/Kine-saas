import { TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { ID_P2 } from '../../testing/patients.fixtures';
import { ID_PRATICIEN_1, ID_PRATICIEN_2, LUNDI, PARAMETRES, PRATICIEN_1, PRATICIEN_2, URL_RDV, rdv } from '../../testing/agenda.fixtures';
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
  afterEach(() => http.verify());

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
