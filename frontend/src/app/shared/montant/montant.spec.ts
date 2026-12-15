import { TestBed } from '@angular/core/testing';
import { providersTest, chargerTraductionsFr } from '../../testing/fixtures';
import { DtPipe } from './dt.pipe';
import { formaterBp, formaterMillimes, parserDt, parserPourcent } from './montant';

const NNBSP = ' ';

describe('formaterMillimes (millimes entiers vers dinars, 3 décimales, jamais de flottant)', () => {
  it.each([
    [15000, '15,000'],
    [0, '0,000'],
    [1, '0,001'],
    [999, '0,999'],
    [26500, '26,500'],
    [11500, '11,500'],
    [1234567, `1${NNBSP}234,567`],
    [1000000000, `1${NNBSP}000${NNBSP}000,000`],
    [-26500, '-26,500'],
    [-1, '-0,001'],
  ])('%d millimes -> %s', (m, attendu) => {
    expect(formaterMillimes(m)).toBe(attendu);
  });

  it('un grand montant reste exact (entier sûr)', () => {
    expect(formaterMillimes(9007199254740991)).toBe(`9${NNBSP}007${NNBSP}199${NNBSP}254${NNBSP}740,991`);
  });
});

describe('formaterBp (points de base vers pourcentage)', () => {
  it.each([
    [700, '7'],
    [0, '0'],
    [1900, '19'],
    [750, '7,5'],
    [525, '5,25'],
    [10000, '100'],
  ])('%d bp -> %s', (bp, attendu) => {
    expect(formaterBp(bp)).toBe(attendu);
  });
});

describe('parserDt (saisie en DT vers millimes entiers)', () => {
  it.each([
    ['15', 15000],
    ['26,5', 26500],
    ['26.500', 26500],
    ['0,001', 1],
    [' 15 000,250 ', 15000250],
    [`1${NNBSP}234,567 DT`, 1234567],
    ['0', 0],
  ])('« %s » -> %d', (texte, attendu) => {
    expect(parserDt(texte)).toBe(attendu);
  });

  it.each(['', '  ', 'abc', '1,2345', '-5', '1,2,3', ',', '12,'])('« %s » est refusé (null)', (texte) => {
    expect(parserDt(texte)).toBeNull();
  });
});

describe('parserPourcent (saisie en % vers points de base entiers)', () => {
  it.each([
    ['7', 700],
    ['0', 0],
    ['7,5', 750],
    ['5.25', 525],
    ['100', 10000],
    ['19 %', 1900],
  ])('« %s » -> %d', (texte, attendu) => {
    expect(parserPourcent(texte)).toBe(attendu);
  });

  it.each(['', 'abc', '7,255', '-1', '1,2,3'])('« %s » est refusé (null)', (texte) => {
    expect(parserPourcent(texte)).toBeNull();
  });
});

describe('pipe dt', () => {
  async function monter() {
    await TestBed.configureTestingModule({ providers: providersTest() }).compileComponents();
    chargerTraductionsFr();
    return TestBed.runInInjectionContext(() => new DtPipe());
  }

  it('ajoute l\'unité traduite : 15,000 DT', async () => {
    const p = await monter();
    expect(p.transform(15000)).toBe('15,000 DT');
    expect(p.transform(0)).toBe('0,000 DT');
    expect(p.transform(-24766)).toBe('-24,766 DT');
  });

  it('valeur absente : texte vide (jamais « NaN DT »)', async () => {
    const p = await monter();
    expect(p.transform(null)).toBe('');
    expect(p.transform(undefined)).toBe('');
  });
});
