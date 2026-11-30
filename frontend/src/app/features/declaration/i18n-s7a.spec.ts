import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { SRC, fichiers, lire } from '../../../../scripts/garde-fous-lib.mjs';
import { CODES_STATUT_DECLARATION } from '../../core/statuts/statut-declaration';

type Json = { [k: string]: string | Json };
const json = (l: 'fr' | 'ar') => JSON.parse(readFileSync(join(SRC, '..', 'public', 'i18n', `${l}.json`), 'utf8')) as Json;
const fr = json('fr');
const ar = json('ar');
const feuille = (j: Json, cle: string): unknown => cle.split('.').reduce<unknown>((o, k) => (o && typeof o === 'object' ? (o as Json)[k] : undefined), j);
const valeurs = (o: Json, prefixe = ''): [string, string][] => Object.entries(o).flatMap(([k, v]) => (typeof v === 'string' ? [[`${prefixe}${k}`, v] as [string, string]] : valeurs(v, `${prefixe}${k}.`)));

/** Sources de l'écran de déclaration (composants, routes, services) et les fichiers S7a des autres modules. */
const SOURCES = fichiers(join(SRC, 'app', 'features', 'declaration'), (n) => n.endsWith('.ts') && !n.endsWith('.spec.ts')).map((f) => `app/features/declaration/${f.split('/').pop()}`);
const AUTRES = ['app/core/layout/menu.ts', 'app/core/statuts/statut-declaration.ts', 'app/core/statuts/etapes-pec.ts', 'app/core/statuts/etapes-declaration.ts', 'app/shared/ui/etats-vides.ts', 'app/core/erreurs/catalogue-deblocage.ts'];

describe('S7a : i18n de la déclaration (FR d’abord, AR en TODO_AR, aucune chaîne en dur)', () => {
  it('toutes les clés i18n LITTÉRALES des écrans de déclaration et des modules S7a existent en fr ET en TODO_AR en ar', () => {
    const manquantes: string[] = [];
    for (const f of [...SOURCES, ...AUTRES, 'app/features/prise-en-charge/pec-detail.component.ts', 'app/features/cabinet/parametres.component.ts']) {
      const texte = lire(f);
      for (const m of texte.matchAll(/['"`]((?:declaration\.|statut\.declaration|menu\.declarations?\w*|titre\.(?:declarations?|aDeclarer)|parametres\.seuilDeclaration|pec\.(?:etapes\.declaration\w*|principal\.DECLARER|rolePrincipal\.DECLARER))[A-Za-z.]*)['"`]/g)) {
        const cle = m[1].replace(/\.$/, '');
        if (typeof feuille(fr, cle) !== 'string' && typeof feuille(fr, cle) !== 'object') manquantes.push(`${f} : ${cle} (fr)`);
        const valeur = feuille(ar, cle);
        if (typeof valeur === 'string' && !valeur.startsWith('TODO_AR')) manquantes.push(`${f} : ${cle} (ar sans TODO_AR)`);
        if (valeur === undefined) manquantes.push(`${f} : ${cle} (ar)`);
      }
    }
    expect(manquantes).toEqual([]);
  });

  it('les clés dynamiques sont couvertes : un libellé par statut de déclaration, les trois formes de l’ancienneté, les colonnes du tableau', () => {
    for (const c of CODES_STATUT_DECLARATION) expect(typeof feuille(fr, `statut.declaration.${c}`), c).toBe('string');
    for (const c of ['aujourdhui', 'une', 'plusieurs']) expect(typeof feuille(fr, `declaration.aDeclarer.anciennete.${c}`), c).toBe('string');
    for (const c of ['patient', 'pec', 'numero', 'date', 'premiere', 'derniere', 'seances', 'frequence', 'total', 'action']) expect(typeof feuille(fr, `declaration.detail.col.${c}`), c).toBe('string');
    for (const base of ['declaration.nbFactures', 'declaration.aDeclarer.seances', 'declaration.aDeclarer.essaiIgnorees', 'declaration.detail.ajoutees', 'declaration.ajout.selection', 'declaration.ajout.confirmer', 'declaration.ajout.autreBureau']) {
      expect(Object.keys(feuille(fr, base) as Json).sort(), base).toEqual(['plusieurs', 'une']);
    }
  });

  it('chaque clé fr de la section `declaration` a sa jumelle en ar préfixée TODO_AR (parité ADR-010)', () => {
    for (const [cle, v] of valeurs(fr['declaration'] as Json, 'declaration.')) {
      const a = feuille(ar, cle);
      expect(typeof a === 'string' && a.startsWith('TODO_AR'), cle).toBe(true);
      expect(a, cle).toBe(`TODO_AR ${v}`);
    }
  });

  it('aucun gabarit de déclaration ne contient de texte en dur : tout passe par `| translate` (un nœud de texte hors interpolation est interdit)', () => {
    const fautifs: string[] = [];
    for (const f of SOURCES.filter((x) => x.endsWith('.component.ts'))) {
      const modele = /template: `([\s\S]*?)`,\n  styles/.exec(lire(f))?.[1] ?? '';
      const sansInterpolation = modele.replace(/\{\{[\s\S]*?\}\}/g, '').replace(/@(if|else|for|switch|case|default)[^{]*\{/g, '').replace(/[{}]/g, '');
      for (const m of sansInterpolation.matchAll(/>([^<>]+)</g)) {
        const t = m[1].replace(/\s+/g, ' ').trim();
        if (/[A-Za-zÀ-ÿ]{2,}/.test(t) && !/^[@$]/.test(t)) fautifs.push(`${f} : « ${t} »`);
      }
      for (const m of modele.matchAll(/\s(?:aria-label|title|placeholder|alt)="([^"{]+)"/g)) fautifs.push(`${f} : attribut « ${m[1]} »`);
    }
    expect(fautifs).toEqual([]);
  });

  it('aucun texte de la déclaration (fr) ne contient « compatible », « accepté par la CNAM » ou une promesse de date (L2.9)', () => {
    const textes = [...valeurs(fr['declaration'] as Json, 'declaration.'), ...valeurs(fr['statut'] as Json, 'statut.').filter(([c]) => c.startsWith('statut.declaration'))];
    for (const [cle, t] of textes) expect(t, cle).not.toMatch(/compatible|accept(é|ée|és|ées) par la CNAM|remboursée?s?\b|délai légal|sous \d+ jours|d'ici/i);
    expect(fr['statut'] && (fr['statut'] as Json)['declaration']).toBeTruthy();
  });

  it('« Terminée » ne dit pas « remboursée », « Déposée » ne dit pas « acceptée » (ADR-032)', () => {
    expect(feuille(fr, 'statut.declaration.TERMINEE')).toMatch(/clôturée/);
    expect(String(feuille(fr, 'statut.declaration.DEPOSEE'))).not.toMatch(/accept|valid|rembours/i);
  });

  it('les écrans de déclaration n’utilisent ni console.*, ni propriété CSS physique, ni couleur codée en dur', () => {
    for (const f of SOURCES) {
      const t = lire(f);
      expect(t, f).not.toMatch(/console\.\w+/);
      expect(t, f).not.toMatch(/\b(?:margin|padding|border)-(?:left|right)\b|\b(?:left|right)\s*:/);
      expect(t, f).not.toMatch(/#[0-9a-fA-F]{3,8}\b|\brgba?\(/);
    }
  });
});
