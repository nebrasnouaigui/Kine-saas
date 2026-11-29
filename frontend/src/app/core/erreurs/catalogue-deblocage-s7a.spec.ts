import { HttpErrorResponse } from '@angular/common/http';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';
import { CATALOGUE_DEBLOCAGE, CODES_CATALOGUE, cleDeblocage, resoudreEntree } from './catalogue-deblocage';
import { erreurMetierDe } from './erreur-metier';

const lire = (langue: 'fr' | 'ar'): Record<string, unknown> => JSON.parse(readFileSync(resolve(process.cwd(), `public/i18n/${langue}.json`), 'utf8')) as Record<string, unknown>;
const chemin = (o: unknown, cle: string): unknown => cle.split('.').reduce<unknown>((acc, p) => (acc && typeof acc === 'object' ? (acc as Record<string, unknown>)[p] : undefined), o);
const http = (status: number, corps: unknown): HttpErrorResponse => new HttpErrorResponse({ status, error: corps });
const UUID = '81000000-0000-4000-8000-000000000001';

/** Codes d'erreur du plan S7a section 7.1 (recopiés à la main). Les lignes du lot 2 sont au catalogue d'avance (contrat 0.12.0). */
const CODES_S7A = [
  'BUREAU_DIFFERENT', 'FACTURE_DEJA_DECLAREE', 'FACTURE_NON_DECLARABLE', 'FACTURE_ESSAI_NON_DECLARABLE', 'FACTURE_HORS_CNAM', 'FACTURE_DECLAREE',
  'DECLARATION_FIGEE', 'DECLARATION_VIDE', 'DECLARATION_NON_VIDE', 'DECLARATION_INCOMPLETE', 'DECLARATION_PLEINE',
];

describe('catalogue de déblocage : codes de la déclaration CNAM (S7a, plan 7.1)', () => {
  it('chaque code de la section 7.1 a une entrée de base', () => {
    for (const code of CODES_S7A) {
      expect(resoudreEntree(code, undefined), code).not.toBeNull();
      expect(CODES_CATALOGUE, code).toContain(code);
    }
  });

  it.each([
    ['BUREAU_DIFFERENT', undefined, 'KINE'],
    ['FACTURE_DEJA_DECLAREE', 'BROUILLON', 'KINE'],
    ['FACTURE_DEJA_DECLAREE', 'FIGEE', 'PERSONNE'],
    ['FACTURE_NON_DECLARABLE', undefined, 'KINE'],
    ['FACTURE_ESSAI_NON_DECLARABLE', undefined, 'PERSONNE'],
    ['FACTURE_HORS_CNAM', undefined, 'PERSONNE'],
    ['FACTURE_DECLAREE', 'BROUILLON', 'KINE'],
    ['FACTURE_DECLAREE', 'FIGEE', 'PERSONNE'],
    ['DECLARATION_FIGEE', undefined, 'PERSONNE'],
    ['DECLARATION_VIDE', undefined, 'KINE'],
    ['DECLARATION_NON_VIDE', undefined, 'KINE'],
    ['DECLARATION_INCOMPLETE', undefined, 'KINE'],
    ['DECLARATION_PLEINE', undefined, 'KINE'],
  ])('%s (%s) : qui peut débloquer = %s', (code, raison, role) => {
    const r = resoudreEntree(code, raison);
    expect(r?.entree.roleQuiPeut).toBe(role);
    if (raison) expect(r?.cle).toBe(`${code}.${raison}`);
  });

  it('les variantes BROUILLON et FIGEE de FACTURE_DEJA_DECLAREE et FACTURE_DECLAREE ont des textes DISTINCTS', () => {
    const fr = lire('fr');
    for (const code of ['FACTURE_DEJA_DECLAREE', 'FACTURE_DECLAREE']) {
      expect(chemin(fr, cleDeblocage(`${code}.BROUILLON`, 'quoi')), code).not.toEqual(chemin(fr, cleDeblocage(`${code}.FIGEE`, 'quoi')));
      expect(chemin(fr, cleDeblocage(`${code}.BROUILLON`, 'comment')), code).toMatch(/retirer/i);
    }
  });

  it('sans raison du serveur (serveur ancien), FACTURE_DEJA_DECLAREE et FACTURE_DECLAREE se replient sur le message SANS ISSUE : jamais un chemin inventé', () => {
    for (const code of ['FACTURE_DEJA_DECLAREE', 'FACTURE_DECLAREE']) {
      expect(resoudreEntree(code, undefined)?.entree.roleQuiPeut, code).toBe('PERSONNE');
      expect(resoudreEntree(code, 'RAISON_FUTURE')?.entree.roleQuiPeut, code).toBe('PERSONNE');
    }
  });

  it('une variante « sans issue » (PERSONNE) n’a AUCUN lien : aucun chemin inventé (variante de PEC_VERROUILLEE, U3a.6)', () => {
    for (const [cle, entree] of Object.entries(CATALOGUE_DEBLOCAGE)) {
      if (CODES_S7A.includes(cle.split('.')[0]) && entree.roleQuiPeut === 'PERSONNE') expect(entree.lien, cle).toBeUndefined();
    }
  });

  it('FACTURE_DECLAREE.FIGEE reprend EXACTEMENT la phrase sans issue de PEC_VERROUILLEE (« Aucune correction n’est possible pour l’instant. »)', () => {
    const fr = lire('fr');
    expect(chemin(fr, 'deblocage.FACTURE_DECLAREE.FIGEE.comment')).toBe(chemin(fr, 'deblocage.PEC_VERROUILLEE.comment'));
    expect(chemin(fr, 'deblocage.FACTURE_DEJA_DECLAREE.FIGEE.comment')).toBe(chemin(fr, 'deblocage.PEC_VERROUILLEE.comment'));
  });

  it('chaque entrée a quoi, comment, qui non vides en fr et la même clé en TODO_AR en ar (parité)', () => {
    const fr = lire('fr');
    const ar = lire('ar');
    const cles = Object.keys(CATALOGUE_DEBLOCAGE).filter((c) => CODES_S7A.includes(c.split('.')[0]));
    expect(cles.length).toBeGreaterThanOrEqual(CODES_S7A.length);
    for (const cle of cles) {
      for (const partie of ['quoi', 'comment', 'qui'] as const) {
        const t = chemin(fr, cleDeblocage(cle, partie));
        expect(typeof t === 'string' && t.trim().length > 0, `${cle}.${partie} (fr)`).toBe(true);
        const a = chemin(ar, cleDeblocage(cle, partie));
        expect(typeof a === 'string' && a.startsWith('TODO_AR'), `${cle}.${partie} (ar)`).toBe(true);
      }
    }
  });

  it('les liens ont leur libellé en fr et en TODO_AR', () => {
    const fr = lire('fr');
    const ar = lire('ar');
    for (const cle of ['BUREAU_DIFFERENT', 'FACTURE_DEJA_DECLAREE.BROUILLON', 'FACTURE_DECLAREE.BROUILLON', 'DECLARATION_VIDE']) {
      const l = `deblocage.${cle}.lien`;
      expect(typeof chemin(fr, l), l).toBe('string');
      expect(String(chemin(ar, l)).startsWith('TODO_AR'), l).toBe(true);
    }
  });

  it('aucun texte ne promet une compatibilité, une acceptation par la CNAM ou une date', () => {
    const fr = lire('fr');
    for (const cle of Object.keys(CATALOGUE_DEBLOCAGE).filter((c) => CODES_S7A.includes(c.split('.')[0]))) {
      for (const partie of ['quoi', 'comment', 'qui'] as const) {
        expect(String(chemin(fr, cleDeblocage(cle, partie))), `${cle}.${partie}`).not.toMatch(/compatible|accept(é|ée|és|ées) par la CNAM|d'ici|sous \d+ jours/i);
      }
    }
  });
});

describe('liens de déblocage de la déclaration (erreurMetierDe)', () => {
  it('FACTURE_DECLAREE.BROUILLON : le lien mène à la déclaration nommée par `declarationId`', () => {
    const e = erreurMetierDe(http(409, { status: 409, code: 'FACTURE_DECLAREE', raison: 'BROUILLON', declarationId: UUID }));
    expect(e).toMatchObject({ code: 'FACTURE_DECLAREE', raison: 'BROUILLON' });
    const lien = CATALOGUE_DEBLOCAGE['FACTURE_DECLAREE.BROUILLON'].lien?.(e.contexte ?? {});
    expect(lien?.chemin).toBe(`/declarations/${UUID}`);
  });

  it('FACTURE_DEJA_DECLAREE.BROUILLON : même lien', () => {
    const e = erreurMetierDe(http(409, { status: 409, code: 'FACTURE_DEJA_DECLAREE', raison: 'BROUILLON', declarationId: UUID, codeAffiche: null }));
    expect(CATALOGUE_DEBLOCAGE['FACTURE_DEJA_DECLAREE.BROUILLON'].lien?.(e.contexte ?? {})?.chemin).toBe(`/declarations/${UUID}`);
  });

  it('un `declarationId` qui n’est pas un identifiant (injection de chemin) ne fabrique AUCUN lien', () => {
    const e = erreurMetierDe(http(409, { status: 409, code: 'FACTURE_DECLAREE', raison: 'BROUILLON', declarationId: '../../audit' }));
    expect(CATALOGUE_DEBLOCAGE['FACTURE_DECLAREE.BROUILLON'].lien?.(e.contexte ?? {})).toBeNull();
  });

  it('BUREAU_DIFFERENT : le lien « Créer une déclaration » mène à la liste des déclarations', () => {
    const e = erreurMetierDe(http(409, { status: 409, code: 'BUREAU_DIFFERENT', bureauDeclaration: '99', bureauFacture: '13' }));
    expect(CATALOGUE_DEBLOCAGE['BUREAU_DIFFERENT'].lien?.(e.contexte ?? {})?.chemin).toBe('/declarations');
  });

  it('le contexte fourni par l’écran prime sur le lien déduit', () => {
    const e = erreurMetierDe(http(409, { status: 409, code: 'FACTURE_DECLAREE', raison: 'BROUILLON', declarationId: UUID }), { contexte: { cheminLien: '/declarations/autre' } });
    expect(CATALOGUE_DEBLOCAGE['FACTURE_DECLAREE.BROUILLON'].lien?.(e.contexte ?? {})?.chemin).toBe('/declarations/autre');
  });

  it('un autre code qui porterait `declarationId` n’est pas enrichi', () => {
    expect(erreurMetierDe(http(409, { status: 409, code: 'SEANCE_FACTUREE', declarationId: UUID })).contexte?.['cheminLien']).toBeUndefined();
  });
});
