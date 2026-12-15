import { Component } from '@angular/core';
import { MATERIAL_ANIMATIONS } from '@angular/material/core';
import { TestBed } from '@angular/core/testing';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { vi } from 'vitest';
import { SRC, lire, sourcesApp } from '../../../scripts/garde-fous-lib.mjs';
import { AideContextuelleComponent } from '../shared/ui/aide-contextuelle.component';
import { chargerTraductionsFr, providersTest } from '../testing/fixtures';

/**
 * U4a.6, F3 : l'aide contextuelle des 6 termes (PEC, accord de la CNAM, confirmée, séance hors accord, mémoire de séances, avoir) : texte du glossaire,
 * 60 mots au plus, aucun conseil médical ni juridique, ouverte au clavier, fermée par Échap ou par le bouton, et PLACÉE à côté du terme dans un écran.
 * Le texte est à relire par la sœur (QO-69) : ce test n'en juge pas la justesse, il en interdit les dérives.
 */
type Json = { [k: string]: string | Json };
const lireJson = (l: string) => JSON.parse(readFileSync(join(SRC, '..', 'public', 'i18n', `${l}.json`), 'utf8')) as Json;
const glossaire = (l: string) => lireJson(l)['glossaire'] as { [terme: string]: { libelle: string; definition: string; aide: string } };

export const TERMES_AIDE = ['pec', 'accord', 'confirmee', 'horsAccord', 'memoire', 'avoir'] as const;
const mots = (t: string) => t.trim().split(/\s+/).filter(Boolean).length;

/** Conseil médical (diagnostic, soin, médicament) ou juridique (loi, obligation, responsabilité) : l'aide explique un mot du logiciel, elle ne conseille pas. */
export const MOTS_INTERDITS: Record<string, RegExp> = {
  diagnostic: /diagnostic/i, traitement: /traitement/i, medicament: /m[ée]dicament|posologie/i, soin: /gu[ée]ri|gu[ée]rison|sympt[oô]me|douleur|th[ée]rapeutique/i,
  loi: /\bla loi\b|\blois\b|l[ée]gal|juridique|tribunal|ill[ée]gal/i, obligation: /obligatoire|vous devez|il faut absolument/i, responsabilite: /responsabilit[ée]|poursuite/i,
};
export const motsInterditsDans = (texte: string, interdits = MOTS_INTERDITS): string[] => Object.entries(interdits).filter(([, re]) => re.test(texte)).map(([nom]) => nom);

/** Termes référencés par `terme="x"` dans les gabarits (hors catalogue de démonstration) : { fichier, terme }. */
const usages = () =>
  sourcesApp()
    .filter((f) => !f.endsWith('catalogue-exemples.ts') && !f.startsWith('app/features/ui/'))
    .flatMap((f) => [...lire(f).matchAll(/<app-aide-contextuelle\s+terme="([^"]+)"/g)].map((m) => ({ fichier: f, terme: m[1] })));

@Component({ imports: [AideContextuelleComponent], template: `@for (t of termes; track t) { <app-aide-contextuelle [terme]="t" /> }` })
class Hote {
  termes = TERMES_AIDE;
}

describe('aide contextuelle des 6 termes (U4a.6, F3)', () => {
  it.each(TERMES_AIDE)('« %s » : libellé, définition et aide existent en fr ; aide en TODO_AR côté ar (clés présentes)', (t) => {
    const fr = glossaire('fr')[t];
    for (const champ of ['libelle', 'definition', 'aide'] as const) expect(fr?.[champ]?.trim().length, champ).toBeGreaterThan(0);
    expect(glossaire('ar')[t].aide).toMatch(/^TODO_AR /);
  });

  it.each(TERMES_AIDE)('« %s » : 60 mots au plus', (t) => {
    expect(mots(glossaire('fr')[t].aide)).toBeLessThanOrEqual(60);
  });

  it.each(TERMES_AIDE)('« %s » : aucun conseil médical ni juridique (liste de mots interdits)', (t) => {
    expect(motsInterditsDans(`${glossaire('fr')[t].libelle} ${glossaire('fr')[t].definition} ${glossaire('fr')[t].aide}`)).toEqual([]);
  });

  it('le détecteur voit bien un conseil médical ou juridique (garde-fou du garde-fou)', () => {
    expect(motsInterditsDans('Ce traitement guérit la douleur.')).toEqual(expect.arrayContaining(['traitement', 'soin']));
    expect(motsInterditsDans('La loi vous oblige : vous devez conserver ce reçu, c’est obligatoire.')).toEqual(expect.arrayContaining(['loi', 'obligation']));
    expect(motsInterditsDans('Un avoir annule une facture déjà émise.')).toEqual([]);
  });

  it('chaque terme est posé à côté du mot dans UN écran au moins (hors catalogue), et aucun écran n’appelle un terme inconnu du glossaire', () => {
    const posés = new Set(usages().map((u) => u.terme));
    for (const t of TERMES_AIDE) expect(posés.has(t), `terme « ${t} » jamais posé dans un écran`).toBe(true);
    const inconnus = usages().filter((u) => !(u.terme in glossaire('fr')));
    expect(inconnus).toEqual([]);
  });

  describe('feuille ouverte pour chacun des 6 termes', () => {
    const q = (id: string) => document.body.querySelector(`[data-testid="${id}"]`) as HTMLElement | null;
    const echap = () => {
      const e = new KeyboardEvent('keydown', { key: 'Escape', code: 'Escape', bubbles: true });
      Object.defineProperty(e, 'keyCode', { value: 27 });
      document.body.dispatchEvent(e);
    };
    async function monter() {
      TestBed.configureTestingModule({ imports: [Hote], providers: [...providersTest(), { provide: MATERIAL_ANIMATIONS, useValue: { animationsDisabled: true } }] });
      chargerTraductionsFr();
      const f = TestBed.createComponent(Hote);
      document.body.appendChild(f.nativeElement);
      await f.whenStable();
      return f;
    }
    afterEach(() => {
      document.body.innerHTML = '';
    });

    it.each(TERMES_AIDE)('« %s » : bouton natif focalisable ; ouvre le texte du glossaire ; Échap referme', async (t) => {
      await monter();
      const bouton = q(`aide-${t}`) as HTMLButtonElement;
      expect(bouton.tagName).toBe('BUTTON');
      expect(bouton.tabIndex).toBeGreaterThanOrEqual(0);
      bouton.click();
      await vi.waitFor(() => expect(q('feuille-aide')).toBeTruthy());
      expect(q('feuille-aide-titre')?.textContent?.trim()).toBe(glossaire('fr')[t].libelle);
      expect(q('feuille-aide-texte')?.textContent?.trim()).toBe(glossaire('fr')[t].aide);
      echap();
      await vi.waitFor(() => expect(q('feuille-aide')).toBeNull(), { timeout: 3000 });
    });
  });
});
