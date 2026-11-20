import { TestBed } from '@angular/core/testing';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { environment } from '../../../environments/environment';
import { providersTest } from '../../testing/fixtures';
import { CLE_LANGUE, I18nService } from './i18n.service';
import { ARABE_ACTIF } from './langue.config';
import { formaterDate } from './format-date.pipe';

function cles(o: Record<string, unknown>, prefixe = ''): string[] {
  return Object.entries(o).flatMap(([k, v]) =>
    v && typeof v === 'object' ? cles(v as Record<string, unknown>, `${prefixe}${k}.`) : [`${prefixe}${k}`],
  );
}
const charger = (l: string) => JSON.parse(readFileSync(resolve(process.cwd(), `public/i18n/${l}.json`), 'utf8'));

describe('fichiers i18n', () => {
  it('fr.json et ar.json ont exactement les mêmes clés (ADR-010)', () => {
    expect(cles(charger('ar')).sort()).toEqual(cles(charger('fr')).sort());
  });

  it('ar.json sans TODO_AR lorsque le drapeau arabe est activé (M-6)', () => {
    const valeurs = (o: Record<string, unknown>): string[] =>
      Object.values(o).flatMap((v) => (v && typeof v === 'object' ? valeurs(v as Record<string, unknown>) : [String(v)]));
    const restants = valeurs(charger('ar')).filter((v) => v.startsWith('TODO_AR'));
    if (environment.arabeActif) {
      expect(restants).toEqual([]);
    } else {
      expect(environment.arabeActif).toBe(false); // drapeau off : squelette toléré
    }
  });

  it("couvre les codes d'erreur et de champ du contrat v0.2 utilisés par le front", () => {
    const fr = cles(charger('fr'));
    for (const c of ['CSRF_INVALIDE', 'ACCES_REFUSE', 'MOT_DE_PASSE_A_CHANGER', 'EMAIL_DEJA_UTILISE', 'TROP_DE_TENTATIVES']) {
      expect(fr).toContain(`error.${c}`);
    }
    for (const c of ['MOT_DE_PASSE_INCORRECT', 'IDENTIQUE_ANCIEN', 'TROP_COURT', 'EGAL_EMAIL', 'AUTO_DESACTIVATION_INTERDITE']) {
      expect(fr).toContain(`validation.${c}`);
    }
    for (const t of ['UTILISATEUR', 'AUDIT', 'PATIENT', 'CONSENTEMENT', 'SERIE', 'RENDEZ_VOUS']) {
      expect(fr).toContain(`audit.ressource.${t}`);
    }
  });

  it("couvre toutes les actions d'audit S1 et les rôles du contrat", () => {
    const fr = cles(charger('fr'));
    for (const a of ['LOGIN', 'LOGIN_ECHEC', 'LOGOUT', 'COMPTE_VERROUILLE', 'CREATE_UTILISATEUR', 'UPDATE_UTILISATEUR', 'READ_AUDIT']) {
      expect(fr).toContain(`audit.actions.${a}`);
    }
    expect(fr).toContain('role.KINE');
    expect(fr).toContain('role.SECRETAIRE');
  });
});

describe('I18nService', () => {
  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({ providers: providersTest() });
  });
  afterEach(() => {
    localStorage.clear();
    document.documentElement.setAttribute('dir', 'ltr');
  });

  it('passe en arabe : lang=ar et dir=rtl sur <html>', () => {
    const i18n = TestBed.inject(I18nService);
    i18n.utiliser('ar');
    expect(i18n.langue()).toBe('ar');
    expect(document.documentElement.getAttribute('dir')).toBe('rtl');
    expect(document.documentElement.getAttribute('lang')).toBe('ar');
    i18n.utiliser('fr');
    expect(document.documentElement.getAttribute('dir')).toBe('ltr');
  });

  it('mémorise uniquement la langue', () => {
    TestBed.inject(I18nService).utiliser('ar');
    expect(localStorage.getItem(CLE_LANGUE)).toBe('ar');
    expect(localStorage.length).toBe(1);
  });

  it('init relit la langue mémorisée (arabe activé)', () => {
    TestBed.overrideProvider(ARABE_ACTIF, { useValue: true });
    localStorage.setItem(CLE_LANGUE, 'ar');
    const i18n = TestBed.inject(I18nService);
    i18n.init();
    expect(i18n.langue()).toBe('ar');
  });

  it('init retombe sur FR si « ar » est mémorisé alors que le drapeau est désactivé', () => {
    TestBed.overrideProvider(ARABE_ACTIF, { useValue: false });
    localStorage.setItem(CLE_LANGUE, 'ar');
    const i18n = TestBed.inject(I18nService);
    i18n.init();
    expect(i18n.langue()).toBe('fr');
    expect(document.documentElement.getAttribute('dir')).toBe('ltr');
  });
});

describe('formaterDate (fuseau du cabinet, E-7 : détail dans dates-cabinet.spec.ts)', () => {
  it('formate dd/MM/yyyy HH:mm[:ss] dans le fuseau demandé', () => {
    const d = new Date('2026-01-05T07:07:09Z');
    expect(formaterDate(d, false, 'Africa/Tunis')).toBe('05/01/2026 08:07');
    expect(formaterDate(d, true, 'Africa/Tunis')).toBe('05/01/2026 08:07:09');
  });
  it('valeur absente ou invalide : tiret', () => {
    expect(formaterDate(null)).toBe('-');
    expect(formaterDate('pas une date')).toBe('-');
  });
});
