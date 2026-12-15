import { Type } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { afterEach, beforeEach, vi } from 'vitest';
import { Declaration, FacturesImprimablesDeclaration, MemoiresImprimablesDeclaration } from '../../core/api/declaration.models';
import { SRC } from '../../../../scripts/garde-fous-lib.mjs';
import {
  ID_DECLARATION, URL_DECLARATION, URL_FACTURES_IMPRIMABLES, URL_MEMOIRES, declarationConfirmee, declarationDeposee, declarationDeuxFactures, idFacture,
} from '../../testing/declaration.fixtures';
import { facturePec, memoire } from '../../testing/facture-pec.fixtures';
import { KINE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { DeclarationImprimableComponent } from './declaration-imprimable.component';
import { FacturesLotImprimablesComponent } from './factures-lot-imprimables.component';
import { MemoiresLotImprimablesComponent } from './memoires-lot-imprimables.component';

/**
 * T6 : les TROIS documents imprimables d'une déclaration (récapitulative, factures, mémoires de séances). HTML imprimé par le navigateur (ADR-023), une page par élément,
 * dir="ltr" sur codes, numéros et montants, mêmes totaux que l'écran, aucune mention « compatible CNAM », aucune donnée d'affiliation, de téléphone ni de naissance.
 */
const INTERDIT = /compatible|accept|rembours|affiliation|t[ée]l[ée]phone|naissance|adresse/i;

describe('impressions de la déclaration (T6)', () => {
  let fixture: ComponentFixture<unknown>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const texte = (id: string) => q(id)?.textContent?.replace(/\s+/g, ' ').trim() ?? '';
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
    await fixture.whenStable();
  };
  const imprimer = vi.fn();

  async function monter<T>(composant: Type<T>, url: string, reponse: unknown | { status: number; code: string }) {
    await TestBed.configureTestingModule({ imports: [composant], providers: providersTest() }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    connecterEn(KINE);
    chargerTraductionsFr();
    fixture = TestBed.createComponent(composant) as ComponentFixture<unknown>;
    (fixture as ComponentFixture<T>).componentRef.setInput('id', ID_DECLARATION);
    document.body.appendChild(fixture.nativeElement);
    el = fixture.nativeElement;
    imprimer.mockReset();
    vi.spyOn(window, 'print').mockImplementation(imprimer);
    await fixture.whenStable();
    const r = http.expectOne(url);
    if (reponse && typeof reponse === 'object' && 'status' in reponse && 'code' in reponse) r.flush(reponse, { status: (reponse as { status: number }).status, statusText: 'KO' });
    else r.flush(reponse as object);
    await maj();
  }
  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
  });
  afterEach(() => {
    http.verify();
    el?.remove();
    vi.restoreAllMocks();
  });
  const source = (f: string) => readFileSync(join(SRC, 'app/features/declaration', f), 'utf8');
  const styles = (f: string) => /styles:\s*`([\s\S]*?)`,?\s*\}\)/.exec(source(f))?.[1] ?? '';

  describe('déclaration récapitulative', () => {
    const monterRecap = (d: Declaration = declarationConfirmee()) => monter(DeclarationImprimableComponent, URL_DECLARATION(), d);

    it('titre, code DEC (LTR), bureau, une ligne par facture dans l’ordre reçu, aucune clé brute', async () => {
      await monterRecap();
      expect(texte('decl-doc-titre')).toBe('Déclaration récapitulative');
      expect(texte('decl-doc-code')).toBe('DEC/11/2026/001');
      expect(q('decl-doc-code')!.closest('[dir="ltr"], bdi[dir="ltr"]')).toBeTruthy();
      expect(texte('decl-doc-bureau')).toContain('99');
      const lignes = [...el.querySelectorAll('[data-testid^="decl-doc-ligne-"]')];
      expect(lignes.map((l) => l.getAttribute('data-testid'))).toEqual([`decl-doc-ligne-${idFacture(1)}`, `decl-doc-ligne-${idFacture(3)}`]);
      expect(lignes[0].textContent).toContain('Patient Fictif 1');
      expect(lignes[0].textContent).toContain('0001/2026');
      expect(lignes[0].textContent).toContain('99/2026/0001');
      expect(lignes[0].textContent).toContain('115,000 DT');
      expect(el.textContent).not.toMatch(/\b(declaration|common|error|statut)\.[A-Za-z]/);
    });

    it('mêmes totaux que l’écran : nombre, TTC 230,000, HT 214,954, TVA 15,046 (valeurs du serveur, jamais recalculées)', async () => {
      await monterRecap();
      expect(texte('decl-doc-nb')).toContain('2 factures');
      expect(texte('decl-doc-ttc')).toContain('230,000 DT');
      expect(texte('decl-doc-ht')).toContain('214,954 DT');
      expect(texte('decl-doc-tva')).toContain('15,046 DT');
    });

    it('un total du serveur différent de la somme des lignes est affiché TEL QUEL (le document ne recalcule pas)', async () => {
      await monterRecap(declarationDeuxFactures({ resume: { nbFactures: 2, totalTtcMillimes: 230001, totalHtMillimes: 214955, totalTvaMillimes: 15046 } }));
      expect(texte('decl-doc-ttc')).toContain('230,001 DT');
    });

    it('dir="ltr" sur le code, le bureau, les numéros de facture et de PEC, les dates, les nombres et TOUS les montants', async () => {
      await monterRecap(declarationDeposee());
      const ids = ['decl-doc-code', 'decl-doc-bureau', 'decl-doc-depot', 'decl-doc-nb', 'decl-doc-ttc', 'decl-doc-ht', 'decl-doc-tva'];
      for (const id of ids) expect(q(id)!.querySelector('[dir="ltr"]') ?? q(id)!.closest('[dir="ltr"]'), id).toBeTruthy();
      const ligne = q(`decl-doc-ligne-${idFacture(1)}`)!;
      const cellules = [...ligne.querySelectorAll('td')];
      for (const c of cellules.filter((x) => /\d/.test(x.textContent ?? ''))) expect(c.querySelector('[dir="ltr"]'), c.textContent!).toBeTruthy();
    });

    it('déposée : « Déposée le jj/mm/aaaa » (jamais « acceptée ») ; brouillon : « Brouillon » et aucun code', async () => {
      await monterRecap(declarationDeposee());
      expect(texte('decl-doc-depot')).toContain('Déposée le 27/11/2026');
      el.remove();
      TestBed.resetTestingModule();
      await monterRecap(declarationDeuxFactures());
      expect(q('decl-doc-code')).toBeNull();
      expect(texte('decl-doc-statut')).toContain('Brouillon');
      expect(q('decl-doc-depot')).toBeNull();
    });

    it('aucune mention « compatible CNAM », ni n° d’affiliation, téléphone, date de naissance, adresse, ni « acceptée » / « remboursée »', async () => {
      await monterRecap(declarationDeposee());
      expect(q('decl-doc')!.textContent).not.toMatch(INTERDIT);
    });

    it('UN document, une page : un seul article imprimable ; « Imprimer » appelle l’impression du navigateur ; la barre d’actions n’est pas imprimée', async () => {
      await monterRecap();
      expect(el.querySelectorAll('article')).toHaveLength(1);
      q<HTMLButtonElement>('decl-doc-imprimer')!.click();
      expect(imprimer).toHaveBeenCalledTimes(1);
      expect(q('decl-doc-actions')!.classList.contains('no-print')).toBe(true);
      expect(styles('declaration-imprimable.component.ts')).toMatch(/@media print/);
      expect(q<HTMLAnchorElement>('decl-doc-retour')!.getAttribute('href')).toBe(`/declarations/${ID_DECLARATION}`);
    });

    it('404 : message de déblocage, pas de document, pas de bouton « Imprimer »', async () => {
      await monter(DeclarationImprimableComponent, URL_DECLARATION(), { status: 404, code: 'RESSOURCE_INTROUVABLE' });
      expect(q('decl-doc-erreur')!.getAttribute('data-code')).toBe('RESSOURCE_INTROUVABLE');
      expect(q('decl-doc')).toBeNull();
      expect(q('decl-doc-imprimer')).toBeNull();
    });
  });

  describe('factures de la déclaration (une facture par page)', () => {
    const lot = (): FacturesImprimablesDeclaration => ({
      declaration: declarationConfirmee(),
      factures: [
        facturePec({ id: idFacture(1), essai: false, numeroAffiche: '0001/2026', clientNom: 'Patient Fictif 1' }),
        facturePec({ id: idFacture(3), essai: false, numero: 3, numeroAffiche: '0003/2026', clientNom: 'Patient Fictif 3' }),
      ],
    });
    const monterLot = (r: unknown = lot()) => monter(FacturesLotImprimablesComponent, URL_FACTURES_IMPRIMABLES(), r);

    it('une page par facture, dans l’ordre reçu (celui des numéros), chacune avec son document complet', async () => {
      await monterLot();
      const pages = [...el.querySelectorAll('[data-testid^="lot-facture-"]')];
      expect(pages.map((p) => p.getAttribute('data-testid'))).toEqual([`lot-facture-${idFacture(1)}`, `lot-facture-${idFacture(3)}`]);
      expect(pages[0].textContent).toContain('0001/2026');
      expect(pages[1].textContent).toContain('0003/2026');
      for (const p of pages) expect(p.querySelector('[data-testid="facture-pec-document"]')).toBeTruthy();
    });

    it('les mêmes totaux que l’écran : la somme des factures est égale au total TTC de la déclaration (230,000) ; le nombre est annoncé', async () => {
      await monterLot();
      expect(texte('lot-factures-resume')).toContain('2 factures');
      expect(texte('lot-factures-total')).toContain('230,000 DT');
    });

    it('CSS d’impression : un saut de page entre les factures (pas après la dernière), barre d’actions non imprimée', async () => {
      await monterLot();
      const css = styles('factures-lot-imprimables.component.ts');
      expect(css).toMatch(/@media print[\s\S]*break-after:\s*page/);
      expect(css).toMatch(/:last-child[\s\S]*break-after:\s*auto/);
      expect(q('lot-factures-actions')!.classList.contains('no-print')).toBe(true);
    });

    it('aucune mention « compatible CNAM », aucun n° d’affiliation, téléphone ni naissance dans les pages', async () => {
      await monterLot();
      expect(q('lot-factures')!.textContent).not.toMatch(INTERDIT);
    });

    it('« Imprimer » appelle l’impression du navigateur une seule fois', async () => {
      await monterLot();
      q<HTMLButtonElement>('lot-factures-imprimer')!.click();
      expect(imprimer).toHaveBeenCalledTimes(1);
    });

    it('aucune facture : message, pas de bouton « Imprimer »', async () => {
      await monterLot({ declaration: declarationConfirmee(), factures: [] });
      expect(q('lot-factures-vide')).toBeTruthy();
      expect(q('lot-factures-imprimer')).toBeNull();
    });

    it('403 (la permission FACTURE_PEC_GERER manque) : message « réservé au kiné », aucune page', async () => {
      await monterLot({ status: 403, code: 'ACCES_REFUSE' });
      expect(q('lot-factures-erreur')!.getAttribute('data-code')).toBe('ACCES_REFUSE');
      expect(el.querySelectorAll('[data-testid^="lot-facture-"]').length).toBe(0);
    });
  });

  describe('mémoires de séances (une mémoire par PEC, une par page)', () => {
    const lot = (): MemoiresImprimablesDeclaration => ({
      declaration: declarationConfirmee(),
      memoires: [memoire({ pecCode: '99/2026/0001' }), memoire({ pecCode: '99/2026/0003', patient: { id: '30000000-0000-4000-8000-000000000003', nom: 'Exemple', prenom: 'Sami' } })],
    });
    const monterLot = (r: unknown = lot()) => monter(MemoiresLotImprimablesComponent, URL_MEMOIRES(), r);

    it('une page par mémoire, dans l’ordre reçu, chacune avec son document complet (patient, PEC, séances)', async () => {
      await monterLot();
      const pages = [...el.querySelectorAll('[data-testid^="lot-memoire-"]')].filter((p) => /^lot-memoire-\d+$/.test(p.getAttribute('data-testid')!));
      expect(pages).toHaveLength(2);
      expect(pages[0].textContent).toContain('99/2026/0001');
      expect(pages[1].textContent).toContain('Sami Exemple');
      for (const p of pages) expect(p.querySelector('[data-testid="memoire-document"]')).toBeTruthy();
      expect(texte('lot-memoires-resume')).toContain('2 mémoires');
    });

    it('CSS d’impression : un saut de page entre les mémoires (pas après la dernière), barre d’actions non imprimée', async () => {
      await monterLot();
      const css = styles('memoires-lot-imprimables.component.ts');
      expect(css).toMatch(/@media print[\s\S]*break-after:\s*page/);
      expect(css).toMatch(/:last-child[\s\S]*break-after:\s*auto/);
      expect(q('lot-memoires-actions')!.classList.contains('no-print')).toBe(true);
    });

    it('aucune mention « compatible CNAM », aucun n° d’affiliation, téléphone ni naissance', async () => {
      await monterLot();
      expect(q('lot-memoires')!.textContent).not.toMatch(INTERDIT);
    });

    it('« Imprimer » appelle l’impression une fois ; 403 : message, aucune page ; aucune mémoire : message', async () => {
      await monterLot();
      q<HTMLButtonElement>('lot-memoires-imprimer')!.click();
      expect(imprimer).toHaveBeenCalledTimes(1);
      el.remove();
      TestBed.resetTestingModule();
      await monterLot({ status: 403, code: 'ACCES_REFUSE' });
      expect(q('lot-memoires-erreur')!.getAttribute('data-code')).toBe('ACCES_REFUSE');
      el.remove();
      TestBed.resetTestingModule();
      await monterLot({ declaration: declarationConfirmee(), memoires: [] });
      expect(q('lot-memoires-vide')).toBeTruthy();
    });
  });
});
