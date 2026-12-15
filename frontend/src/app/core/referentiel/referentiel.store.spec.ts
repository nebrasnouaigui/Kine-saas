import { TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { CENTRES, URL_CENTRES } from '../../testing/pec.fixtures';
import { providersTest } from '../../testing/fixtures';
import { ReferentielStore } from './referentiel.store';
import { filtrerBureaux, libelleBureau, normaliser } from '../../shared/bureau-cnam/recherche-bureau';

describe('recherche des bureaux CNAM (insensible à la casse et aux accents)', () => {
  it('normaliser : casse, accents et espaces', () => {
    expect(normaliser('  BÉJA ')).toBe('beja');
    expect(normaliser('Médenine')).toBe('medenine');
  });

  it('« ben » trouve 13 – Ben Arous ; « beja » trouve Béja ; « 13 » par le code', () => {
    const actifs = CENTRES.filter((c) => c.actif);
    expect(filtrerBureaux(actifs, 'ben').map((c) => c.code)).toEqual(['13']);
    expect(filtrerBureaux(actifs, 'BEJA').map((c) => c.code)).toEqual(['25']);
    expect(filtrerBureaux(actifs, '13').map((c) => c.code)).toEqual(['13']);
    expect(filtrerBureaux(actifs, 'SOU').map((c) => c.code)).toEqual(['46']);
  });

  it('recherche vide : tout est proposé, dans l’ordre', () => {
    expect(filtrerBureaux(CENTRES, '').length).toBe(CENTRES.length);
  });

  it('libellé d’une option : « 13 – Ben Arous »', () => {
    expect(libelleBureau(CENTRES[1])).toBe('13 – Ben Arous');
  });
});

describe('ReferentielStore', () => {
  let store: ReferentielStore;
  let http: HttpTestingController;
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: providersTest() });
    store = TestBed.inject(ReferentielStore);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  it('charge UNE fois par session, au premier besoin (appels répétés sans effet)', () => {
    expect(store.charge()).toBe(false);
    store.charger();
    store.charger();
    http.expectOne(URL_CENTRES).flush(CENTRES);
    store.charger();
    http.expectNone(URL_CENTRES);
    expect(store.charge()).toBe(true);
    expect(store.centres().length).toBe(6);
  });

  it('actifs exclut les bureaux désactivés ; le nom d’un bureau désactivé reste connu', () => {
    store.charger();
    http.expectOne(URL_CENTRES).flush(CENTRES);
    expect(store.actifs().map((c) => c.code)).not.toContain('70');
    expect(store.nomDuBureau('70')).toBe('Médenine');
    expect(store.nomDuBureau('13')).toBe('Ben Arous');
    expect(store.nomDuBureau('99')).toBeNull();
  });

  it('une erreur ne bloque pas la saisie et autorise un nouvel essai', () => {
    store.charger();
    http.expectOne(URL_CENTRES).flush({}, { status: 500, statusText: 'KO' });
    expect(store.charge()).toBe(false);
    expect(store.erreur()).toBe(true);
    store.charger();
    http.expectOne(URL_CENTRES).flush(CENTRES);
    expect(store.erreur()).toBe(false);
    expect(store.charge()).toBe(true);
  });

  it('vider remet à zéro (déconnexion)', () => {
    store.charger();
    http.expectOne(URL_CENTRES).flush(CENTRES);
    store.vider();
    expect(store.centres()).toEqual([]);
    expect(store.charge()).toBe(false);
  });
});
