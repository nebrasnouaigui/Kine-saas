import { afterAll } from 'vitest';
import {
  ajouterJours, aujourdhuiCabinet, formaterDate, formaterHeure, jourDe, jourSemaine, lundiDe, minutesDuJour, versInstant,
} from './dates-cabinet';

/**
 * E-7 : toutes les dates affichées sont dans le fuseau du CABINET, jamais celui du navigateur.
 * Les mêmes assertions sont rejouées avec l'exécuteur en UTC, en Africa/Tunis puis dans un fuseau lointain :
 * le résultat ne doit dépendre que du fuseau passé en paramètre.
 */
const TZ_INITIAL = process.env['TZ'];
afterAll(() => {
  if (TZ_INITIAL === undefined) delete process.env['TZ'];
  else process.env['TZ'] = TZ_INITIAL;
});

describe.each(['UTC', 'Africa/Tunis', 'America/Los_Angeles'])('dates au fuseau du cabinet, exécuteur en %s', (tzExecuteur) => {
  beforeEach(() => {
    process.env['TZ'] = tzExecuteur;
  });

  it('09:00 à Tunis = 08:00 UTC : affichage dd/MM/yyyy HH:mm selon le fuseau du cabinet', () => {
    const instant = '2026-12-07T08:00:00Z';
    expect(formaterDate(instant, false, 'Africa/Tunis')).toBe('07/12/2026 09:00');
    expect(formaterDate(instant, false, 'UTC')).toBe('07/12/2026 08:00');
    expect(formaterDate(instant, true, 'Africa/Tunis')).toBe('07/12/2026 09:00:00');
  });

  it('une heure tardive UTC bascule au jour suivant à Tunis (23:30Z = 00:30 le lendemain)', () => {
    expect(formaterDate('2026-12-07T23:30:00Z', false, 'Africa/Tunis')).toBe('08/12/2026 00:30');
    expect(jourDe('2026-12-07T23:30:00Z', 'Africa/Tunis')).toBe('2026-12-08');
    expect(jourDe('2026-12-07T23:30:00Z', 'UTC')).toBe('2026-12-07');
  });

  it('minuit local affiché 00:00 (jamais 24:00)', () => {
    expect(formaterHeure('2026-12-07T23:00:00Z', 'Africa/Tunis')).toBe('00:00');
  });

  it('heure, minutes du jour, valeur absente ou invalide', () => {
    expect(formaterHeure('2026-12-07T08:45:00Z', 'Africa/Tunis')).toBe('09:45');
    expect(minutesDuJour('2026-12-07T08:45:00Z', 'Africa/Tunis')).toBe(9 * 60 + 45);
    expect(formaterDate(null)).toBe('-');
    expect(formaterDate('pas une date')).toBe('-');
    expect(formaterHeure(undefined, 'UTC')).toBe('-');
  });

  it('versInstant : heure locale du cabinet vers instant UTC (réciproque de l\'affichage)', () => {
    expect(versInstant('2026-12-07', '09:00', 'Africa/Tunis')).toBe('2026-12-07T08:00:00.000Z');
    expect(versInstant('2026-12-07', '09:00', 'UTC')).toBe('2026-12-07T09:00:00.000Z');
    expect(versInstant('2026-12-08', '00:30', 'Africa/Tunis')).toBe('2026-12-07T23:30:00.000Z');
    expect(formaterDate(versInstant('2026-07-15', '14:15', 'Africa/Tunis'), false, 'Africa/Tunis')).toBe('15/07/2026 14:15');
  });

  it('versInstant respecte l\'heure d\'été d\'un fuseau qui en a une (Europe/Paris)', () => {
    expect(versInstant('2026-07-15', '09:00', 'Europe/Paris')).toBe('2026-07-15T07:00:00.000Z');
    expect(versInstant('2026-12-15', '09:00', 'Europe/Paris')).toBe('2026-12-15T08:00:00.000Z');
  });

  it('aujourd\'hui au fuseau du cabinet', () => {
    const maintenant = new Date('2026-12-07T23:30:00Z');
    expect(aujourdhuiCabinet('Africa/Tunis', maintenant)).toBe('2026-12-08');
    expect(aujourdhuiCabinet('UTC', maintenant)).toBe('2026-12-07');
  });
});

describe('calcul de jours (chaînes yyyy-MM-dd, sans fuseau)', () => {
  it('ajouterJours traverse les mois et les années', () => {
    expect(ajouterJours('2026-12-30', 3)).toBe('2027-01-02');
    expect(ajouterJours('2026-03-01', -1)).toBe('2026-02-28');
  });
  it('jourSemaine : lundi = 0 ... dimanche = 6 ; lundiDe', () => {
    expect(jourSemaine('2026-12-07')).toBe(0);
    expect(jourSemaine('2026-12-13')).toBe(6);
    expect(lundiDe('2026-12-09')).toBe('2026-12-07');
    expect(lundiDe('2026-12-13')).toBe('2026-12-07');
    expect(lundiDe('2026-12-07')).toBe('2026-12-07');
  });
});
