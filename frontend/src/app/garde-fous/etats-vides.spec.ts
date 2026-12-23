import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { SRC, lire } from '../../../scripts/garde-fous-lib.mjs';
import { Moi } from '../core/api/models';
import { KINE, LECTEUR, SECRETAIRE, chargerTraductionsFr, connecterEn, providersTest } from '../testing/fixtures';
import { EtatVideListeComponent } from '../shared/ui/etat-vide-liste.component';
import { CODES_ETATS_VIDES, CodeEtatVide, ETATS_VIDES } from '../shared/ui/etats-vides';

/**
 * U4a.5, F2 : TOUTES les listes vides passent par la table `ETATS_VIDES` (titre, 1 à 2 phrases, bouton principal selon le droit ou « À faire par le kiné »,
 * variante positive sans bouton pour les impayés, `data-code` pour les e2e). Les attentes par rôle ci-dessous sont écrites À LA MAIN (pas dérivées de la table),
 * sinon le test ne verrait pas une permission fausse dans la table.
 */
type Json = { [k: string]: string | Json };
const lireJson = (l: string) => JSON.parse(readFileSync(join(SRC, '..', 'public', 'i18n', `${l}.json`), 'utf8')) as Json;
const feuille = (j: Json, cle: string): unknown => cle.split('.').reduce<unknown>((o, k) => (o as Json | undefined)?.[k], j);
const phrases = (t: string) => t.split(/[.!?]+(?:\s|$)/).filter((p) => p.trim().length > 0);

@Component({ imports: [EtatVideListeComponent], template: `<app-etat-vide-liste [code]="code" [sansAction]="sans" (declencher)="declenche = declenche + 1" />` })
class Hote {
  code: CodeEtatVide = 'PATIENTS';
  sans = false;
  declenche = 0;
}

/** Ce que chaque rôle doit voir : bouton (testid) ou « À faire par le kiné » ; null = variante positive, ni bouton ni mention de rôle. */
const ATTENDU: Record<CodeEtatVide, { testid: string; wrapper: string; chemin: string | null; roles: Record<'KINE' | 'SECRETAIRE' | 'LECTEUR', 'bouton' | 'reserve' | 'aucun'> } > = {
  PATIENTS: { wrapper: 'patients-vide', testid: 'patients-vide-ajouter', chemin: '/patients/nouveau', roles: { KINE: 'bouton', SECRETAIRE: 'bouton', LECTEUR: 'reserve' } },
  AGENDA_SEMAINE: { wrapper: 'agenda-vide', testid: 'agenda-vide-planifier', chemin: null, roles: { KINE: 'bouton', SECRETAIRE: 'bouton', LECTEUR: 'reserve' } },
  PEC_PATIENT: { wrapper: 'pec-aucune', testid: 'pec-vide-creer', chemin: null, roles: { KINE: 'bouton', SECRETAIRE: 'reserve', LECTEUR: 'reserve' } },
  CAISSE_JOUR: { wrapper: 'caisse-vide', testid: 'caisse-vide-agenda', chemin: '/agenda', roles: { KINE: 'bouton', SECRETAIRE: 'bouton', LECTEUR: 'reserve' } },
  IMPAYES: { wrapper: 'impayes-vide', testid: '', chemin: null, roles: { KINE: 'aucun', SECRETAIRE: 'aucun', LECTEUR: 'aucun' } },
  // S7a : les déclarations (DECLARATION_GERER, kiné seulement) ; sans le droit « À faire par le kiné ».
  DECLARATIONS: { wrapper: 'declarations-vide', testid: 'declarations-vide-creer', chemin: null, roles: { KINE: 'bouton', SECRETAIRE: 'reserve', LECTEUR: 'reserve' } },
  A_DECLARER: { wrapper: 'a-declarer-vide', testid: 'a-declarer-vide-declarations', chemin: '/declarations', roles: { KINE: 'bouton', SECRETAIRE: 'reserve', LECTEUR: 'reserve' } },
};
const ROLES: Record<'KINE' | 'SECRETAIRE' | 'LECTEUR', Moi> = { KINE, SECRETAIRE, LECTEUR };
/** Écran qui porte chaque liste (le fichier doit appeler la table, pas écrire son propre texte vide). */
const ECRANS: Record<CodeEtatVide, string> = {
  PATIENTS: 'app/features/patients/patients-liste.component.ts',
  AGENDA_SEMAINE: 'app/features/agenda/agenda-page.component.ts',
  PEC_PATIENT: 'app/features/prise-en-charge/pec-liste.component.ts',
  CAISSE_JOUR: 'app/features/encaissement/caisse-jour.component.ts',
  IMPAYES: 'app/features/encaissement/impayes-liste.component.ts',
  DECLARATIONS: 'app/features/declaration/declarations-liste.component.ts',
  A_DECLARER: 'app/features/declaration/a-declarer-page.component.ts',
};

describe('états vides pilotés par table (U4a.5, F2)', () => {
  it('la table couvre les cinq listes de la story S-UI-4a plus les deux listes de la déclaration (S7a)', () => {
    expect([...CODES_ETATS_VIDES]).toEqual(['PATIENTS', 'AGENDA_SEMAINE', 'PEC_PATIENT', 'CAISSE_JOUR', 'IMPAYES', 'DECLARATIONS', 'A_DECLARER']);
    expect(Object.keys(ETATS_VIDES).sort()).toEqual([...CODES_ETATS_VIDES].sort());
  });

  it.each(CODES_ETATS_VIDES)('%s : titre et texte existent en fr ET en ar ; le texte tient en une à deux phrases', (code) => {
    const def = ETATS_VIDES[code];
    const textes = [def.titreCle, def.texteCle, ...(def.action ? [def.action.libelleCle] : [])];
    for (const cle of textes) {
      expect(typeof feuille(lireJson('fr'), cle), `fr ${cle}`).toBe('string');
      expect(String(feuille(lireJson('fr'), cle)).trim().length, `fr ${cle}`).toBeGreaterThan(0);
      expect(String(feuille(lireJson('ar'), cle)), `ar ${cle}`).toMatch(/^TODO_AR /);
    }
    const nb = phrases(String(feuille(lireJson('fr'), def.texteCle))).length;
    expect(nb, def.texteCle).toBeGreaterThanOrEqual(1);
    expect(nb, def.texteCle).toBeLessThanOrEqual(2);
  });

  it.each(CODES_ETATS_VIDES)('%s : le conteneur garde son data-testid historique (e2e) et porte data-code', (code) => {
    expect(ETATS_VIDES[code].testid).toBe(ATTENDU[code].wrapper);
    expect(ETATS_VIDES[code].action?.testid ?? '').toBe(ATTENDU[code].testid);
    expect(ETATS_VIDES[code].action?.chemin ?? null).toBe(ATTENDU[code].chemin);
  });

  it('impayés : ton positif, SANS bouton (variante positive)', () => {
    expect(ETATS_VIDES.IMPAYES.positif).toBe(true);
    expect(ETATS_VIDES.IMPAYES.action).toBeUndefined();
    expect(String(feuille(lireJson('fr'), ETATS_VIDES.IMPAYES.titreCle))).toMatch(/^Aucun impayé/);
  });

  it('les autres listes ne sont pas positives et ont une action (un bouton principal ou la mention de rôle)', () => {
    for (const c of CODES_ETATS_VIDES.filter((x) => x !== 'IMPAYES')) {
      expect(ETATS_VIDES[c].positif ?? false, c).toBe(false);
      expect(ETATS_VIDES[c].action, c).toBeTruthy();
    }
  });

  describe('rendu par rôle (table × KINE, SECRETAIRE, LECTEUR)', () => {
    async function monter(moi: Moi, code: CodeEtatVide) {
      await TestBed.configureTestingModule({ imports: [Hote], providers: providersTest([{ path: '**', component: Hote }]) }).compileComponents();
      chargerTraductionsFr();
      connecterEn(moi);
      const f = TestBed.createComponent(Hote);
      f.componentInstance.code = code;
      f.detectChanges();
      await f.whenStable();
      f.detectChanges();
      return f;
    }
    const cas = CODES_ETATS_VIDES.flatMap((code) => (Object.keys(ROLES) as (keyof typeof ROLES)[]).map((role) => [code, role] as const));

    it.each(cas)('%s en tant que %s : bouton principal selon le droit, sinon « À faire par le kiné », data-code présent', async (code, role) => {
      const f = await monter(ROLES[role], code);
      const el = f.nativeElement as HTMLElement;
      const conteneur = el.querySelector(`[data-testid="${ATTENDU[code].wrapper}"]`) as HTMLElement;
      expect(conteneur, 'conteneur').toBeTruthy();
      expect(conteneur.getAttribute('data-code')).toBe(code);
      expect(conteneur.querySelector('[data-testid="etat-vide-titre"]')?.textContent?.trim().length).toBeGreaterThan(0);
      expect(conteneur.querySelector('[data-testid="etat-vide-texte"]')?.textContent?.trim().length).toBeGreaterThan(0);
      const attendu = ATTENDU[code].roles[role];
      const bouton = conteneur.querySelector(`[data-testid="${ATTENDU[code].testid}"]`);
      const reserve = conteneur.querySelector('[data-testid="action-reservee"]');
      if (attendu === 'bouton') {
        expect(bouton?.tagName, 'bouton').toBe('BUTTON');
        expect(reserve).toBeNull();
      } else if (attendu === 'reserve') {
        expect(bouton).toBeNull();
        expect(reserve?.textContent).toContain('À faire par le kiné');
      } else {
        expect(conteneur.querySelector('button')).toBeNull();
        expect(conteneur.textContent).not.toContain('À faire par');
      }
    });

    it.each(CODES_ETATS_VIDES)('%s avec `sansAction` : titre et texte, mais ni bouton ni « À faire par » (l’écran porte déjà son action principale)', async (code) => {
      await TestBed.configureTestingModule({ imports: [Hote], providers: providersTest() }).compileComponents();
      chargerTraductionsFr();
      connecterEn(KINE);
      const f = TestBed.createComponent(Hote);
      f.componentInstance.code = code;
      f.componentInstance.sans = true;
      f.detectChanges();
      await f.whenStable();
      f.detectChanges();
      const el = f.nativeElement as HTMLElement;
      expect(el.querySelector('[data-testid="etat-vide-titre"]')?.textContent?.trim().length).toBeGreaterThan(0);
      expect(el.querySelector('button')).toBeNull();
      expect(el.querySelector('[data-testid="action-reservee"]')).toBeNull();
    });

    it.each(CODES_ETATS_VIDES.filter((c) => ATTENDU[c].chemin))('%s : le bouton ouvre l’écran de l’action', async (code) => {
      const f = await monter(KINE, code);
      (f.nativeElement.querySelector(`[data-testid="${ATTENDU[code].testid}"]`) as HTMLButtonElement).click();
      await f.whenStable();
      expect(TestBed.inject(Router).url).toBe(ATTENDU[code].chemin);
    });

    it.each(CODES_ETATS_VIDES.filter((c) => ATTENDU[c].testid && !ATTENDU[c].chemin))('%s : sans chemin, le bouton émet `declencher` (l’écran ouvre sa boîte ou sa route)', async (code) => {
      const f = await monter(KINE, code);
      (f.nativeElement.querySelector(`[data-testid="${ATTENDU[code].testid}"]`) as HTMLButtonElement).click();
      expect(f.componentInstance.declenche).toBe(1);
    });
  });

  describe('les sept écrans passent par la table (aucun texte vide écrit à la main)', () => {
    it.each(CODES_ETATS_VIDES)('%s : l’écran appelle <app-etat-vide-liste> avec son code et n’écrit pas à la main le titre ni le texte de la table', (code) => {
      const source = lire(ECRANS[code]);
      expect(source).toContain(`<app-etat-vide-liste code="${code}"`);
      for (const cle of [ETATS_VIDES[code].titreCle, ETATS_VIDES[code].texteCle]) expect(source, cle).not.toContain(`'${cle}'`);
    });
  });
});
