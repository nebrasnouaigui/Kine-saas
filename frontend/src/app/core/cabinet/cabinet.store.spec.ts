import { TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { providersTest } from '../../testing/fixtures';
import { FormatDatePipe } from '../i18n/format-date.pipe';
import { CabinetStore } from './cabinet.store';

const URL = '/api/v1/cabinet/parametres';

describe('CabinetStore (E-7 : fuseau et durée par défaut du cabinet)', () => {
  let store: CabinetStore;
  let http: HttpTestingController;
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: providersTest() });
    store = TestBed.inject(CabinetStore);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  it('valeurs par défaut avant chargement : Africa/Tunis et 30 minutes, non chargé', () => {
    expect(store.fuseau()).toBe('Africa/Tunis');
    expect(store.dureeSeanceDefautMinutes()).toBe(30);
    expect(store.charge()).toBe(false);
  });

  it('charger : GET /cabinet/parametres alimente les signaux', () => {
    store.charger();
    http.expectOne(URL).flush({ fuseau: 'UTC', dureeSeanceDefautMinutes: 45 });
    expect(store.fuseau()).toBe('UTC');
    expect(store.dureeSeanceDefautMinutes()).toBe(45);
    expect(store.charge()).toBe(true);
  });

  it('charger est idempotent : un seul appel même appelé deux fois, aucun appel une fois chargé', () => {
    store.charger();
    store.charger();
    http.expectOne(URL).flush({ fuseau: 'Africa/Tunis', dureeSeanceDefautMinutes: 30 });
    store.charger();
    http.expectNone(URL);
  });

  it('une erreur laisse les valeurs par défaut et autorise un nouvel essai', () => {
    store.charger();
    http.expectOne(URL).flush(null, { status: 500, statusText: 'KO' });
    expect(store.charge()).toBe(false);
    store.charger();
    http.expectOne(URL).flush({ fuseau: 'Africa/Tunis', dureeSeanceDefautMinutes: 20 });
    expect(store.dureeSeanceDefautMinutes()).toBe(20);
  });

  it('modifierDuree : PATCH {dureeSeanceDefautMinutes} puis mise à jour du signal', () => {
    let reponse: unknown;
    store.modifierDuree(20).subscribe((p) => (reponse = p));
    const r = http.expectOne(URL);
    expect(r.request.method).toBe('PATCH');
    expect(r.request.body).toEqual({ dureeSeanceDefautMinutes: 20 });
    r.flush({ fuseau: 'Africa/Tunis', dureeSeanceDefautMinutes: 20 });
    expect(store.dureeSeanceDefautMinutes()).toBe(20);
    expect(reponse).toBeTruthy();
  });

  it('S6a : paramètres de facturation avant chargement : TVA 7 % (700 bp), pas de tarif par défaut, mode essai (facturation non réelle)', () => {
    expect(store.tauxTvaBp()).toBe(700);
    expect(store.tarifSeanceDefautMillimes()).toBeNull();
    expect(store.identifiantFiscal()).toBe('');
    expect(store.adresse()).toBe('');
    expect(store.facturationReelle()).toBe(false);
  });

  it('S6a : charger alimente TVA, tarif par défaut, identifiant fiscal, adresse et facturationReelle', () => {
    store.charger();
    http.expectOne(URL).flush({
      fuseau: 'Africa/Tunis', dureeSeanceDefautMinutes: 30, tauxTvaBp: 0, tarifSeanceDefautMillimes: 26500,
      identifiantFiscal: '0000000/X/A/M/000', adresse: '1 rue Fictive, Tunis', facturationReelle: true,
    });
    expect(store.tauxTvaBp()).toBe(0);
    expect(store.tarifSeanceDefautMillimes()).toBe(26500);
    expect(store.identifiantFiscal()).toBe('0000000/X/A/M/000');
    expect(store.adresse()).toBe('1 rue Fictive, Tunis');
    expect(store.facturationReelle()).toBe(true);
  });

  it('S6a : un serveur sans les champs de facturation laisse les défauts', () => {
    store.charger();
    http.expectOne(URL).flush({ fuseau: 'Africa/Tunis', dureeSeanceDefautMinutes: 30 });
    expect(store.tauxTvaBp()).toBe(700);
    expect(store.facturationReelle()).toBe(false);
  });

  it('S6a : modifier envoie SEULEMENT les champs fournis et applique la réponse', () => {
    store.modifier({ tauxTvaBp: 0, tarifSeanceDefautMillimes: 30000 }).subscribe();
    const r = http.expectOne(URL);
    expect(r.request.method).toBe('PATCH');
    expect(r.request.body).toEqual({ tauxTvaBp: 0, tarifSeanceDefautMillimes: 30000 });
    r.flush({ fuseau: 'Africa/Tunis', dureeSeanceDefautMinutes: 30, tauxTvaBp: 0, tarifSeanceDefautMillimes: 30000, facturationReelle: false });
    expect(store.tauxTvaBp()).toBe(0);
    expect(store.tarifSeanceDefautMillimes()).toBe(30000);
  });

  it('S6a : vider remet les paramètres de facturation à zéro', () => {
    store.appliquer({ fuseau: 'UTC', dureeSeanceDefautMinutes: 60, tauxTvaBp: 1900, tarifSeanceDefautMillimes: 1, adresse: 'x', identifiantFiscal: 'y', facturationReelle: true });
    store.vider();
    expect(store.tauxTvaBp()).toBe(700);
    expect(store.tarifSeanceDefautMillimes()).toBeNull();
    expect(store.adresse()).toBe('');
    expect(store.facturationReelle()).toBe(false);
  });

  it('vider : retour aux valeurs par défaut (déconnexion)', () => {
    store.appliquer({ fuseau: 'UTC', dureeSeanceDefautMinutes: 60 });
    store.vider();
    expect(store.fuseau()).toBe('Africa/Tunis');
    expect(store.charge()).toBe(false);
  });

  it('le pipe formatDate suit le fuseau du cabinet, même changé après coup', () => {
    const pipe = TestBed.runInInjectionContext(() => new FormatDatePipe());
    const iso = '2026-12-07T08:00:00Z';
    expect(pipe.transform(iso)).toBe('07/12/2026 09:00');
    store.appliquer({ fuseau: 'UTC', dureeSeanceDefautMinutes: 30 });
    expect(pipe.transform(iso)).toBe('07/12/2026 08:00');
  });
});
